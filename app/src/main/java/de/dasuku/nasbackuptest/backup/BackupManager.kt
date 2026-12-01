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
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.locks.ReentrantLock

object BackupManager {
    data class ConnectionResult(val message: String, val apiInfo: String)

    data class Outcome(
        val ok: Boolean,
        val retryable: Boolean,
        val skipped: Boolean,
        val message: String
    )

    private data class ExportFile(val file: File, val remoteDirectory: String)

    private val lock = ReentrantLock()

    fun runBackup(context: Context, config: BackupConfig): Outcome {
        if (!lock.tryLock()) {
            return Outcome(false, false, true, "Ein anderes Backup läuft bereits.")
        }

        val appContext = context.applicationContext
        val backupStarted = System.nanoTime()
        val exportDirectory = File(appContext.cacheDir, "synocourier-export")
        var client: SynologyFileStationClient? = null

        try {
            config.validate()
            val modulePreferences = appContext.getSharedPreferences("module_settings", Context.MODE_PRIVATE)
            val smsEnabled = modulePreferences.getBoolean("sms_enabled", false)
            val callLogEnabled = modulePreferences.getBoolean("call_log_enabled", false)
            val signalEnabled = modulePreferences.getBoolean("signal_enabled", false)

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
            val today = LocalDate.now(zone)
            val stamp = today.format(DateTimeFormatter.BASIC_ISO_DATE)
            val years = buildList {
                add(today.year)
                if (today.monthValue == 1 && today.dayOfMonth <= 7) add(today.year - 1)
            }

            val basePath = normalizeBasePath(config.targetPath)
            val exports = ArrayList<ExportFile>()
            val summaries = ArrayList<String>()

            client = SynologyFileStationClient(appContext, config)
            val loginStarted = System.nanoTime()
            client.login()
            val loginElapsed = elapsedMs(loginStarted)

            // Die Tagesdateien sind unveränderlich und werden nur einmal täglich erzeugt.
            // Deshalb genügt ein Abgleich ihrer Namen auf der NAS; lokale Inhalts-Hashes entfallen.
            val remoteBaseEntries = client.listDirectory(basePath)
            var uploadsSkipped = 0
            val exportStarted = System.nanoTime()
            for (year in years) {
                val smsName = "sms_${year}_${stamp}.json"
                val callsName = "calls_${year}_${stamp}.json"

                val smsCount = if (smsEnabled) {
                    val remoteFolder = remoteBaseEntries.firstOrNull { it.name == "SMS" }
                    if (remoteFolder != null && !remoteFolder.isDirectory) {
                        throw IOException("NAS-Ziel '$basePath/SMS' existiert als Datei.")
                    }
                    val alreadyPresent = remoteFolder != null &&
                        client.listDirectory("$basePath/SMS").any { !it.isDirectory && it.name == smsName }
                    if (alreadyPresent) {
                        uploadsSkipped++
                        summaries += "$year: SMS-Tagesdatei bereits vorhanden"
                        0
                    } else {
                        val smsFile = File(exportDirectory, smsName)
                        val count = SnapshotExporter.exportSms(appContext, smsFile, year, zone)
                        exports += ExportFile(smsFile, "$basePath/SMS")
                        count
                    }
                } else 0

                val callsCount = if (callLogEnabled) {
                    val remoteFolder = remoteBaseEntries.firstOrNull { it.name == "Calls" }
                    if (remoteFolder != null && !remoteFolder.isDirectory) {
                        throw IOException("NAS-Ziel '$basePath/Calls' existiert als Datei.")
                    }
                    val alreadyPresent = remoteFolder != null &&
                        client.listDirectory("$basePath/Calls").any { !it.isDirectory && it.name == callsName }
                    if (alreadyPresent) {
                        uploadsSkipped++
                        summaries += "$year: Anruf-Tagesdatei bereits vorhanden"
                        0
                    } else {
                        val callsFile = File(exportDirectory, callsName)
                        val count = SnapshotExporter.exportCalls(appContext, callsFile, year, zone)
                        exports += ExportFile(callsFile, "$basePath/Calls")
                        count
                    }
                } else 0

                if ((smsEnabled || callLogEnabled) && smsCount + callsCount > 0) {
                    summaries += "$year: $smsCount SMS, $callsCount Anrufe"
                }
            }
            val exportElapsed = elapsedMs(exportStarted)

            var allSizesVerified = true
            var uploadsPerformed = 0
            val transferStarted = System.nanoTime()
            for (export in exports) {
                client.upload(export.file, export.remoteDirectory, overwrite = false)
                uploadsPerformed++
                if (!client.verifySize(export.remoteDirectory, export.file.name, export.file.length())) {
                    allSizesVerified = false
                }
            }
            val transferElapsed = elapsedMs(transferStarted)

            val signalStarted = System.nanoTime()
            val signalSummary = if (signalEnabled) SignalBackupSynchronizer.sync(appContext, client, basePath) else ""
            val signalElapsed = elapsedMs(signalStarted)
            Log.i("SynoCourierBackup", "Timing: Export=" + exportElapsed + "ms, NAS-Login=" + loginElapsed + "ms, SMS/Calls=" + transferElapsed + "ms (" + uploadsPerformed + " Uploads, " + uploadsSkipped + " unverändert), Signal=" + signalElapsed + "ms, Gesamt=" + elapsedMs(backupStarted) + "ms; " + client.listMetrics())
            val verification = if (allSizesVerified) {
                "Alle Dateien wurden auf der NAS anhand ihrer Größe bestätigt."
            } else {
                "Die Uploads wurden bestätigt; eine Größenprüfung war für mindestens eine Datei nicht verfügbar."
            }
            return Outcome(true, false, false, summaries.joinToString("; ") + ". $verification" + if (signalSummary.isNotBlank()) " $signalSummary" else "")
        } catch (e: SecurityException) {
            return Outcome(false, false, false, "Android hat den Zugriff auf SMS oder Anrufliste verweigert.")
        } catch (e: NasException) {
            return Outcome(false, e.retryable, false, e.message ?: "NAS-Kommunikation fehlgeschlagen.")
        } catch (e: IOException) {
            return Outcome(false, false, false, "Export fehlgeschlagen: ${e.message ?: "Dateifehler"}.")
        } catch (e: Exception) {
            return Outcome(false, false, false, "Backup fehlgeschlagen: ${e.message ?: e.javaClass.simpleName}.")
        } finally {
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
