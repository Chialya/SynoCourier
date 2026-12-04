package de.dasuku.synocourier.backup

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.network.NasException
import de.dasuku.synocourier.network.SynologyFileStationClient
import de.dasuku.synocourier.backup.SignalBackupSynchronizer
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.locks.ReentrantLock

object BackupManager {
    data class ConnectionResult(val message: String, val apiInfo: String)

    data class Outcome(
        val ok: Boolean,
        val retryable: Boolean,
        val skipped: Boolean,
        val message: String
    )

    private data class ExportFile(val file: File, val remoteDirectory: String, val overwrite: Boolean)

    private val lock = ReentrantLock()

    fun runBackup(context: Context, config: BackupConfig): Outcome {
        if (!lock.tryLock()) {
            return Outcome(false, false, true, "Ein anderes Backup läuft bereits.")
        }

        val appContext = context.applicationContext
        val backupStarted = System.nanoTime()
        BackupLog.begin(context.applicationContext)
        BackupLog.event(context.applicationContext, "KONFIGURATION", "Backup-Sperre erhalten; Vorgang initialisiert")
        val exportDirectory = File(appContext.cacheDir, "synocourier-export")
        var client: SynologyFileStationClient? = null

        try {
            config.validate()
            BackupLog.event(appContext, "KONFIGURATION", "Zielpfad: ${config.targetPath}")
            val modulePreferences = appContext.getSharedPreferences("module_settings", Context.MODE_PRIVATE)
            val smsEnabled = modulePreferences.getBoolean("sms_enabled", false)
            val callLogEnabled = modulePreferences.getBoolean("call_log_enabled", false)
            val signalEnabled = modulePreferences.getBoolean("signal_enabled", false)
            BackupLog.event(appContext, "MODULE", "Aktiv: SMS=$smsEnabled, Anrufliste=$callLogEnabled, Signal=$signalEnabled")

            if (!smsEnabled && !callLogEnabled && !signalEnabled) {
                return Outcome(false, false, true, "Kein Backup-Modul aktiviert. Es wurde nichts gesichert.")
            }

            if (smsEnabled) checkPermission(appContext, Manifest.permission.READ_SMS, "SMS")
            if (callLogEnabled) checkPermission(appContext, Manifest.permission.READ_CALL_LOG, "Anrufliste")

            deleteContents(exportDirectory)
            if (!exportDirectory.isDirectory && !exportDirectory.mkdirs()) {
                return Outcome(false, false, false, "Temporäres Exportverzeichnis konnte nicht angelegt werden.")
            }

            val zone = ZoneId.systemDefault()
            val backupTime = LocalDateTime.now(zone)
            val today = backupTime.toLocalDate()
            val stamp = today.format(DateTimeFormatter.BASIC_ISO_DATE)
            val timeStamp = backupTime.format(DateTimeFormatter.ofPattern("HHmmss", Locale.ROOT))
            val years = buildList {
                add(today.year)
                if (today.monthValue == 1 && today.dayOfMonth <= 7) add(today.year - 1)
            }

            val basePath = normalizeBasePath(config.targetPath)
            val exports = ArrayList<ExportFile>()
            val summaries = ArrayList<String>()

            val nasClient = SynologyFileStationClient(appContext, config)
            client = nasClient
            val loginStarted = System.nanoTime()
            nasClient.login()
            val loginElapsed = elapsedMs(loginStarted)
            BackupLog.step(appContext, "DSM-Anmeldung", loginStarted, "erfolgreich")

            val baseListStarted = System.nanoTime()
            val remoteBaseEntries = nasClient.listDirectory(basePath)
            BackupLog.step(appContext, "NAS-Zielordner auflisten", baseListStarted, "${remoteBaseEntries.size} Einträge")
            var uploadsSkipped = 0
            val exportStarted = System.nanoTime()

            fun moduleFiles(folderName: String): List<SynologyFileStationClient.RemoteEntry> {
                val folder = remoteBaseEntries.firstOrNull { it.name == folderName } ?: return emptyList()
                if (!folder.isDirectory) throw IOException("NAS-Ziel '$basePath/$folderName' existiert als Datei.")
                return nasClient.listDirectory("$basePath/$folderName")
            }

            val remoteSmsFiles = if (smsEnabled) moduleFiles("SMS") else emptyList()
            val remoteCallFiles = if (callLogEnabled) moduleFiles("Calls") else emptyList()

            for (year in years) {
                if (smsEnabled) {
                    val smsName = "sms_" + year + "_" + stamp + "_" + timeStamp + ".json"
                    val smsFile = File(exportDirectory, smsName)
                    val count = SnapshotExporter.exportSms(appContext, smsFile, year, zone)
                    val localHash = md5(smsFile)
                    val matching = remoteSmsFiles.firstOrNull { it.name == smsName }
                    if (matching?.isDirectory == true) throw IOException("NAS-Ziel '$basePath/SMS/$smsName' existiert als Ordner.")
                    val remoteHash = matching?.let { nasClient.md5(it.path) }
                    if (remoteHash == localHash) {
                        uploadsSkipped++
                        summaries += "$year: SMS unverändert"
                    } else {
                        exports += ExportFile(smsFile, "$basePath/SMS", overwrite = matching != null)
                        summaries += "$year: $count SMS" + if (matching == null) " (neu)" else " (aktualisiert)"
                    }
                }

                if (callLogEnabled) {
                    val callsName = "calls_" + year + "_" + stamp + "_" + timeStamp + ".json"
                    val callsFile = File(exportDirectory, callsName)
                    val count = SnapshotExporter.exportCalls(appContext, callsFile, year, zone)
                    val localHash = md5(callsFile)
                    val matching = remoteCallFiles.firstOrNull { it.name == callsName }
                    if (matching?.isDirectory == true) throw IOException("NAS-Ziel '$basePath/Calls/$callsName' existiert als Ordner.")
                    val remoteHash = matching?.let { nasClient.md5(it.path) }
                    if (remoteHash == localHash) {
                        uploadsSkipped++
                        summaries += "$year: Anrufliste unverändert"
                    } else {
                        exports += ExportFile(callsFile, "$basePath/Calls", overwrite = matching != null)
                        summaries += "$year: $count Anrufe" + if (matching == null) " (neu)" else " (aktualisiert)"
                    }
                }
            }
            val exportElapsed = elapsedMs(exportStarted)
            BackupLog.step(appContext, "SMS-/Anruflisten-Export und Hashvergleich", exportStarted, "${exports.size} Dateien zum Upload; $uploadsSkipped unverändert")

            var allSizesVerified = true
            var uploadsPerformed = 0
            val transferStarted = System.nanoTime()
            for (export in exports) {
                nasClient.upload(export.file, export.remoteDirectory, overwrite = export.overwrite)
                uploadsPerformed++
                if (!nasClient.verifySize(export.remoteDirectory, export.file.name, export.file.length())) {
                    allSizesVerified = false
                }
            }
            val transferElapsed = elapsedMs(transferStarted)
            BackupLog.step(appContext, "SMS-/Anruflisten-Übertragung und Größenprüfung", transferStarted, "$uploadsPerformed Uploads; Größenprüfung vollständig=$allSizesVerified")

            if (!allSizesVerified) throw IOException("Mindestens eine neue Backup-Datei konnte auf der NAS nicht vollständig bestätigt werden. Alte Backups bleiben erhalten.")
            if (smsEnabled) cleanupDatedFiles(nasClient, "$basePath/SMS", "sms_")
            if (callLogEnabled) cleanupDatedFiles(nasClient, "$basePath/Calls", "calls_")

            val signalStarted = System.nanoTime()
            val signalSummary = if (signalEnabled) SignalBackupSynchronizer.sync(appContext, nasClient, basePath) else ""
            val signalElapsed = elapsedMs(signalStarted)
            BackupLog.step(appContext, "Signal-Synchronisierung", signalStarted, if (signalEnabled) signalSummary else "Modul deaktiviert")
            Log.i("SynoCourierBackup", "Timing: Export=" + exportElapsed + "ms, NAS-Login=" + loginElapsed + "ms, SMS/Calls=" + transferElapsed + "ms (" + uploadsPerformed + " Uploads, " + uploadsSkipped + " unverändert), Signal=" + signalElapsed + "ms, Gesamt=" + elapsedMs(backupStarted) + "ms; " + nasClient.listMetrics())
            val verification = if (allSizesVerified) {
                "Alle Dateien wurden auf der NAS anhand ihrer Größe bestätigt."
            } else {
                "Die Uploads wurden bestätigt; eine Größenprüfung war für mindestens eine Datei nicht verfügbar."
            }
            BackupLog.event(appContext, "ERGEBNIS", "Backup erfolgreich; Gesamtzeit ${elapsedMs(backupStarted)} ms; ${nasClient.listMetrics()}")
            return Outcome(true, false, false, summaries.joinToString("; ") + ". $verification" + if (signalSummary.isNotBlank()) " $signalSummary" else "")
        } catch (e: SecurityException) {
            BackupLog.failure(appContext, "ANDROID", e)
            return Outcome(false, false, false, "Android hat den Zugriff auf SMS oder Anrufliste verweigert.")
        } catch (e: NasException) {
            BackupLog.failure(appContext, "NAS", e)
            return Outcome(false, e.retryable, false, e.message ?: "NAS-Kommunikation fehlgeschlagen.")
        } catch (e: IOException) {
            BackupLog.failure(appContext, "DATEISYSTEM", e)
            return Outcome(false, false, false, "Export fehlgeschlagen: ${e.message ?: "Dateifehler"}.")
        } catch (e: Exception) {
            BackupLog.failure(appContext, "BACKUP", e)
            return Outcome(false, false, false, "Backup fehlgeschlagen: ${e.message ?: e.javaClass.simpleName}.")
        } finally {
            BackupLog.event(appContext, "BACKUP", "Vorgang beendet; Gesamtdauer ${elapsedMs(backupStarted)} ms")
            client?.logoutQuietly()
            deleteContents(exportDirectory)
            lock.unlock()
        }
    }

