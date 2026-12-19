package de.dasuku.synocourier.backup

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.provider.CallLog
import android.telephony.PhoneNumberUtils
import androidx.core.content.ContextCompat
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.network.SynologyFileStationClient
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import de.dasuku.synocourier.permissions.Requirements

data class CallLogRestoreProgress(
    val completedRecords: Int,
    val totalRecords: Int,
    val stage: String
) {
    val fraction: Float
        get() = if (totalRecords == 0) {
            if (stage.contains("abgeschlossen", ignoreCase = true)) 1f else 0f
        } else (completedRecords.toFloat() / totalRecords).coerceIn(0f, 1f)
}

object CallLogBackupRestorer {
    data class Result(
        val recordsInserted: Int,
        val recordsUnchanged: Int,
        val totalRecords: Int
    )

    private val backupFields = setOf(
        "number",
        "date",
        "type",
        "duration",
        "subject",
        "subscription_id",
        "phone_account_address",
        "block_reason"
    )

    suspend fun restore(
        context: Context,
        config: BackupConfig,
        selectedBackupPath: String,
        onProgress: suspend (CallLogRestoreProgress) -> Unit
    ): Result = RunCoordinator.exclusive(RunCoordinator.RESTORE_CALLS) {
        restoreExclusive(context, config, selectedBackupPath, onProgress)
    }

