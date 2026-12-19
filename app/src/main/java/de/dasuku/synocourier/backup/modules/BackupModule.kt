package de.dasuku.synocourier.backup.modules

import android.Manifest
import android.content.Context
import de.dasuku.synocourier.backup.SnapshotExporter
import de.dasuku.synocourier.network.SynologyFileStationClient
import de.dasuku.synocourier.settings.AppSettings
import java.io.File
import java.time.ZoneId

/** Gemeinsamer Kontext eines Backup-Laufs: eine NAS-Sitzung, ein Basispfad, ein Exportordner. */
class RunContext(
    val app: Context,
    val client: SynologyFileStationClient,
    val basePath: String,
    /** Einmalig gelesene Einträge des NAS-Basisordners (spart Auflistungen je Modul). */
    val remoteBaseEntries: List<SynologyFileStationClient.RemoteEntry>,
    val exportDirectory: File,
    val zone: ZoneId,
    val continuousBackup: Boolean
)

/** Ergebnis eines Moduls; [summary] erscheint in der Ergebniszeile. */
data class ModuleResult(val summary: String)

/**
 * Gemeinsame Schnittstelle aller Backup-Module (SMS, Anrufliste, Signal; später WhatsApp).
 * Neues Modul = neue Implementierung + Eintrag in [BackupModules.all].
 */
interface BackupModule {
    /** Kurzname für Log und Einstellungen. */
    val label: String

    fun isEnabled(context: Context): Boolean

    /** Android-Laufzeitberechtigungen, ohne die das Modul nicht laufen darf. */
    val requiredPermissions: List<String>

    fun backup(ctx: RunContext): ModuleResult
}

/** Registrierte Module in fester Reihenfolge (Ergebniszeile: SMS, Anrufe, Signal). */
object BackupModules {
    val sms = YearFileModule(
        label = "SMS",
        folder = "SMS",
        filePrefix = "sms_",
        dataset = "sms",
        unit = "SMS",
        requiredPermissions = listOf(Manifest.permission.READ_SMS),
        enabled = AppSettings::isSmsEnabled,
        merge = SnapshotExporter::mergeSms
    )
    val calls = YearFileModule(
        label = "Anrufliste",
        folder = "Calls",
        filePrefix = "calls_",
        dataset = "calls",
        unit = "Anrufe",
        requiredPermissions = listOf(Manifest.permission.READ_CALL_LOG),
        enabled = AppSettings::isCallLogEnabled,
        merge = SnapshotExporter::mergeCalls
    )
    val signal: BackupModule = SignalModule

    val all: List<BackupModule> = listOf(sms, calls, signal)
}
