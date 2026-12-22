package de.dasuku.synocourier.backup

import android.Manifest
import android.app.role.RoleManager
import android.content.ContentValues
import android.content.Context
import android.provider.Telephony
import org.json.JSONObject
import java.io.IOException

/**
 * SMS: Android lässt nur die Standard-SMS-App schreiben.
 * Das Backup enthält alle Spalten, auch gerätespezifische (`_id`, `thread_id`, `read` …). Verglichen wird
 * deshalb nur über Zeit, Art, Nummer und Text; dieselbe SMS kann im Backup mehrfach stehen und wird einmal ergänzt.
 */
object SmsBackupRestorer : YearFileRestorer(
    runLabel = RunCoordinator.RESTORE_SMS,
    logTag = "RESTORE_SMS",
    label = "SMS",
    entryLabel = "SMS-Eintrag",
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

    override val accessDeniedMessage =
        "Android verweigert den Schreibzugriff auf die SMS. SynoCourier muss als Standard-SMS-App festgelegt sein"

    override fun checkAccess(context: Context) {
        if (context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_SMS) != true) {
            throw SecurityException("SynoCourier ist nicht die Standard-SMS-App.")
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
                        ?: throw IOException("$entryLabel $position enthält ein ungültiges Feld '$field'.")
                )
            }
        }
        if (!record.has("date") || !record.has("type")) {
            throw IOException("$entryLabel $position enthält ungültige Pflichtfelder.")
        }
        record.put("type", restoredType(record.getLong("type")))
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

    override fun keyOf(record: JSONObject): String =
        key(record.getLong("date"), record.getLong("type"), record.optString("address"), record.optString("body"))

    override fun readLocal(context: Context, from: Long, to: Long): LocalEntries {
        val cursor = context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf("date", "type", "address", "body"),
            "date >= ? AND date <= ?",
            arrayOf(from.toString(), to.toString()),
            "date ASC"
        ) ?: throw IOException("Die lokalen SMS konnten nicht gelesen werden.")
        return cursor.use { c ->
            val occurrences = HashMap<String, Int>()
            while (c.moveToNext()) {
                val key = key(c.getLong(0), restoredType(c.getLong(1)), c.getString(2).orEmpty(), c.getString(3).orEmpty())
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
        if (missing > 0) throw IOException("$missing SMS fehlen nach der Abschlussprüfung")
    }

    /** Unversendete SMS (Postausgang/Warteschlange) als „fehlgeschlagen“ führen, damit nichts erneut gesendet wird. */
    internal fun restoredType(type: Long): Long = when (type.toInt()) {
        Telephony.Sms.MESSAGE_TYPE_OUTBOX, Telephony.Sms.MESSAGE_TYPE_QUEUED -> Telephony.Sms.MESSAGE_TYPE_FAILED.toLong()
        else -> type
    }

    private fun key(date: Long, type: Long, address: String, body: String) = "$date|$type|$address|$body"
}
