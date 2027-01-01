package de.dasuku.synocourier.backup

import android.content.Context
import android.os.Build
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.network.SynologyFileStationClient
import java.io.File
import java.util.UUID

/**
 * Lädt Ablauf- und Backup-Log nach „<Zielordner>/Logs“ auf das NAS (je Gerät zwei Dateien, werden überschrieben).
 * Nur aus Hintergrund-Threads aufrufen. Ein Fehler hier ändert nichts am Backup-Ergebnis.
 */
object LogUploader {
    fun upload(context: Context, config: BackupConfig, wifiOnly: Boolean) {
        val app = context.applicationContext
        val dir = File(app.cacheDir, "log-upload")
        runCatching {
            dir.mkdirs()
            val name = deviceName(app)
            // Texte vor der Anmeldung lesen, damit der Upload selbst nicht darin auftaucht.
            val files = listOf(
                File(dir, "${name}_Ablauf.txt").apply { writeText(FlowLog.read(app), Charsets.UTF_8) },
                File(dir, "${name}_Backup.txt").apply { writeText(BackupLog.read(app), Charsets.UTF_8) }
            )
            val remote = BackupManager.normalizeBasePath(config.targetPath) + "/Logs"
            val client = SynologyFileStationClient(app, config, timeoutMs = 30_000, wifiOnly = wifiOnly, recordContact = false)
            try {
                client.login()
                // Der Upload legt fehlende Ordner an; ein fehlender Zielordner darf so nicht neu entstehen.
                client.listSubfolders(remote.removeSuffix("/Logs"))
                files.forEach { client.upload(it, remote) }
            } finally {
                client.logoutQuietly()
            }
        }.onFailure { FlowLog.event(app, "LOG-UPLOAD", "Fehlgeschlagen: ${it.message ?: it.javaClass.simpleName}") }
        dir.deleteRecursively()
    }

    /** Modellname plus feste Zufallskennung, damit sich gleiche Handymodelle nicht überschreiben. */
    private fun deviceName(context: Context): String {
        val p = context.getSharedPreferences("diag_state", Context.MODE_PRIVATE)
        val id = p.getString("device_id", null)
            ?: UUID.randomUUID().toString().take(4).also { p.edit().putString("device_id", it).apply() }
        return Build.MODEL.replace(Regex("[^A-Za-z0-9]+"), "-").trim('-') + "_" + id
    }
}
