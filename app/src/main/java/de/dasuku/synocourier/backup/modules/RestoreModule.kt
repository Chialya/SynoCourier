package de.dasuku.synocourier.backup.modules

import android.content.Context
import de.dasuku.synocourier.backup.CallLogBackupRestorer
import de.dasuku.synocourier.backup.SignalBackupRestorer
import de.dasuku.synocourier.backup.SmsBackupRestorer
import de.dasuku.synocourier.backup.WhatsAppBackupRestorer
import de.dasuku.synocourier.backup.YearFileRestorer
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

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
    private val entries: () -> String,
    private val initialStageText: () -> String,
    private val unknownErrorText: () -> String
) : RestoreModule {
    override val yearBased = true
    override val initialStage get() = initialStageText()
    override val unknownError get() = unknownErrorText()

    override suspend fun restore(
        context: Context,
        config: BackupConfig,
        backupPaths: List<String>,
        replaceExisting: Boolean,
        onProgress: suspend (RestoreProgress) -> Unit
    ): RestoreOutcome {
        val result = restorer.restore(context, config, backupPaths) { p ->
            onProgress(RestoreProgress(p.stage, tr(R.string.von_eintraege, p.completedRecords, p.totalRecords), p.fraction))
        }
        return RestoreOutcome(
            tr(R.string.fehlende_ergaenzt_bereits_vorhandene, result.recordsInserted, entries(), result.recordsUnchanged)
        )
    }

    override fun runningHint(replaceExisting: Boolean) =
        tr(R.string.es_werden_ausschliesslich_fehlende_ergaenzt, entries())

    override fun failureText(error: String, replaceExisting: Boolean) =
        tr(R.string.die_konnten_nicht_vollstaendig_ergaenzt, entries(), error.trimEnd('.'))
}

val CallsRestoreModule = YearRestoreModule(
    id = "calls",
    restorer = CallLogBackupRestorer,
    entries = { tr(R.string.anruflisteneintraege) },
    initialStageText = { tr(R.string.anruflisten_backup_wird_geladen) },
    unknownErrorText = { tr(R.string.unbekannter_fehler_bei_der_anruflisten) }
)

val SmsRestoreModule = YearRestoreModule(
    id = "sms",
    restorer = SmsBackupRestorer,
    entries = { tr(R.string.sms_eintraege) },
    initialStageText = { tr(R.string.sms_backup_wird_geladen) },
    unknownErrorText = { tr(R.string.unbekannter_fehler_bei_der_sms) }
)

object SignalRestoreModule : RestoreModule {
    override val id = "signal"
    override val initialStage get() = tr(R.string.nas_verbindung_wird_aufgebaut)
    override val unknownError get() = tr(R.string.unbekannter_fehler_bei_der_wiederherstellung, "Signal")

    override suspend fun restore(
        context: Context,
        config: BackupConfig,
        backupPaths: List<String>,
        replaceExisting: Boolean,
        onProgress: suspend (RestoreProgress) -> Unit
    ): RestoreOutcome {
        val result = SignalBackupRestorer.restore(context, config, backupPaths.single(), replaceExisting) { p ->
            val counter = if (p.totalFiles == 0) tr(R.string.ordner_geprueft, p.scannedDirectories)
            else tr(R.string.von_dateien, p.completedFiles, p.totalFiles)
            onProgress(RestoreProgress(p.stage, counter, p.fraction))
        }
        return RestoreOutcome(
            if (replaceExisting) {
                tr(R.string.dateien_wurden_ergaenzt_und_vorhandene, result.filesAdded, result.filesReplaced, "Signal")
            } else {
                tr(R.string.dateien_wurden_ergaenzt_bereits_vorhandene, result.filesAdded, result.filesAlreadyPresent, "Signal")
            }
        )
    }

    override fun runningHint(replaceExisting: Boolean) =
        if (replaceExisting) tr(R.string.dateien_des_ausgewaehlten_backups_werden)
        else tr(R.string.es_werden_ausschliesslich_fehlende_dateien_in, "SignalBackups")

    override fun failureText(error: String, replaceExisting: Boolean) =
        if (replaceExisting) tr(R.string.die_dateien_konnten_nicht_vollstaendig, "Signal", error)
        else tr(R.string.die_dateien_konnten_nicht_vollstaendig_2, "Signal", error)
}

object WhatsAppRestoreModule : RestoreModule {
    override val id = "whatsapp"
    override val initialStage get() = tr(R.string.nas_verbindung_wird_aufgebaut)
    override val unknownError get() = tr(R.string.unbekannter_fehler_bei_der_wiederherstellung, "WhatsApp")

    override suspend fun restore(
        context: Context,
        config: BackupConfig,
        backupPaths: List<String>,
        replaceExisting: Boolean,
        onProgress: suspend (RestoreProgress) -> Unit
    ): RestoreOutcome {
        val result = WhatsAppBackupRestorer.restore(context, config, backupPaths.single(), replaceExisting) { p ->
            val counter = if (p.totalFiles == 0) tr(R.string.ordner_geprueft, p.scannedDirectories)
            else tr(R.string.von_dateien, p.completedFiles, p.totalFiles)
            onProgress(RestoreProgress(p.stage, counter, p.fraction))
        }
        return RestoreOutcome(
            if (replaceExisting) {
                tr(R.string.dateien_wurden_ergaenzt_und_vorhandene, result.filesAdded, result.filesReplaced, "WhatsApp")
            } else {
                tr(R.string.dateien_wurden_ergaenzt_bereits_vorhandene, result.filesAdded, result.filesAlreadyPresent, "WhatsApp")
            }
        )
    }

    override fun runningHint(replaceExisting: Boolean) =
        if (replaceExisting) tr(R.string.dateien_des_ausgewaehlten_backups_werden)
        else tr(R.string.es_werden_ausschliesslich_fehlende_dateien_in, "WhatsApp")

    override fun failureText(error: String, replaceExisting: Boolean) =
        if (replaceExisting) tr(R.string.die_dateien_konnten_nicht_vollstaendig, "WhatsApp", error)
        else tr(R.string.die_dateien_konnten_nicht_vollstaendig_2, "WhatsApp", error)
}

object RestoreModules {
    val all: List<RestoreModule> = listOf(SmsRestoreModule, CallsRestoreModule, SignalRestoreModule, WhatsAppRestoreModule)
    fun byId(id: String): RestoreModule? = all.firstOrNull { it.id == id }
}
