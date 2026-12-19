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
import java.util.Locale
import java.util.UUID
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
            val continuousBackup = modulePreferences.getBoolean("continuous_backup_enabled", false)
            BackupLog.event(
                appContext,
                "BACKUP_MODUS",
                if (continuousBackup) "Fortlaufender Abgleich" else "Vollständiger Jahresabgleich"
            )
            val smsYears = if (smsEnabled) SnapshotExporter.availableYears(appContext, "sms", zone) else emptyList()
            val callYears = if (callLogEnabled) SnapshotExporter.availableYears(appContext, "calls", zone) else emptyList()

            val basePath = normalizeBasePath(config.targetPath)
            val exports = ArrayList<ExportFile>()
            var smsTotal = 0
            var callsTotal = 0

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
            val currentYear = LocalDate.now(zone).year
            val smsYearsToProcess = if (smsEnabled) {
                yearsToProcess(smsYears, remoteSmsFiles, "sms_", currentYear, continuousBackup)
            } else emptyList()
            val callYearsToProcess = if (callLogEnabled) {
                yearsToProcess(callYears, remoteCallFiles, "calls_", currentYear, continuousBackup)
            } else emptyList()
            val years = (smsYearsToProcess + callYearsToProcess).distinct().sorted()

            for (year in years) {
                if (smsEnabled && year in smsYearsToProcess) {
                    val smsName = "sms_" + year + ".json"
                    val matching = remoteSmsFiles.firstOrNull { it.name == smsName }
                    if (matching?.isDirectory == true) {
                        throw IOException("NAS-Ziel '$basePath/SMS/$smsName' existiert als Ordner.")
                    }
                    val existingFile = matching?.let { remote ->
                        File(exportDirectory, "nas-" + smsName).also { local ->
                            nasClient.downloadToFile(remote.path, local, remote.size)
                        }
                    }
                    val smsFile = File(exportDirectory, smsName)
                    val result = SnapshotExporter.mergeSms(
                        appContext, smsFile, existingFile, year, zone, continuousBackup
                    )
                    smsTotal += result.totalRecords
                    if (result.addedRecords > 0) {
                        exports += ExportFile(smsFile, "$basePath/SMS", overwrite = matching != null)
                    } else {
                        uploadsSkipped++
                    }
                }

                if (callLogEnabled && year in callYearsToProcess) {
                    val callsName = "calls_" + year + ".json"
                    val matching = remoteCallFiles.firstOrNull { it.name == callsName }
                    if (matching?.isDirectory == true) {
                        throw IOException("NAS-Ziel '$basePath/Calls/$callsName' existiert als Ordner.")
                    }
                    val existingFile = matching?.let { remote ->
                        File(exportDirectory, "nas-" + callsName).also { local ->
                            nasClient.downloadToFile(remote.path, local, remote.size)
                        }
                    }
                    val callsFile = File(exportDirectory, callsName)
                    val result = SnapshotExporter.mergeCalls(
                        appContext, callsFile, existingFile, year, zone, continuousBackup
                    )
                    callsTotal += result.totalRecords
                    if (result.addedRecords > 0) {
                        exports += ExportFile(callsFile, "$basePath/Calls", overwrite = matching != null)
                    } else {
                        uploadsSkipped++
                    }
                }
            }
            val exportElapsed = elapsedMs(exportStarted)
            BackupLog.step(appContext, "SMS-/Anruflisten-Jahresabgleich", exportStarted, "${exports.size} Jahresdateien zum Upload; $uploadsSkipped unverändert")

            var uploadsPerformed = 0
            val transferStarted = System.nanoTime()
            for (export in exports) {
                publishYearFile(nasClient, export)
                uploadsPerformed++
            }
            val transferElapsed = elapsedMs(transferStarted)
            BackupLog.step(
                appContext,
                "SMS-/Anruflisten-Jahresdateien übertragen und geprüft",
                transferStarted,
                "$uploadsPerformed Dateien veröffentlicht; jede neue Jahresdatei wurde vor dem Austausch geprüft"
            )

            val signalStarted = System.nanoTime()
            val signalSummary = if (signalEnabled) SignalBackupSynchronizer.sync(appContext, nasClient, basePath) else ""
            val signalElapsed = elapsedMs(signalStarted)
            BackupLog.step(appContext, "Signal-Synchronisierung", signalStarted, if (signalEnabled) signalSummary else "Modul deaktiviert")
            Log.i("SynoCourierBackup", "Timing: Export=" + exportElapsed + "ms, NAS-Login=" + loginElapsed + "ms, SMS/Calls=" + transferElapsed + "ms (" + uploadsPerformed + " Uploads, " + uploadsSkipped + " unverändert), Signal=" + signalElapsed + "ms, Gesamt=" + elapsedMs(backupStarted) + "ms; " + nasClient.listMetrics())
            BackupLog.event(appContext, "ERGEBNIS", "Backup erfolgreich; Gesamtzeit ${elapsedMs(backupStarted)} ms; ${nasClient.listMetrics()}")
            val moduleSummary = buildList {
                if (smsEnabled) add("$smsTotal SMS")
                if (callLogEnabled) add("$callsTotal Anrufe")
            }.joinToString(", ")
            val resultSummary = listOf(moduleSummary, signalSummary)
                .filter { it.isNotBlank() }
                .joinToString(". ")
            return Outcome(true, false, false, resultSummary)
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

    /**
     * Veröffentlicht eine aktualisierte Jahresdatei ohne das bisherige NAS-Backup
     * vor erfolgreicher Prüfung zu entfernen. Die neue Datei wird zuerst unter
     * einem temporären Namen übertragen und geprüft. Erst danach wird die alte
     * Datei umbenannt und die geprüfte neue Datei an ihren endgültigen Namen gesetzt.
     */
    private fun publishYearFile(client: SynologyFileStationClient, export: ExportFile) {
        val directory = export.remoteDirectory
        val finalName = export.file.name
        val finalPath = "$directory/$finalName"
        val pendingName = ".$finalName.pending-" + UUID.randomUUID().toString()
        val previousName = ".$finalName.previous-" + UUID.randomUUID().toString()
        val pendingPath = "$directory/$pendingName"
        val previousPath = "$directory/$previousName"

        client.upload(
            export.file,
            directory,
            overwrite = false,
            remoteFileName = pendingName
        )
        if (!client.verifySize(directory, pendingName, export.file.length())) {
            throw IOException("Die temporäre Jahresdatei $pendingName konnte auf der NAS nicht vollständig geprüft werden. Die bisherige Jahresdatei blieb unangetastet.")
        }

        var previousMoved = false
        try {
            if (export.overwrite) {
                client.renamePath(finalPath, previousName)
                previousMoved = true
            }
            client.renamePath(pendingPath, finalName)
            if (!client.verifySize(directory, finalName, export.file.length())) {
                throw IOException("Die veröffentlichte Jahresdatei $finalName konnte nicht bestätigt werden.")
            }
        } catch (error: Exception) {
            if (previousMoved) {
                val failedName = ".$finalName.failed-" + UUID.randomUUID().toString()
                runCatching { client.renamePath(finalPath, failedName) }
                val restoreOld = runCatching { client.renamePath(previousPath, finalName) }
                if (restoreOld.isFailure) {
                    throw IOException(
                        "Die neue Jahresdatei konnte nicht bestätigt werden und die vorherige Datei ließ sich nicht an ihren ursprünglichen Namen zurücksetzen. Die alte Datei bleibt unter '$previousPath' erhalten.",
                        error
                    )
                }
            }
            throw error
        }

        if (previousMoved) {
            runCatching { client.deletePath(previousPath, recursive = false) }
                .onFailure {
                    Log.w("SynoCourierBackup", "Vorherige Jahresdatei bleibt zusätzlich erhalten: $previousPath", it)
                }
        }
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

    /**
     * Bestimmt die Jahresdateien für den fortlaufenden Abgleich anhand des NAS-Bestands.
     * Existiert die Datei des aktuellen Jahres, wird nur dieses Jahr geprüft.
     * Andernfalls wird ab dem jüngsten vorhandenen NAS-Jahr bis zum aktuellen Jahr
     * fortgeschrieben. Ohne NAS-Jahresdatei dient der lokale Bestand als Ausgangspunkt.
     */
    private fun yearsToProcess(
        localYears: List<Int>,
        remoteFiles: List<SynologyFileStationClient.RemoteEntry>,
        prefix: String,
        currentYear: Int,
        continuous: Boolean
    ): List<Int> {
        if (!continuous) return localYears
        val yearPattern = Regex("^" + Regex.escape(prefix) + "(\\d{4})\\.json$")
        val remoteYears = remoteFiles.mapNotNull { entry ->
            val match = yearPattern.matchEntire(entry.name) ?: return@mapNotNull null
            if (entry.isDirectory) {
                throw IOException("NAS-Jahresdatei '${entry.name}' existiert als Ordner.")
            }
            match.groupValues[1].toIntOrNull()
        }.filter { it <= currentYear }

        if (currentYear in remoteYears) {
            return localYears.filter { it == currentYear }
        }

        val startYear = remoteYears.maxOrNull() ?: localYears.minOrNull() ?: return emptyList()
        return localYears.filter { it in startYear..currentYear }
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
