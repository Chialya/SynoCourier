package de.dasuku.synocourier.backup

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.provider.Telephony
import org.json.JSONObject
import java.io.IOException
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

/**
 * SMS: Android lässt nur die Standard-SMS-App schreiben.
 * Das Backup enthält alle Spalten, auch gerätespezifische (`_id`, `thread_id`, `read` …). Verglichen wird
 * deshalb nur über Zeit, Art, Nummer und Text; dieselbe SMS kann im Backup mehrfach stehen und wird einmal ergänzt.
 */
object SmsBackupRestorer : YearFileRestorer(
    runLabel = RunCoordinator.RESTORE_SMS,
    logTag = "RESTORE_SMS",
    label = { "SMS" },
    entryLabel = { tr(R.string.sms_eintrag) },
    folder = "SMS",
    dataset = "sms",
    formatVersion = 1,
    // Jahresdatei oder älteres datiertes Backup (sms_YYYY_yyyyMMdd[_HHmmss].json).
    fileNamePattern = Regex("""^sms_(\d{4})(?:_\d{8}(?:_\d{6})?)?\.json$"""),
    requiredPermissions = listOf(Manifest.permission.READ_SMS),
    contentUri = Telephony.Sms.CONTENT_URI
) {
    private val textFields = listOf("address", "body", "subject", "service_center")
    private val numberFields = listOf(
        "date", "date_sent", "type", "read", "seen", "status",
        "protocol", "reply_path_present", "locked", "error_code"
    )

    override val accessDeniedMessage get() =
        tr(R.string.android_verweigert_den_schreibzugriff_auf_die_2)

    override fun checkAccess(context: Context) {
        if (!SmsAppReminder.isDefaultSmsApp(context)) {
            throw SecurityException(tr(R.string.synocourier_ist_nicht_die_standard_sms_app))
        }
        super.checkAccess(context)
    }

    override fun validateRecord(input: JSONObject, position: Int): JSONObject {
        val record = JSONObject()
        textFields.forEach { field ->
            val value = input.opt(field)
            if (value != null && value != JSONObject.NULL) record.put(field, value.toString())
        }
        numberFields.forEach { field ->
            when (val value = input.opt(field)) {
                null, JSONObject.NULL -> Unit
                is Number -> record.put(field, value.toLong())
                else -> record.put(
                    field,
                    value.toString().trim().toLongOrNull()
                        ?: throw IOException(tr(R.string.enthaelt_ein_ungueltiges_feld, entryLabel(), position, field))
                )
            }
        }
        if (!record.has("date") || !record.has("type")) {
            throw IOException(tr(R.string.enthaelt_ungueltige_pflichtfelder, entryLabel(), position))
        }
        record.put("type", SnapshotExporter.restorableSmsType(record.getLong("type")))
        return record
    }

    override fun consolidate(context: Context, records: List<JSONObject>): List<JSONObject> {
        // Entwürfe auslassen: Android löscht beim Einfügen den vorhandenen Entwurf derselben Unterhaltung.
        val messages = records.filter { it.getLong("type") != Telephony.Sms.MESSAGE_TYPE_DRAFT.toLong() }
        // Bei mehreren Fassungen derselben SMS gilt die zuletzt gesicherte (z. B. inzwischen gelesen).
        val distinct = messages.associateBy(::keyOf).values.toList()
        BackupLog.event(
            context,
            logTag,
            "${records.size - messages.size} Entwürfe ausgelassen; ${messages.size - distinct.size} Mehrfachfassungen zusammengefasst."
        )
        return distinct
    }

    override fun keyOf(record: JSONObject): String = SnapshotExporter.smsKey(record)

    override fun readLocal(context: Context, from: Long, to: Long): LocalEntries {
        val cursor = context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf("date", "type", "address", "body"),
            "date >= ? AND date <= ?",
            arrayOf(from.toString(), to.toString()),
            "date ASC"
        ) ?: throw IOException(tr(R.string.die_lokalen_sms_konnten_nicht_gelesen_werden))
        return cursor.use { c ->
            val occurrences = HashMap<String, Int>()
            while (c.moveToNext()) {
                val key = SnapshotExporter.smsKey(c.getLong(0), c.getLong(1), c.getString(2).orEmpty(), c.getString(3).orEmpty())
                occurrences[key] = (occurrences[key] ?: 0) + 1
            }
            LocalEntries(occurrences, emptySet())
        }
    }

    override fun contentValues(record: JSONObject, columns: Set<String>): ContentValues = ContentValues().apply {
        textFields.forEach { field -> if (record.has(field)) put(field, record.getString(field)) }
        numberFields.forEach { field -> if (record.has(field)) put(field, record.getLong(field)) }
        // SIM-Kennung gilt nur auf dem Ursprungsgerät. Unterhaltung (thread_id) ordnet Android selbst zu.
        put(Telephony.Sms.SUBSCRIPTION_ID, -1)
    }

    override fun verify(context: Context, records: List<JSONObject>, from: Long, to: Long) {
        val present = readLocal(context, from, to).occurrences
        val missing = records.count { keyOf(it) !in present }
        if (missing > 0) throw IOException(tr(R.string.sms_fehlen_nach_der_abschlusspruefung, missing))
    }
}
