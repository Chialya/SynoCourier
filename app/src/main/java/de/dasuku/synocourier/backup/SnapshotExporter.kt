package de.dasuku.synocourier.backup

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.CallLog
import android.provider.Telephony
import android.telephony.PhoneNumberUtils
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * Erstellt je Kalenderjahr eine fortschreibbare JSON-Datei.
 * SMS behalten ihr bisheriges Datensatzschema; Anrufe verwenden ausschließlich
 * die in der Projektdokumentation festgelegten acht Felder.
 */
object SnapshotExporter {
    data class MergeResult(
        val totalRecords: Int,
        /** Ergänzte oder aktualisierte Datensätze; 0 = NAS-Datei ist aktuell. */
        val changedRecords: Int
    )

    fun availableYears(context: Context, dataset: String, zone: ZoneId): List<Int> {
        val (uri, dateColumn) = source(dataset)
        val cursor = context.contentResolver.query(
            uri,
            arrayOf(dateColumn),
            null,
            null,
            "$dateColumn ASC"
        ) ?: throw IOException("Der Android-Datenanbieter für $dataset lieferte keinen Cursor.")

        val years = sortedSetOf<Int>()
        cursor.use { c ->
            val dateIndex = c.getColumnIndexOrThrow(dateColumn)
            while (c.moveToNext()) {
                if (c.isNull(dateIndex)) continue
                years += Instant.ofEpochMilli(c.getLong(dateIndex)).atZone(zone).year
            }
        }
        return years.toList()
    }

    fun mergeSms(
        context: Context,
        target: File,
        existingFile: File?,
        year: Int,
        zone: ZoneId,
        continuous: Boolean
    ): MergeResult = merge(context, target, existingFile, "sms", year, zone, continuous)

    fun mergeCalls(
        context: Context,
        target: File,
        existingFile: File?,
        year: Int,
        zone: ZoneId,
        continuous: Boolean
    ): MergeResult = merge(context, target, existingFile, "calls", year, zone, continuous)

    private fun merge(
        context: Context,
        target: File,
        existingFile: File?,
        dataset: String,
        year: Int,
        zone: ZoneId,
        continuous: Boolean
    ): MergeResult {
        val expectedVersion = if (dataset == "calls") CALLS_FORMAT_VERSION else SMS_FORMAT_VERSION
        val existingRoot = if (existingFile?.isFile == true) {
            val parsed = runCatching { JSONObject(existingFile.readText(Charsets.UTF_8)) }
                .getOrElse {
                    throw IOException("Die vorhandene NAS-Jahresdatei $dataset/$year ist keine gültige JSON-Datei.", it)
                }
            if (parsed.optInt("formatVersion", -1) != expectedVersion ||
                parsed.optString("dataset") != dataset ||
                parsed.optInt("year", -1) != year
            ) {
                throw IOException("Die vorhandene NAS-Jahresdatei $dataset/$year hat ein unbekanntes oder ungültiges Format.")
            }
            parsed
        } else null

        val existingRecords = existingRoot?.optJSONArray("records")
            ?: if (existingRoot == null) JSONArray()
            else throw IOException("Die vorhandene NAS-Jahresdatei $dataset/$year enthält keine Datensatzliste.")
        if (existingRoot != null &&
            existingRoot.has("recordCount") &&
            existingRoot.optInt("recordCount", -1) != existingRecords.length()
        ) {
            throw IOException("Die Datensatzanzahl der NAS-Jahresdatei $dataset/$year ist unvollständig.")
        }

        val existingCounts = HashMap<String, Int>()
        val savedSms = HashMap<String, JSONObject>()
        val mergedRecords = JSONArray()
        var highestTimestamp: Long? = null
        for (index in 0 until existingRecords.length()) {
            val record = existingRecords.optJSONObject(index)
                ?: throw IOException("Die NAS-Jahresdatei $dataset/$year enthält einen ungültigen Datensatz.")
            if (dataset == "calls") {
                normalizeNullableNumericField(record, "subscription_id", index)
                normalizeNullableNumericField(record, "block_reason", index)
                validateCallRecord(record, index)
            }
            val timestamp = timestampOf(record, dataset, index)
            if (Instant.ofEpochMilli(timestamp).atZone(zone).year != year) {
                throw IOException("Die NAS-Jahresdatei $dataset/$year enthält einen Eintrag aus einem anderen Kalenderjahr.")
            }
            highestTimestamp = maxOf(highestTimestamp ?: Long.MIN_VALUE, timestamp)
            if (dataset == "sms") {
                savedSms[smsKey(record)] = record
            } else {
                val key = canonicalJson(record)
                existingCounts[key] = (existingCounts[key] ?: 0) + 1
            }
            mergedRecords.put(record)
        }

        val (uri, dateColumn) = source(dataset)
        val start = LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val useBoundary = continuous && highestTimestamp != null
        val selection = if (useBoundary) {
            "$dateColumn >= ? AND $dateColumn < ? AND $dateColumn >= ?"
        } else {
            "$dateColumn >= ? AND $dateColumn < ?"
        }
        val selectionArgs = if (useBoundary) {
            arrayOf(start.toString(), end.toString(), highestTimestamp.toString())
        } else {
            arrayOf(start.toString(), end.toString())
        }
        val cursor = context.contentResolver.query(
            uri,
            null,
            selection,
            selectionArgs,
            "$dateColumn ASC"
        ) ?: throw IOException("Der Android-Datenanbieter für $dataset lieferte keinen Cursor.")

        val localOccurrences = HashMap<String, Int>()
        var changed = 0
        cursor.use { c ->
            while (c.moveToNext()) {
                if (dataset == "sms") {
                    val record = smsRecord(c)
                    val key = smsKey(record)
                    val saved = savedSms[key]
                    if (saved == null) {
                        savedSms[key] = record
                        mergedRecords.put(record)
                        changed++
                    } else if (saved.optInt("read") == 0 && record.optInt("read") == 1) {
                        // Inzwischen gelesen: gesicherten Eintrag aktualisieren statt einen zweiten anzulegen.
                        saved.put("read", 1).put("seen", 1)
                        changed++
                    }
                    continue
                }
                val record = callRecord(c)
                val key = canonicalJson(record)
                val occurrence = (localOccurrences[key] ?: 0) + 1
                localOccurrences[key] = occurrence
                if (occurrence > (existingCounts[key] ?: 0)) {
                    mergedRecords.put(record)
                    changed++
                }
            }
        }

        if (changed > 0 || existingRoot == null) {
            val output = JSONObject()
                .put("formatVersion", expectedVersion)
                .put("dataset", dataset)
                .put("year", year)
                .put("createdAt", System.currentTimeMillis())
                .put("timeZone", zone.id)
                .put("records", mergedRecords)
                .put("recordCount", mergedRecords.length())
            target.parentFile?.let { parent ->
                if (!parent.isDirectory && !parent.mkdirs()) {
                    throw IOException("Das temporäre Exportverzeichnis konnte nicht angelegt werden.")
                }
            }
            target.writeText(output.toString(2), Charsets.UTF_8)
        }

        return MergeResult(mergedRecords.length(), changed)
    }

