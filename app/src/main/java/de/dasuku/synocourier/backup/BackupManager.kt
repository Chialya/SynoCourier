package de.dasuku.synocourier.backup

import android.content.Context
import android.util.Log
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.network.NasException
import de.dasuku.synocourier.network.SynologyFileStationClient
import de.dasuku.synocourier.backup.modules.BackupModules
import de.dasuku.synocourier.backup.modules.BackupProgress
import de.dasuku.synocourier.backup.modules.MissingPermissionException
import de.dasuku.synocourier.backup.modules.ModuleState
import de.dasuku.synocourier.backup.modules.ModuleStatus
import de.dasuku.synocourier.backup.modules.RunContext
import de.dasuku.synocourier.backup.modules.allOk
import de.dasuku.synocourier.backup.modules.message
import de.dasuku.synocourier.backup.modules.runEachModule
import de.dasuku.synocourier.security.CredentialVault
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
        val cancelled: Boolean = false,
        /** Ergebnis je Modul; leer, wenn der Lauf schon vorher gescheitert ist (z. B. Anmeldung). */
        val modules: List<ModuleStatus> = emptyList()
    ) {
        companion object {
            fun of(modules: List<ModuleStatus>) = Outcome(
                ok = modules.allOk(),
                retryable = modules.any { it.retryable },
                skipped = false,
                message = modules.message(),
                modules = modules
            )
        }
    }

    /** Der laufende Vorgang sichert nur einzelne Module (Nachlauf oder zweiter Versuch). */
    @Volatile private var partialRun = false

    fun runBackup(
        context: Context,
        config: BackupConfig,
        // true = „Jetzt sichern“: vollständiger Jahresabgleich; false = geplanter Lauf: fortlaufend.
        fullSync: Boolean = false,
        // Nur diese Module sichern (Kurznamen); null = alle eingeschalteten.
        onlyModules: Set<String>? = null,
        isFollowUp: Boolean = false,
        onProgress: (BackupProgress) -> Unit = {}
    ): Outcome {
        if (!RunCoordinator.tryAcquire(RunCoordinator.BACKUP)) {
            val running = RunCoordinator.running() ?: "Ein anderer Vorgang"
            // Läuft bereits ein Backup, entfällt dieser Lauf. Bei einer Wiederherstellung
            // versucht es ein geplanter Lauf nach 5 s noch einmal (retryable).
            return if (running == RunCoordinator.BACKUP && partialRun && !fullSync) {
                // Der laufende Vorgang ersetzt den geplanten Lauf nicht: 2. Versuch nach 5 s, dann Fehlermeldung.
                Outcome(false, true, false, "Ein Nachlauf läuft gerade. Das Backup wurde nicht gestartet.")
            } else if (running == RunCoordinator.BACKUP) {
                Outcome(false, false, true, "Ein anderes Backup läuft bereits.")
            } else {
                Outcome(false, true, false, "$running läuft gerade. Das Backup wurde nicht gestartet.")
            }
        }

        partialRun = onlyModules != null
        val appContext = context.applicationContext
        val backupStarted = System.nanoTime()
        BackupLog.begin(appContext)
        BackupLog.event(appContext, "KONFIGURATION", "Backup-Sperre erhalten; Vorgang initialisiert")
        val exportDirectory = File(appContext.cacheDir, "synocourier-export")
        var client: SynologyFileStationClient? = null

        try {
            config.validate()
            BackupLog.event(appContext, "KONFIGURATION", "Zielpfad: ${config.targetPath}")
            val modules = BackupModules.all.filter {
                it.isEnabled(appContext) && (onlyModules == null || it.label in onlyModules)
            }
            BackupLog.event(
                appContext,
                "MODULE",
                "Aktiv: " + BackupModules.all.joinToString { "${it.label}=${it in modules}" }
            )
            if (modules.isEmpty()) {
                return Outcome(false, false, true, "Kein Backup-Modul aktiviert. Es wurde nichts gesichert.")
            }
            deleteContents(exportDirectory)
            if (!exportDirectory.isDirectory && !exportDirectory.mkdirs()) {
                return Outcome(false, true, false, "Temporäres Exportverzeichnis konnte nicht angelegt werden.")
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
                isFollowUp = isFollowUp,
                progressSink = onProgress
            )
            // Module nacheinander über dieselbe NAS-Sitzung, jedes mit eigenem Ergebnis.
            val results = runEachModule(
                modules,
                label = { it.label },
                loginLost = { !CredentialVault.lastNasContactOk(appContext) },
                onFailure = { module, e -> BackupLog.failure(appContext, "MODUL ${module.label}", e) }
            ) { index, module ->
                runContext.beginModule(index, modules.size, module.label)
                module.requiredPermissions.forEach { checkPermission(appContext, it) }
                val moduleStarted = System.nanoTime()
                module.backup(runContext).also {
                    BackupLog.step(appContext, "Modul ${module.label}", moduleStarted, it.summary)
                }
            }

            val outcome = Outcome.of(results)
            Log.i("SynoCourierBackup", "Gesamt=" + elapsedMs(backupStarted) + "ms; " + nasClient.listMetrics())
            BackupLog.event(
                appContext,
                "ERGEBNIS",
                (if (outcome.ok) "Backup erfolgreich" else "Nicht gesichert: " +
                    results.filter { it.state == ModuleState.FAILED }.joinToString { it.label }) +
                    "; Gesamtzeit ${elapsedMs(backupStarted)} ms; ${nasClient.listMetrics()}"
            )
            return outcome
        } catch (e: RunCoordinator.CancelledException) {
            BackupLog.event(appContext, "BACKUP", "Vom Benutzer abgebrochen")
            return Outcome(false, false, false, "Backup abgebrochen.", cancelled = true)
        } catch (e: NasException) {
            BackupLog.failure(appContext, "NAS", e)
            return Outcome(false, e.retryable, false, e.message ?: "NAS-Kommunikation fehlgeschlagen.")
        } catch (e: IOException) {
            BackupLog.failure(appContext, "DATEISYSTEM", e)
            return Outcome(false, true, false, "Export fehlgeschlagen: ${e.message ?: "Dateifehler"}.")
        } catch (e: Exception) {
            BackupLog.failure(appContext, "BACKUP", e)
            return Outcome(false, true, false, "Backup fehlgeschlagen: ${e.message ?: e.javaClass.simpleName}.")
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

    private fun checkPermission(context: Context, permission: String) {
        if (!Requirements.isGranted(context, permission)) throw MissingPermissionException(permission)
    }

    private fun deleteContents(directory: File) {
        if (!directory.exists()) return
        directory.listFiles()?.forEach { child ->
            if (child.isDirectory) child.deleteRecursively() else child.delete()
        }
    }
}
