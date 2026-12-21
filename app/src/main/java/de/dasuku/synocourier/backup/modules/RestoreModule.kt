package de.dasuku.synocourier.backup.modules

import android.content.Context
import de.dasuku.synocourier.backup.CallLogBackupRestorer
import de.dasuku.synocourier.backup.SignalBackupRestorer
import de.dasuku.synocourier.backup.WhatsAppBackupRestorer
import de.dasuku.synocourier.model.BackupConfig

/** Einheitlicher Fortschritt für den Wizard: Stufe, Zähler-Text und Anteil (0..1). */
data class RestoreProgress(val stage: String, val counter: String, val fraction: Float)

/** Ergebnis einer Wiederherstellung als fertiger Anzeigetext. */
data class RestoreOutcome(val summary: String)

/**
 * Gemeinsame Schnittstelle für echte Wiederherstellungen.
 * Modul-IDs entsprechen dem Wizard (calls, signal). SMS und WhatsApp sind noch Simulation und daher nicht registriert.
 */
interface RestoreModule {
    val id: String
    val initialStage: String
    fun listBackups(context: Context, config: BackupConfig): List<RestoreItem> =
        RestoreCatalog.list(context, config, id)
    suspend fun restore(
        context: Context,
        config: BackupConfig,
        backupPath: String,
        replaceExisting: Boolean,
        onProgress: suspend (RestoreProgress) -> Unit
    ): RestoreOutcome
    fun runningHint(replaceExisting: Boolean): String
    fun failureText(error: String, replaceExisting: Boolean): String
    val unknownError: String
}

object CallsRestoreModule : RestoreModule {
    override val id = "calls"
    override val initialStage = "Anruflisten-Backup wird geladen …"
    override val unknownError = "Unbekannter Fehler bei der Anruflisten-Wiederherstellung."

    override suspend fun restore(
        context: Context,
        config: BackupConfig,
        backupPath: String,
        replaceExisting: Boolean,
        onProgress: suspend (RestoreProgress) -> Unit
    ): RestoreOutcome {
        val result = CallLogBackupRestorer.restore(context, config, backupPath) { p ->
            onProgress(RestoreProgress(p.stage, "${p.completedRecords} von ${p.totalRecords} Einträge", p.fraction))
        }
        return RestoreOutcome(
            "${result.recordsInserted} fehlende Anruflisteneinträge ergänzt. ${result.recordsUnchanged} bereits vorhandene Einträge blieben unverändert."
        )
    }

    override fun runningHint(replaceExisting: Boolean) =
        "Es werden ausschließlich fehlende Anruflisteneinträge ergänzt; vorhandene bleiben unverändert."

    override fun failureText(error: String, replaceExisting: Boolean) =
        "Die Anruflisteneinträge konnten nicht vollständig ergänzt werden: $error. Vorhandene Anrufe blieben unverändert; bereits ergänzte Einträge bleiben erhalten. Bitte sende die Log-Datei an den Ersteller."
}

object SignalRestoreModule : RestoreModule {
    override val id = "signal"
    override val initialStage = "NAS-Verbindung wird aufgebaut …"
    override val unknownError = "Unbekannter Fehler bei der Signal-Wiederherstellung."

    override suspend fun restore(
        context: Context,
        config: BackupConfig,
        backupPath: String,
        replaceExisting: Boolean,
        onProgress: suspend (RestoreProgress) -> Unit
    ): RestoreOutcome {
        val result = SignalBackupRestorer.restore(context, config, backupPath, replaceExisting) { p ->
            val counter = if (p.totalFiles == 0) "${p.scannedDirectories} Ordner geprüft"
            else "${p.completedFiles} von ${p.totalFiles} Dateien"
            onProgress(RestoreProgress(p.stage, counter, p.fraction))
        }
        return RestoreOutcome(
            if (replaceExisting) {
                "${result.filesAdded} Dateien wurden ergänzt und ${result.filesReplaced} vorhandene Dateien ersetzt. Zusätzliche lokale Dateien blieben erhalten. Öffne anschließend Signal und starte dort den Import."
            } else {
                "${result.filesAdded} Dateien wurden ergänzt. ${result.filesAlreadyPresent} bereits vorhandene Dateien blieben unverändert. Öffne anschließend Signal und starte dort den Import."
            }
        )
    }

