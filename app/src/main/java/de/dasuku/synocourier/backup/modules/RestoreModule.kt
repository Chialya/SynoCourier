package de.dasuku.synocourier.backup.modules

import android.content.Context
import de.dasuku.synocourier.backup.CallLogBackupRestorer
import de.dasuku.synocourier.backup.SignalBackupRestorer
import de.dasuku.synocourier.backup.SmsBackupRestorer
import de.dasuku.synocourier.backup.WhatsAppBackupRestorer
import de.dasuku.synocourier.backup.YearFileRestorer
import de.dasuku.synocourier.model.BackupConfig

/** Einheitlicher Fortschritt für den Wizard: Stufe, Zähler-Text und Anteil (0..1). */
data class RestoreProgress(val stage: String, val counter: String, val fraction: Float)

/** Ergebnis einer Wiederherstellung als fertiger Anzeigetext. */
data class RestoreOutcome(val summary: String)

/**
 * Gemeinsame Schnittstelle für echte Wiederherstellungen.
 * Modul-IDs entsprechen dem Wizard (sms, calls, signal, whatsapp).
 */
interface RestoreModule {
    val id: String
    val initialStage: String
    /** Jahresdateien: mehrere Jahre wählbar, nur „Nur fehlende Einträge“. */
    val yearBased: Boolean get() = false
    fun listBackups(context: Context, config: BackupConfig): List<RestoreItem> =
        RestoreCatalog.list(context, config, id)
    suspend fun restore(
        context: Context,
        config: BackupConfig,
        backupPaths: List<String>,
        replaceExisting: Boolean,
        onProgress: suspend (RestoreProgress) -> Unit
    ): RestoreOutcome
    fun runningHint(replaceExisting: Boolean): String
    fun failureText(error: String, replaceExisting: Boolean): String
    val unknownError: String
}

/** Anrufliste und SMS: gleicher Ablauf über [YearFileRestorer], unterschiedlich sind nur Quelle und Texte. */
class YearRestoreModule(
    override val id: String,
    private val restorer: YearFileRestorer,
    /** Mehrzahl für Texte, z. B. „Anruflisteneinträge“. */
    private val entries: String,
    override val initialStage: String,
    override val unknownError: String
) : RestoreModule {
    override val yearBased = true

    override suspend fun restore(
        context: Context,
        config: BackupConfig,
        backupPaths: List<String>,
        replaceExisting: Boolean,
        onProgress: suspend (RestoreProgress) -> Unit
    ): RestoreOutcome {
        val result = restorer.restore(context, config, backupPaths) { p ->
            onProgress(RestoreProgress(p.stage, "${p.completedRecords} von ${p.totalRecords} Einträge", p.fraction))
        }
        return RestoreOutcome(
            "${result.recordsInserted} fehlende $entries ergänzt. ${result.recordsUnchanged} bereits vorhandene Einträge blieben unverändert."
        )
    }

    override fun runningHint(replaceExisting: Boolean) =
        "Es werden ausschließlich fehlende $entries ergänzt; vorhandene bleiben unverändert."

    override fun failureText(error: String, replaceExisting: Boolean) =
        "Die $entries konnten nicht vollständig ergänzt werden: ${error.trimEnd('.')}. Vorhandene Einträge blieben unverändert; bereits ergänzte Einträge bleiben erhalten. Bitte sende die Log-Datei an den Ersteller."
}

val CallsRestoreModule = YearRestoreModule(
    id = "calls",
    restorer = CallLogBackupRestorer,
    entries = "Anruflisteneinträge",
    initialStage = "Anruflisten-Backup wird geladen …",
    unknownError = "Unbekannter Fehler bei der Anruflisten-Wiederherstellung."
)

val SmsRestoreModule = YearRestoreModule(
    id = "sms",
    restorer = SmsBackupRestorer,
    entries = "SMS-Einträge",
    initialStage = "SMS-Backup wird geladen …",
    unknownError = "Unbekannter Fehler bei der SMS-Wiederherstellung."
)

object SignalRestoreModule : RestoreModule {
    override val id = "signal"
    override val initialStage = "NAS-Verbindung wird aufgebaut …"
    override val unknownError = "Unbekannter Fehler bei der Signal-Wiederherstellung."

    override suspend fun restore(
        context: Context,
        config: BackupConfig,
        backupPaths: List<String>,
        replaceExisting: Boolean,
        onProgress: suspend (RestoreProgress) -> Unit
    ): RestoreOutcome {
        val result = SignalBackupRestorer.restore(context, config, backupPaths.single(), replaceExisting) { p ->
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
        backupPaths: List<String>,
        replaceExisting: Boolean,
        onProgress: suspend (RestoreProgress) -> Unit
    ): RestoreOutcome {
        val result = WhatsAppBackupRestorer.restore(context, config, backupPaths.single(), replaceExisting) { p ->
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
    val all: List<RestoreModule> = listOf(SmsRestoreModule, CallsRestoreModule, SignalRestoreModule, WhatsAppRestoreModule)
    fun byId(id: String): RestoreModule? = all.firstOrNull { it.id == id }
}
