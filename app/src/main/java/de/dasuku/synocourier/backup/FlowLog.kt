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
    private val log = TextLogFile("flow.log", 60_000, legacyPrefs = "backup_flow_log", legacyKey = "entries")

    fun event(context: Context, category: String, message: String) {
        val stamp = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.GERMANY).format(Date())
        log.append(context, "[$stamp] [$category] $message")
    }

    fun read(context: Context): String = log.read(context)
}
