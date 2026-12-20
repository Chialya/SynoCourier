package de.dasuku.synocourier.backup

import android.content.Context
import android.util.Log
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.network.NasException
import de.dasuku.synocourier.network.SynologyFileStationClient
import de.dasuku.synocourier.backup.modules.BackupModules
import de.dasuku.synocourier.backup.modules.BackupProgress
import de.dasuku.synocourier.backup.modules.RunContext
import java.io.File
import java.io.IOException
import java.time.ZoneId
import de.dasuku.synocourier.settings.AppSettings
import de.dasuku.synocourier.permissions.Requirements

object BackupManager {
    data class ConnectionResult(val message: String, val apiInfo: String)

    data class Outcome(
        val ok: Boolean,
        val retryable: Boolean,
        val skipped: Boolean,
        val message: String,
        val cancelled: Boolean = false
    )

    fun runBackup(
        context: Context,
        config: BackupConfig,
        // true = „Jetzt sichern“: vollständiger Jahresabgleich; false = geplanter Lauf: fortlaufend.
        fullSync: Boolean = false,
        onProgress: (BackupProgress) -> Unit = {}
    ): Outcome {
        if (!RunCoordinator.tryAcquire(RunCoordinator.BACKUP)) {
            val running = RunCoordinator.running() ?: "Ein anderer Vorgang"
            // Läuft bereits ein Backup, entfällt dieser Lauf. Läuft eine Wiederherstellung,
            // wird ein geplanter Lauf später wiederholt (retryable), statt den Tag auszulassen.
            return if (running == RunCoordinator.BACKUP) {
                Outcome(false, false, true, "Ein anderes Backup läuft bereits.")
            } else {
                Outcome(false, true, false, "$running läuft gerade. Das Backup wurde nicht gestartet.")
            }
        }

        val appContext = context.applicationContext
        val backupStarted = System.nanoTime()
        BackupLog.begin(appContext)
        BackupLog.event(appContext, "KONFIGURATION", "Backup-Sperre erhalten; Vorgang initialisiert")
        val exportDirectory = File(appContext.cacheDir, "synocourier-export")
        var client: SynologyFileStationClient? = null

        try {
            config.validate()
            BackupLog.event(appContext, "KONFIGURATION", "Zielpfad: ${config.targetPath}")
            val modules = BackupModules.all.filter { it.isEnabled(appContext) }
            BackupLog.event(
                appContext,
                "MODULE",
                "Aktiv: " + BackupModules.all.joinToString { "${it.label}=${it in modules}" }
            )
            if (modules.isEmpty()) {
                return Outcome(false, false, true, "Kein Backup-Modul aktiviert. Es wurde nichts gesichert.")
            }
            modules.forEach { module ->
                module.requiredPermissions.forEach { checkPermission(appContext, it, module.label) }
            }

            deleteContents(exportDirectory)
            if (!exportDirectory.isDirectory && !exportDirectory.mkdirs()) {
                return Outcome(false, false, false, "Temporäres Exportverzeichnis konnte nicht angelegt werden.")
            }

            val continuousBackup = !fullSync
            BackupLog.event(
                appContext,
                "BACKUP_MODUS",
                if (continuousBackup) "Fortlaufender Abgleich" else "Vollständiger Jahresabgleich"
            )
            val basePath = normalizeBasePath(config.targetPath)

            val nasClient = SynologyFileStationClient(appContext, config)
            client = nasClient
            val loginStarted = System.nanoTime()
            nasClient.login()
            BackupLog.step(appContext, "DSM-Anmeldung", loginStarted, "erfolgreich")

            val baseListStarted = System.nanoTime()
            val remoteBaseEntries = nasClient.listDirectory(basePath)
            BackupLog.step(appContext, "NAS-Zielordner auflisten", baseListStarted, "${remoteBaseEntries.size} Einträge")

            val runContext = RunContext(
                app = appContext,
                client = nasClient,
                basePath = basePath,
                remoteBaseEntries = remoteBaseEntries,
                exportDirectory = exportDirectory,
                zone = ZoneId.systemDefault(),
                continuousBackup = continuousBackup,
                progressSink = onProgress
            )
            // Module nacheinander über dieselbe NAS-Sitzung; ein Fehler bricht den Lauf ab (wie bisher).
            val results = modules.mapIndexed { index, module ->
                RunCoordinator.throwIfBackupCancelled()
                runContext.beginModule(index, modules.size, module.label)
                val moduleStarted = System.nanoTime()
                val result = module.backup(runContext)
                BackupLog.step(appContext, "Modul ${module.label}", moduleStarted, result.summary)
                module to result
            }

            Log.i("SynoCourierBackup", "Gesamt=" + elapsedMs(backupStarted) + "ms; " + nasClient.listMetrics())
            BackupLog.event(appContext, "ERGEBNIS", "Backup erfolgreich; Gesamtzeit ${elapsedMs(backupStarted)} ms; ${nasClient.listMetrics()}")
            // Ergebnis: eine Zeile je Modul (Reihenfolge wie ausgeführt).
            val resultSummary = results.map { it.second.summary.trim().removeSuffix(".") }
                .filter { it.isNotBlank() }
                .joinToString("\n")
            return Outcome(true, false, false, resultSummary)
        } catch (e: RunCoordinator.CancelledException) {
            BackupLog.event(appContext, "BACKUP", "Vom Benutzer abgebrochen")
            return Outcome(false, false, false, "Backup abgebrochen.", cancelled = true)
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
            RunCoordinator.release(RunCoordinator.BACKUP)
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

    /** Ordnerliste für die Zielordner-Auswahl: `null` = Freigaben, sonst Unterordner von [path]. */
    fun listNasFolders(context: Context, config: BackupConfig, path: String?): List<SynologyFileStationClient.RemoteEntry> {
        config.validate()
        val client = SynologyFileStationClient(context.applicationContext, config, timeoutMs = 15_000)
        try {
            client.login()
            return if (path == null) client.listShares() else client.listSubfolders(path)
        } finally {
            client.logoutQuietly()
        }
    }

    /** Legt in der Zielordner-Auswahl einen Unterordner an und liefert dessen Pfad. */
    fun createNasFolder(context: Context, config: BackupConfig, parent: String, name: String): String {
        config.validate()
        val cleaned = name.trim()
        require(cleaned.isNotEmpty() && cleaned != "." && cleaned != ".." && !cleaned.contains('/') && !cleaned.contains('\\')) {
            "Ungültiger Ordnername."
        }
        val client = SynologyFileStationClient(context.applicationContext, config, timeoutMs = 15_000)
        try {
            client.login()
            client.createFolder(parent, cleaned)
            return "$parent/$cleaned"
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
        if (!Requirements.isGranted(context, permission)) {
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