    override fun runningHint(replaceExisting: Boolean) =
        if (replaceExisting) "Dateien des ausgewählten Backups werden lokal ersetzt oder ergänzt; zusätzliche lokale Dateien bleiben erhalten."
        else "Es werden ausschließlich fehlende Dateien in SignalBackups ergänzt."

    override fun failureText(error: String, replaceExisting: Boolean) =
        if (replaceExisting) "Die Signal-Dateien konnten nicht vollständig ersetzt werden: $error. Bereits erfolgreich verarbeitete Dateien bleiben erhalten; zusätzliche lokale Dateien werden nicht gelöscht. Bitte sende die Log-Datei an den Ersteller."
        else "Die Signal-Dateien konnten nicht vollständig bereitgestellt werden: $error. Bereits vorhandene Dateien wurden nicht überschrieben oder gelöscht. Bereits ergänzte Dateien bleiben erhalten; ein erneuter Lauf ergänzt nur noch fehlende Dateien. Bitte sende die Log-Datei an den Ersteller."
}

object WhatsAppRestoreModule : RestoreModule {
    override val id = "whatsapp"
    override val initialStage = "NAS-Verbindung wird aufgebaut …"
    override val unknownError = "Unbekannter Fehler bei der WhatsApp-Wiederherstellung."

    override suspend fun restore(
        context: Context,
        config: BackupConfig,
        backupPath: String,
        replaceExisting: Boolean,
        onProgress: suspend (RestoreProgress) -> Unit
    ): RestoreOutcome {
        val result = WhatsAppBackupRestorer.restore(context, config, backupPath, replaceExisting) { p ->
            val counter = if (p.totalFiles == 0) "${p.scannedDirectories} Ordner geprüft"
            else "${p.completedFiles} von ${p.totalFiles} Dateien"
            onProgress(RestoreProgress(p.stage, counter, p.fraction))
        }
        return RestoreOutcome(
            if (replaceExisting) {
                "${result.filesAdded} Dateien wurden ergänzt und ${result.filesReplaced} vorhandene Dateien ersetzt. Zusätzliche lokale Dateien blieben erhalten. Öffne anschließend WhatsApp und starte dort den Import."
            } else {
                "${result.filesAdded} Dateien wurden ergänzt. ${result.filesAlreadyPresent} bereits vorhandene Dateien blieben unverändert. Öffne anschließend WhatsApp und starte dort den Import."
            }
        )
    }

    override fun runningHint(replaceExisting: Boolean) =
        if (replaceExisting) "Dateien des ausgewählten Backups werden lokal ersetzt oder ergänzt; zusätzliche lokale Dateien bleiben erhalten."
        else "Es werden ausschließlich fehlende Dateien in WhatsAppBackups ergänzt."

    override fun failureText(error: String, replaceExisting: Boolean) =
        if (replaceExisting) "Die WhatsApp-Dateien konnten nicht vollständig ersetzt werden: $error. Bereits erfolgreich verarbeitete Dateien bleiben erhalten; zusätzliche lokale Dateien werden nicht gelöscht. Bitte sende die Log-Datei an den Ersteller."
        else "Die WhatsApp-Dateien konnten nicht vollständig bereitgestellt werden: $error. Bereits vorhandene Dateien wurden nicht überschrieben oder gelöscht. Bereits ergänzte Dateien bleiben erhalten; ein erneuter Lauf ergänzt nur noch fehlende Dateien. Bitte sende die Log-Datei an den Ersteller."
}

object RestoreModules {
    val all: List<RestoreModule> = listOf(CallsRestoreModule, SignalRestoreModule, WhatsAppRestoreModule)
    fun byId(id: String): RestoreModule? = all.firstOrNull { it.id == id }
}