    private fun source(dataset: String): Pair<Uri, String> = when (dataset) {
        "sms" -> Telephony.Sms.CONTENT_URI to Telephony.Sms.DATE
        "calls" -> CallLog.Calls.CONTENT_URI to CallLog.Calls.DATE
        else -> throw IllegalArgumentException("Unbekannter Backup-Datensatz.")
    }

    /**
     * Eine SMS ist dieselbe bei gleicher Zeit, Art, Nummer und gleichem Text. Alle übrigen Spalten
     * (`_id`, `thread_id`, `sub_id`, `read` …) ändern sich, z. B. nach einer Wiederherstellung.
     * Gilt für Backup und Wiederherstellung.
     */
    internal fun smsKey(record: JSONObject): String {
        fun text(field: String) = if (record.isNull(field)) "" else record.get(field).toString()
        return smsKey(record.getLong("date"), record.optLong("type"), text("address"), text("body"))
    }

    internal fun smsKey(date: Long, type: Long, address: String, body: String): String =
        "$date|${restorableSmsType(type)}|$address|$body"

    /** Unversendete SMS (Postausgang/Warteschlange) gelten als „fehlgeschlagen“, damit nichts erneut gesendet wird. */
    internal fun restorableSmsType(type: Long): Long = when (type.toInt()) {
        Telephony.Sms.MESSAGE_TYPE_OUTBOX, Telephony.Sms.MESSAGE_TYPE_QUEUED -> Telephony.Sms.MESSAGE_TYPE_FAILED.toLong()
        else -> type
    }

    private fun smsRecord(cursor: Cursor): JSONObject {
        val record = JSONObject()
        for (index in cursor.columnNames.indices) {
            record.put(cursor.getColumnName(index), cursorJsonValue(cursor, index))
        }
        return record
    }

    /**
     * Einzige Umwandlung eines Android-Anrufeintrags in das Anruflisten-JSON (Formatversion 2).
     * Wird von Backup und Wiederherstellung (lokaler Abgleich) gemeinsam genutzt, damit beide
     * dieselben Werte vergleichen (z. B. subscription_id als Zahl).
     */
    internal fun callRecord(cursor: Cursor): JSONObject {
        val numberIndex = cursor.getColumnIndex("number")
        val countryIsoIndex = cursor.getColumnIndex("countryiso")
        val rawNumber = numberIndex.takeIf { it >= 0 && !cursor.isNull(it) }?.let { cursor.getString(it) }
        val countryIso = countryIsoIndex.takeIf { it >= 0 && !cursor.isNull(it) }?.let { cursor.getString(it) }

        return JSONObject()
            .put("number", normalizeNumber(rawNumber, countryIso))
            .put("date", requiredLong(cursor, "date"))
            .put("type", requiredLong(cursor, "type"))
            .put("duration", requiredLong(cursor, "duration"))
            .put("subject", nullableTextCursorValue(cursor, "subject"))
            .put("subscription_id", nullableNumericCursorValue(cursor, "subscription_id"))
            .put("phone_account_address", nullableTextCursorValue(cursor, "phone_account_address"))
            .put("block_reason", nullableNumericCursorValue(cursor, "block_reason"))
    }