    private suspend fun restoreExclusive(
        context: Context,
        config: BackupConfig,
        selectedBackupPath: String,
        onProgress: suspend (CallLogRestoreProgress) -> Unit
    ): Result {
        val app = context.applicationContext
        BackupLog.begin(app, "Anruflisten-Wiederherstellung gestartet")
        BackupLog.event(app, "RESTORE_CALLS", "Ausgewählter NAS-Pfad: $selectedBackupPath")
        config.validate()

        requirePermission(app, Manifest.permission.READ_CALL_LOG, "READ_CALL_LOG")
        requirePermission(app, Manifest.permission.WRITE_CALL_LOG, "WRITE_CALL_LOG")

        val basePath = BackupManager.normalizeBasePath(config.targetPath)
        val remoteDirectory = "$basePath/Calls"
        val backupName = selectedBackupPath.substringAfterLast('/').takeIf {
            Regex("""^calls_(\d{4})\.json$""").matches(it) && !it.contains('\\')
        } ?: throw IOException("Der ausgewählte Anruflisten-Backup-Dateiname ist ungültig.")
        if (selectedBackupPath.trimEnd('/') != "$remoteDirectory/$backupName") {
            throw IOException("Der ausgewählte Anruflisten-Backup-Pfad passt nicht zum konfigurierten NAS-Ziel.")
        }
        val backupYear = Regex("""^calls_(\d{4})\.json$""").matchEntire(backupName)
            ?.groupValues?.get(1)?.toIntOrNull()
            ?: throw IOException("Das Jahr im Anruflisten-Backup ist ungültig.")

        val temporaryFile = File(app.cacheDir, "call-restore-" + UUID.randomUUID() + ".json")
        val client = SynologyFileStationClient(app, config)
        try {
            onProgress(CallLogRestoreProgress(0, 0, "NAS-Verbindung wird aufgebaut …"))
            val loginStarted = System.nanoTime()
            client.login()
            BackupLog.step(app, "DSM-Anmeldung für Anruflisten-Wiederherstellung", loginStarted, "erfolgreich")

            val remoteEntry = client.listDirectory(remoteDirectory).firstOrNull {
                it.name == backupName && !it.isDirectory && it.path.trimEnd('/') == selectedBackupPath.trimEnd('/')
            } ?: throw IOException("Das ausgewählte Anruflisten-Backup ist auf dem NAS nicht mehr vorhanden.")
            onProgress(CallLogRestoreProgress(0, 0, "Anruflisten-Backup wird heruntergeladen …"))
            client.downloadToFile(remoteEntry.path, temporaryFile, remoteEntry.size)

            val backup = runCatching { JSONObject(temporaryFile.readText(Charsets.UTF_8)) }
                .getOrElse { throw IOException("Die JSON-Datei des Anruflisten-Backups ist beschädigt.", it) }
            if (backup.optInt("formatVersion", -1) != CALLS_FORMAT_VERSION ||
                backup.optString("dataset") != "calls"
            ) {
                throw IOException("Die ausgewählte Datei verwendet nicht das neue Anruflisten-JSON-Format.")
            }
            if (backup.optInt("year", -1) != backupYear) {
                throw IOException("Das Jahr im Dateinamen und im Anruflisten-Backup stimmen nicht überein.")
            }
            val zone = runCatching {
                ZoneId.of(backup.optString("timeZone").ifBlank { ZoneId.systemDefault().id })
            }.getOrElse {
                throw IOException("Die Zeitzone im Anruflisten-Backup ist ungültig.", it)
            }
            val records = backup.optJSONArray("records")
                ?: throw IOException("Das Anruflisten-Backup enthält keine Datensatzliste.")
            if (backup.has("recordCount") && backup.optInt("recordCount", -1) != records.length()) {
                throw IOException("Die Datensatzanzahl im Anruflisten-Backup ist unvollständig.")
            }

            val normalizedRecords = ArrayList<JSONObject>(records.length())
            for (index in 0 until records.length()) {
                val record = records.optJSONObject(index)
                    ?: throw IOException("Anruflisteneintrag " + (index + 1) + " ist beschädigt.")
                normalizedRecords += validateRecord(record, index, backupYear, zone)
            }
            val total = normalizedRecords.size
            BackupLog.event(app, "RESTORE_CALLS", "Backup geladen: $total Anruflisteneinträge, $backupYear.")
            onProgress(CallLogRestoreProgress(0, total, "Lokale Anrufliste wird eingelesen …"))

            val resolver = app.contentResolver
            val start = LocalDate.of(backupYear, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
            val end = LocalDate.of(backupYear + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
            val localScanStarted = System.nanoTime()
            val cursor = resolver.query(
                CallLog.Calls.CONTENT_URI,
                null,
                "date >= ? AND date < ?",
                arrayOf(start.toString(), end.toString()),
                "date ASC"
            ) ?: throw IOException("Die lokale Android-Anrufliste konnte nicht gelesen werden.")

            val localOccurrences = HashMap<String, Int>()
            var availableColumns: Set<String> = emptySet()
            cursor.use { c ->
                availableColumns = c.columnNames.toSet()
                while (c.moveToNext()) {
                    val key = canonicalRecord(recordFromCursor(c))
                    localOccurrences[key] = (localOccurrences[key] ?: 0) + 1
                }
            }
            BackupLog.step(
                app,
                "Lokale Anrufliste einlesen",
                localScanStarted,
                localOccurrences.values.sum().toString() + " vorhandene Einträge im Kalenderjahr $backupYear"
            )

            var inserted = 0
            var unchanged = 0
            val backupOccurrences = HashMap<String, Int>()
            for (index in normalizedRecords.indices) {
                if (index % 25 == 0) {
                    BackupLog.event(app, "RESTORE_CALLS", "Anruflisten-Abgleich: $index von $total Einträgen.")
                }
                val record = normalizedRecords[index]
                val key = canonicalRecord(record)
                val requiredOccurrences = (backupOccurrences[key] ?: 0) + 1
                backupOccurrences[key] = requiredOccurrences
                val localCount = localOccurrences[key] ?: 0

                if (requiredOccurrences <= localCount) {
                    unchanged++
                } else {
                    val values = contentValues(record, availableColumns)
                    if (resolver.insert(CallLog.Calls.CONTENT_URI, values) == null) {
                        throw IOException("Ein fehlender Anruflisteneintrag aus dem Backup konnte nicht eingefügt werden.")
                    }
                    localOccurrences[key] = localCount + 1
                    inserted++
                }

                val completed = index + 1
                if (completed % 25 == 0 || completed == total) {
                    onProgress(
                        CallLogRestoreProgress(
                            completed,
                            total,
                            if (requiredOccurrences <= localCount) {
                                "Vorhandener Anruflisteneintrag bleibt unverändert: $completed von $total"
                            } else {
                                "Anruflisteneintrag ergänzt: $completed von $total"
                            }
                        )
                    )
                }
            }

            BackupLog.event(
                app,
                "RESTORE_CALLS",
                "Wiederherstellung abgeschlossen: $inserted ergänzt; $unchanged unverändert; $total Backup-Einträge."
            )
            onProgress(CallLogRestoreProgress(total, total, "Anruflisten-Wiederherstellung abgeschlossen."))
            return Result(inserted, unchanged, total)
        } catch (e: SecurityException) {
            BackupLog.failure(app, "RESTORE_CALLS_PERMISSION", e)
            throw IOException("Android verweigert den Schreibzugriff auf die Anrufliste. Prüfe READ_CALL_LOG und WRITE_CALL_LOG.", e)
        } catch (e: Exception) {
            BackupLog.failure(app, "RESTORE_CALLS", e)
            throw e
        } finally {
            client.logoutQuietly()
            temporaryFile.delete()
            BackupLog.event(app, "RESTORE_CALLS", "Vorgang beendet.")
        }
    }

    private fun requirePermission(context: Context, permission: String, label: String) {
        if (!Requirements.isGranted(context, permission)) {
            throw SecurityException("Die Berechtigung $label fehlt.")
        }
    }

    private fun validateRecord(
        input: JSONObject,
        index: Int,
        backupYear: Int,
        zone: ZoneId
    ): JSONObject {
        val keys = input.keys().asSequence().toSet()
        if (keys != backupFields) {
            throw IOException("Anruflisteneintrag " + (index + 1) + " enthält nicht exakt die festgelegten acht JSON-Felder.")
        }
        val number = input.opt("number")
        val date = input.opt("date")
        val type = input.opt("type")
        val duration = input.opt("duration")
        if (number !is String || number.isBlank() ||
            date !is Number || type !is Number || duration !is Number
        ) {
            throw IOException("Anruflisteneintrag " + (index + 1) + " enthält ungültige Pflichtfelder.")
        }
        listOf("subject", "phone_account_address").forEach { field ->
            val value = input.opt(field)
            if (value != null && value != JSONObject.NULL && value !is String) {
                throw IOException("Anruflisteneintrag " + (index + 1) + " enthält ein ungültiges Feld '$field'.")
            }
        }
        listOf("subscription_id", "block_reason").forEach { field ->
            val value = input.opt(field)
            if (value != null && value != JSONObject.NULL && value !is Number) {
                throw IOException("Anruflisteneintrag " + (index + 1) + " enthält ein ungültiges Feld '$field'.")
            }
        }
        if (Instant.ofEpochMilli(date.toLong()).atZone(zone).year != backupYear) {
            throw IOException("Anruflisteneintrag " + (index + 1) + " liegt außerhalb des Kalenderjahres $backupYear.")
        }
        return JSONObject().apply {
            backupFields.sorted().forEach { field -> put(field, input.opt(field) ?: JSONObject.NULL) }
        }
    }

    private fun recordFromCursor(cursor: Cursor): JSONObject {
        val numberIndex = cursor.getColumnIndex("number")
        val countryIsoIndex = cursor.getColumnIndex("countryiso")
        val rawNumber = numberIndex.takeIf { it >= 0 && !cursor.isNull(it) }?.let { cursor.getString(it) }
        val countryIso = countryIsoIndex.takeIf { it >= 0 && !cursor.isNull(it) }?.let { cursor.getString(it) }
        return JSONObject()
            .put("number", normalizeNumber(rawNumber, countryIso))
            .put("date", cursor.getLong(cursor.getColumnIndexOrThrow("date")))
            .put("type", cursor.getLong(cursor.getColumnIndexOrThrow("type")))
            .put("duration", cursor.getLong(cursor.getColumnIndexOrThrow("duration")))
            .put("subject", nullableCursorValue(cursor, "subject"))
            .put("subscription_id", nullableCursorValue(cursor, "subscription_id"))
            .put("phone_account_address", nullableCursorValue(cursor, "phone_account_address"))
            .put("block_reason", nullableCursorValue(cursor, "block_reason"))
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

    private fun nullableCursorValue(cursor: Cursor, column: String): Any {
        val index = cursor.getColumnIndex(column)
        if (index < 0 || cursor.isNull(index)) return JSONObject.NULL
        return when (cursor.getType(index)) {
            Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index)
            Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(index)
            Cursor.FIELD_TYPE_STRING -> cursor.getString(index)
            Cursor.FIELD_TYPE_BLOB -> android.util.Base64.encodeToString(cursor.getBlob(index), android.util.Base64.NO_WRAP)
            else -> JSONObject.NULL
        }
    }

    private fun contentValues(record: JSONObject, availableColumns: Set<String>): ContentValues {
        val values = ContentValues()
        val number = record.getString("number")
        if ("number" in availableColumns) {
            if (number == "unknown") values.putNull("number") else values.put("number", number)
        }
        putIfAvailable(values, record, availableColumns, "date")
        putIfAvailable(values, record, availableColumns, "type")
        putIfAvailable(values, record, availableColumns, "duration")
        putIfAvailable(values, record, availableColumns, "subject")
        putIfAvailable(values, record, availableColumns, "subscription_id")
        putIfAvailable(values, record, availableColumns, "phone_account_address")
        putIfAvailable(values, record, availableColumns, "block_reason")

        if (!values.containsKey("number") || !values.containsKey("date") || !values.containsKey("type")) {
            throw IOException("Die lokale Android-Anrufliste stellt nicht alle erforderlichen Schreibfelder bereit.")
        }
        return values
    }

    private fun putIfAvailable(
        values: ContentValues,
        record: JSONObject,
        availableColumns: Set<String>,
        key: String
    ) {
        if (key !in availableColumns) return
        val value = record.opt(key)
        when {
            value == null || value == JSONObject.NULL -> values.putNull(key)
            value is String -> values.put(key, value)
            value is Int -> values.put(key, value)
            value is Long -> values.put(key, value)
            value is Double -> values.put(key, value)
            value is Float -> values.put(key, value)
            value is Boolean -> values.put(key, if (value) 1 else 0)
            value is Number -> values.put(key, value.toLong())
            else -> throw IOException("Nicht unterstützter Wert '$key' im Anruflisten-Backup.")
        }
    }

    private fun canonicalRecord(record: JSONObject): String {
        val canonical = JSONObject()
        backupFields.sorted().forEach { field -> canonical.put(field, record.opt(field) ?: JSONObject.NULL) }
        return canonical.toString()
    }

    private const val CALLS_FORMAT_VERSION = 2
}
