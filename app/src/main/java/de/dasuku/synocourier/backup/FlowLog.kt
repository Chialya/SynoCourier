package de.dasuku.synocourier.backup

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ablaufprotokoll: Worker-Ausführung, Zeitplan, Voraussetzungen und Einstellungsänderungen.
 * Wird nie durch einen Backup-Vorgang geleert (im Unterschied zum [BackupLog]).
 */
object FlowLog {
    private const val PREFS = "backup_flow_log"
    private const val KEY_TEXT = "entries"
    private const val MAX_CHARS = 60_000
    private val lock = Any()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun event(context: Context, category: String, message: String) {
        val stamp = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.GERMANY).format(Date())
        synchronized(lock) {
            val p = prefs(context)
            val old = p.getString(KEY_TEXT, "").orEmpty()
            p.edit().putString(KEY_TEXT, (old + "[$stamp] [$category] $message\n").takeLast(MAX_CHARS)).apply()
        }
    }

    fun read(context: Context): String = prefs(context).getString(KEY_TEXT, "").orEmpty()
}
