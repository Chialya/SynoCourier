package de.dasuku.synocourier.backup.modules

import android.content.Context
import de.dasuku.synocourier.backup.BackupManager
import de.dasuku.synocourier.backup.WhatsAppSyncPlan
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.network.SynologyFileStationClient
import java.util.Date
import java.util.Locale
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

/** Ein auf dem NAS gefundenes Backup, das im Wizard zur Auswahl steht. */
data class RestoreItem(
    val name: String,
    val path: String,
    val displayTimestamp: String,
    val detail: String,
    val sortTimestamp: Long,
    /** Kalenderjahr bei SMS/Anrufliste, sonst null. */
    val year: Int? = null
) : java.io.Serializable

/** Listet die NAS-Backups eines Moduls für den Wiederherstellungs-Wizard (Modul-IDs: sms, calls, signal, whatsapp). */
object RestoreCatalog {
    fun list(
        context: Context,
        config: BackupConfig,
        module: String
    ): List<RestoreItem> {
        config.validate()
        val basePath = BackupManager.normalizeBasePath(config.targetPath)
        val moduleFolder = when (module) {
            "sms" -> "SMS"
            "calls" -> "Calls"
            "signal" -> "SignalBackups"
            "whatsapp" -> WhatsAppSyncPlan.REMOTE_ROOT
            else -> throw IllegalArgumentException(tr(R.string.unbekanntes_wiederherstellungsmodul))
        }

        val client = SynologyFileStationClient(context.applicationContext, config)
        try {
            client.login()
            val baseEntry = client.listDirectory(basePath)
                .firstOrNull { it.name == moduleFolder }
                ?: return emptyList()
            if (!baseEntry.isDirectory) {
                throw java.io.IOException(tr(R.string.der_nas_ordner_ist_keine_verzeichnisstruktur, basePath, moduleFolder))
            }

            return client.listDirectory(baseEntry.path).mapNotNull { entry ->
                when (module) {
                    "sms", "calls" -> {
                        if (entry.isDirectory || !entry.name.endsWith(".json", ignoreCase = true)) {
                            return@mapNotNull null
                        }
                        val prefix = if (module == "sms") "sms" else "calls"
                        val dateMatch = Regex("""^${prefix}_(\d{4})(?:_(\d{8})(?:_(\d{6}))?)?\.json$""")
                            .matchEntire(entry.name) ?: return@mapNotNull null
                        if (module == "calls" && dateMatch.groupValues[2].isNotBlank()) {
                            return@mapNotNull null
                        }
                        val yearText = dateMatch.groupValues[1]
                        val dateText = dateMatch.groupValues[2].ifBlank { yearText + "0101" }
                        val backupDate = runCatching {
                            java.text.SimpleDateFormat("yyyyMMdd", Locale.ROOT).apply {
                                isLenient = false
                            }.parse(dateText)?.takeIf {
                                java.text.SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(it) == dateText
                            }
                        }.getOrNull()
                        val filenameTimestamp = dateMatch.groupValues[3].takeIf { it.isNotBlank() }?.let { time ->
                            runCatching {
                                java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).apply {
                                    isLenient = false
                                }.parse(dateText + "_" + time)?.takeIf {
                                    java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(it) == dateText + "_" + time
                                }
                            }.getOrNull()
                        }
                        val legacyTimestamp = if (filenameTimestamp == null) entry.creationTimeMillis?.let { Date(it) } else null
                        val sortTime = filenameTimestamp?.time ?: legacyTimestamp?.time ?: backupDate?.time ?: 0L
                        val displayTime = (filenameTimestamp ?: legacyTimestamp)?.let {
                            java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMANY).format(it)
                        } ?: backupDate?.takeIf { dateMatch.groupValues[2].isNotBlank() }?.let {
                            java.text.SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY).format(it)
                        } ?: tr(R.string.datum_nicht_verfuegbar)
                        RestoreItem(
                            name = entry.name,
                            path = entry.path,
                            displayTimestamp = "$yearText - $displayTime",
                            detail = tr(R.string.datei, formatRestoreBackupSize(entry.size)),
                            sortTimestamp = sortTime,
                            year = yearText.toInt()
                        )
                    }
                    "whatsapp" -> {
                        if (!entry.isDirectory || (entry.name != WhatsAppSyncPlan.FOLDER && !entry.name.startsWith(WhatsAppSyncPlan.PREVIOUS_PREFIX))) {
                            return@mapNotNull null
                        }
                        // Zeitpunkt der neuesten Chat-Sicherung; ohne sie ist der Stand unvollständig.
                        val databases = client.listDirectory(entry.path).firstOrNull { it.isDirectory && it.name == "Databases" }
                            ?: return@mapNotNull null
                        val chats = client.listDirectory(databases.path).filter { !it.isDirectory && !WhatsAppSyncPlan.isTemporary(it.name) }
                        if (chats.none { WhatsAppSyncPlan.isMainDatabase("Databases/${it.name}") }) return@mapNotNull null
                        val savedAt = chats.mapNotNull { it.creationTimeMillis }.maxOrNull()
                        RestoreItem(
                            name = entry.name,
                            path = entry.path,
                            displayTimestamp = savedAt?.let { java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMANY).format(Date(it)) }
                                ?: tr(R.string.datum_nicht_verfuegbar),
                            detail = tr(R.string.backup_ordner, "WhatsApp"),
                            sortTimestamp = savedAt ?: 0L
                        )
                    }
                    else -> {
                        val folderPrefix = "signal-backup-"
                        if (!entry.isDirectory || !entry.name.startsWith(folderPrefix)) {
                            return@mapNotNull null
                        }
                        val signalStamp = entry.name.removePrefix(folderPrefix)
                        val parsed = parseRestoreSignalTimestamp(signalStamp)
                        RestoreItem(
                            name = entry.name,
                            path = entry.path,
                            displayTimestamp = parsed?.second ?: tr(R.string.datum_nicht_lesbar),
                            detail = tr(R.string.backup_ordner, "Signal"),
                            sortTimestamp = parsed?.first ?: 0L
                        )
                    }
                }
            }.sortedWith(compareByDescending<RestoreItem> { it.year ?: 0 }.thenByDescending { it.sortTimestamp }.thenByDescending { it.name })
        } finally {
            client.logoutQuietly()
        }
    }

    private fun parseRestoreSignalTimestamp(value: String): Pair<Long, String>? {
        val formats = listOf(
            "yyyy-MM-dd-HH-mm-ss" to "dd.MM.yyyy HH:mm:ss",
            "yyyy-MM-dd-HH-mm" to "dd.MM.yyyy HH:mm"
        )
        for ((inputPattern, outputPattern) in formats) {
            val parser = java.text.SimpleDateFormat(inputPattern, Locale.ROOT).apply {
                isLenient = false
            }
            val parsed = runCatching { parser.parse(value) }.getOrNull() ?: continue
            if (parser.format(parsed) != value) continue
            val display = java.text.SimpleDateFormat(outputPattern, Locale.GERMANY).format(parsed)
            return parsed.time to display
        }
        return null
    }

    private fun formatRestoreBackupSize(size: Long): String = when {
        size >= 1024L * 1024L -> String.format(Locale.GERMANY, "%.1f MB", size / (1024.0 * 1024.0))
        size >= 1024L -> tr(R.string.groesse_kb, size / 1024L)
        else -> tr(R.string.groesse_byte, size)
    }
}