    private fun normalizeNumber(rawNumber: String?, countryIso: String?): String {
        val number = rawNumber?.trim().orEmpty()
        if (number.isEmpty()) return "unknown"
        val iso = countryIso?.trim()?.takeIf { it.isNotEmpty() }
        return if (iso != null) {
            runCatching { PhoneNumberUtils.formatNumberToE164(number, iso.uppercase(Locale.ROOT)) }
                .getOrNull() ?: number
        } else number
    }

    private fun requiredLong(cursor: Cursor, column: String): Long {
        val index = cursor.getColumnIndex(column)
        if (index < 0 || cursor.isNull(index)) {
            throw IOException("Das Android-Anrufprotokoll enthält kein gültiges Feld '$column'.")
        }
        return cursor.getLong(index)
    }

    /** Immer Text: Backup-Abgleich und Wiederherstellung lehnen andere Typen in diesen Feldern ab. */
    private fun nullableTextCursorValue(cursor: Cursor, column: String): Any {
        val index = cursor.getColumnIndex(column)
        if (index < 0 || cursor.isNull(index)) return JSONObject.NULL
        return cursorJsonValue(cursor, index).toString()
    }

    private fun nullableNumericCursorValue(cursor: Cursor, column: String): Any {
        val index = cursor.getColumnIndex(column)
        if (index < 0 || cursor.isNull(index)) return JSONObject.NULL
        return when (cursor.getType(index)) {
            Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index)
            Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(index)
            // Samsung (Android 10) liefert z. B. als subscription_id einen Text, der keine Zahl ist. Beide Felder sind
            // optional (die SIM-Kennung gilt nur auf dem Ursprungsgerät), daher leer statt Abbruch.
            Cursor.FIELD_TYPE_STRING -> cursor.getString(index)?.trim()?.toLongOrNull() ?: JSONObject.NULL
            else -> JSONObject.NULL
        }
    }

    private fun normalizeNullableNumericField(record: JSONObject, field: String, index: Int) {
        val value = record.opt(field)
        if (value is String) {
            val normalized = value.trim().toLongOrNull()
                ?: throw IOException("Datensatz " + (index + 1) + " im Anruflisten-Backup enthält ein ungültiges Feld '$field'.")
            record.put(field, normalized)
        }
    }

    private fun cursorJsonValue(cursor: Cursor, index: Int): Any = when (cursor.getType(index)) {
        Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
        Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index)
        Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(index)
        Cursor.FIELD_TYPE_STRING -> cursor.getString(index)
        Cursor.FIELD_TYPE_BLOB -> Base64.encodeToString(cursor.getBlob(index), Base64.NO_WRAP)
        else -> JSONObject.NULL
    }

    private fun timestampOf(record: JSONObject, dataset: String, index: Int): Long {
        val value = record.opt("date")
        return (value as? Number)?.toLong()
            ?: throw IOException("Datensatz " + (index + 1) + " in " + dataset + " enthält keinen gültigen Zeitstempel.")
    }

    private fun validateCallRecord(record: JSONObject, index: Int) {
        val keys = record.keys().asSequence().toSet()
        if (keys != CALL_FIELDS) {
            throw IOException("Datensatz " + (index + 1) + " im Anruflisten-Backup enthält nicht exakt die festgelegten acht JSON-Felder.")
        }
        if (record.opt("number") !is String ||
            record.opt("date") !is Number ||
            record.opt("type") !is Number ||
            record.opt("duration") !is Number
        ) {
            throw IOException("Datensatz " + (index + 1) + " im Anruflisten-Backup enthält ungültige Pflichtfelder.")
        }
        listOf("subject", "phone_account_address").forEach { field ->
            val value = record.opt(field)
            if (value != null && value != JSONObject.NULL && value !is String) {
                throw IOException("Datensatz " + (index + 1) + " im Anruflisten-Backup enthält ein ungültiges Feld '$field'.")
            }
        }
        listOf("subscription_id", "block_reason").forEach { field ->
            val value = record.opt(field)
            if (value != null && value != JSONObject.NULL && value !is Number) {
                throw IOException("Datensatz " + (index + 1) + " im Anruflisten-Backup enthält ein ungültiges Feld '$field'.")
            }
        }
    }

    private fun canonicalJson(record: JSONObject): String {
        val canonical = JSONObject()
        record.keys().asSequence().sorted().forEach { key -> canonical.put(key, record.opt(key)) }
        return canonical.toString()
    }

    private const val SMS_FORMAT_VERSION = 1
    private const val CALLS_FORMAT_VERSION = 2
    private val CALL_FIELDS = setOf(
        "number", "date", "type", "duration",
        "subject", "subscription_id", "phone_account_address", "block_reason"
    )
}
