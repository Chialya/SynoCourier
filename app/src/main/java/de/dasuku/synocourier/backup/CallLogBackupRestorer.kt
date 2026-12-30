package de.dasuku.synocourier.backup

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.provider.CallLog
import org.json.JSONObject
import java.io.IOException
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

/** Anrufliste: Vergleich über alle acht Felder, mengenbasiert (identische Anrufe mehrfach möglich). */
object CallLogBackupRestorer : YearFileRestorer(
    runLabel = RunCoordinator.RESTORE_CALLS,
    logTag = "RESTORE_CALLS",
    label = { tr(R.string.anruflisten) },
    entryLabel = { tr(R.string.anruflisteneintrag) },
    folder = "Calls",
    dataset = "calls",
    formatVersion = 2,
    fileNamePattern = Regex("""^calls_(\d{4})\.json$"""),
    requiredPermissions = listOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG),
    contentUri = CallLog.Calls.CONTENT_URI
) {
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

    override val accessDeniedMessage get() =
        tr(R.string.android_verweigert_den_schreibzugriff_auf_die)

    override fun validateRecord(input: JSONObject, position: Int): JSONObject {
        val keys = input.keys().asSequence().toSet()
        if (keys != backupFields) {
            throw IOException(tr(R.string.anruflisteneintrag_enthaelt_nicht_exakt_die, position))
        }
        val number = input.opt("number")
        val date = input.opt("date")
        val type = input.opt("type")
        val duration = input.opt("duration")
        if (number !is String || number.isBlank() ||
            date !is Number || type !is Number || duration !is Number
        ) {
            throw IOException(tr(R.string.anruflisteneintrag_enthaelt_ungueltige, position))
        }
        listOf("subject", "phone_account_address").forEach { field ->
            val value = input.opt(field)
            if (value != null && value != JSONObject.NULL && value !is String) {
                throw IOException(tr(R.string.anruflisteneintrag_enthaelt_ein_ungueltiges, position, field))
            }
        }
        listOf("subscription_id", "block_reason").forEach { field ->
            val value = input.opt(field)
            if (value != null && value != JSONObject.NULL && value !is Number) {
                throw IOException(tr(R.string.anruflisteneintrag_enthaelt_ein_ungueltiges, position, field))
            }
        }
        return JSONObject().apply {
            backupFields.sorted().forEach { field -> put(field, input.opt(field) ?: JSONObject.NULL) }
        }
    }

    override fun readLocal(context: Context, from: Long, to: Long): LocalEntries {
        val cursor = context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            null,
            "date >= ? AND date <= ?",
            arrayOf(from.toString(), to.toString()),
            "date ASC"
        ) ?: throw IOException(tr(R.string.die_lokale_android_anrufliste_konnte_nicht))
        return cursor.use { c ->
            val occurrences = HashMap<String, Int>()
            while (c.moveToNext()) {
                val key = keyOf(SnapshotExporter.callRecord(c))
                occurrences[key] = (occurrences[key] ?: 0) + 1
            }
            LocalEntries(occurrences, c.columnNames.toSet())
        }
    }

    override fun contentValues(record: JSONObject, columns: Set<String>): ContentValues {
        val values = ContentValues()
        val number = record.getString("number")
        if ("number" in columns) {
            if (number == "unknown") values.putNull("number") else values.put("number", number)
        }
        putIfAvailable(values, record, columns, "date")
        putIfAvailable(values, record, columns, "type")
        putIfAvailable(values, record, columns, "duration")
        putIfAvailable(values, record, columns, "subject")
        putIfAvailable(values, record, columns, "subscription_id")
        putIfAvailable(values, record, columns, "phone_account_address")
        putIfAvailable(values, record, columns, "block_reason")

        if (!values.containsKey("number") || !values.containsKey("date") || !values.containsKey("type")) {
            throw IOException(tr(R.string.die_lokale_android_anrufliste_stellt_nicht))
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
            else -> throw IOException(tr(R.string.nicht_unterstuetzter_wert_im_anruflisten, key))
        }
    }

    override fun keyOf(record: JSONObject): String {
        val canonical = JSONObject()
        backupFields.sorted().forEach { field -> canonical.put(field, record.opt(field) ?: JSONObject.NULL) }
        return canonical.toString()
    }
}