    fun testConnection(context: Context, config: BackupConfig): ConnectionResult {
        config.validate()
        val client = SynologyFileStationClient(context.applicationContext, config, timeoutMs = 15_000)
        try {
            client.login()
            return ConnectionResult(
                "Verbindung und DSM-Anmeldung erfolgreich.",
                client.apiInformation()
            )
        } finally {
            client.logoutQuietly()
        }
    }

    fun normalizeBasePath(path: String): String {
        val cleaned = path.trim().replace('\\', '/').replace(Regex("/+"), "/").trimEnd('/')
        val absolute = if (cleaned.startsWith("/")) cleaned else "/$cleaned"
        require(absolute.isNotBlank() && absolute != "/") { "Bitte einen NAS-Zielordner angeben." }
        require(!Regex("(^|/)\\.\\.(/|$)").containsMatchIn(absolute)) {
            "Der NAS-Zielpfad darf keine übergeordneten Verzeichnisse enthalten."
        }
        return absolute
    }

    private fun md5(file: File): String {
        val digest = java.security.MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun cleanupDatedFiles(
        client: SynologyFileStationClient,
        folder: String,
        prefix: String
    ) {
        data class BackupFile(val entry: SynologyFileStationClient.RemoteEntry, val date: LocalDate, val year: String, val time: String)
        val backups = client.listDirectory(folder).mapNotNull { entry ->
            if (entry.isDirectory) return@mapNotNull null
            val match = Regex("""^$prefix(\d{4})_(\d{8})(?:_(\d{6}))?\.json$""").matchEntire(entry.name)
                ?: return@mapNotNull null
            val year = match.groupValues[1]
            val dateText = match.groupValues[2]
            if (!dateText.startsWith(year)) return@mapNotNull null
            val date = runCatching { LocalDate.parse(dateText, DateTimeFormatter.BASIC_ISO_DATE) }.getOrNull()
                ?: return@mapNotNull null
            val time = match.groupValues[3].ifBlank { "000000" }
            BackupFile(entry, date, year, time)
        }
        val keepDays = backups.map { it.date }.distinct().sortedDescending().take(2).toSet()
        val latestByYearAndDay = backups.filter { it.date in keepDays }
            .groupBy { it.date to it.year }
            .mapValues { (_, files) -> files.maxOf { it.time } }
        backups.forEach { backup ->
            val latestTime = latestByYearAndDay[backup.date to backup.year]
            if (backup.date !in keepDays || backup.time != latestTime) {
                client.deletePath(backup.entry.path, recursive = false)
            }
        }
    }

    private fun elapsedMs(startNanos: Long): Long =
        (System.nanoTime() - startNanos) / 1_000_000L

    private fun checkPermission(context: Context, permission: String, label: String) {
        if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
            throw SecurityException("Die Berechtigung für $label fehlt.")
        }
    }

    private fun deleteContents(directory: File) {
        if (!directory.exists()) return
        directory.listFiles()?.forEach { child ->
            if (child.isDirectory) child.deleteRecursively() else child.delete()
        }
    }
}
