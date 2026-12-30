package de.dasuku.synocourier.backup.modules

import android.Manifest
import android.content.Context
import de.dasuku.synocourier.backup.RunCoordinator
import de.dasuku.synocourier.backup.SnapshotExporter
import de.dasuku.synocourier.network.SynologyFileStationClient
import de.dasuku.synocourier.settings.AppSettings
import java.io.File
import java.time.ZoneId
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

/** Gemeinsamer Kontext eines Backup-Laufs: eine NAS-Sitzung, ein Basispfad, ein Exportordner. */
class RunContext(
    val app: Context,
    val client: SynologyFileStationClient,
    val basePath: String,
    /** Einmalig gelesene Einträge des NAS-Basisordners (spart Auflistungen je Modul). */
    val remoteBaseEntries: List<SynologyFileStationClient.RemoteEntry>,
    val exportDirectory: File,
    val zone: ZoneId,
    val continuousBackup: Boolean,
    /** Nachlauf nach 5 Minuten: Schreibt Signal/WhatsApp noch immer, gibt es keinen weiteren. */
    val isFollowUp: Boolean = false,
    private val progressSink: (BackupProgress) -> Unit = {}
) {
    @Volatile private var moduleIndex = 0
    @Volatile private var moduleCount = 1
    @Volatile private var moduleLabel = ""

    /** Vom Orchestrator vor jedem Modul gesetzt; [report] rechnet daraus den Gesamtfortschritt. */
    fun beginModule(index: Int, count: Int, label: String) {
        moduleIndex = index
        moduleCount = count.coerceAtLeast(1)
        moduleLabel = label
        report(0f, tr(R.string.start))
    }

    /** Meldet den Fortschritt innerhalb des aktuellen Moduls (0..1, null = unbestimmt). */
    fun report(moduleFraction: Float?, detail: String) {
        RunCoordinator.throwIfBackupCancelled()
        val overall = moduleFraction?.let {
            ((moduleIndex + it.coerceIn(0f, 1f)) / moduleCount).coerceIn(0f, 1f)
        }
        progressSink(BackupProgress(overall, "${moduleDisplayName(moduleLabel)} (${moduleIndex + 1}/$moduleCount)", detail))
    }
}

/** Fortschritt eines Backup-Laufs für die Anzeige (Anteil null = unbestimmt). */
data class BackupProgress(val fraction: Float?, val phase: String, val detail: String)

/** Ergebnis eines Moduls; [summary] erscheint in der Ergebniszeile. [deferred] = wird im Nachlauf gesichert. */
data class ModuleResult(val summary: String, val deferred: Boolean = false)

/**
 * Gemeinsame Schnittstelle aller Backup-Module (SMS, Anrufliste, Signal; später WhatsApp).
 * Neues Modul = neue Implementierung + Eintrag in [BackupModules.all].
 */
interface BackupModule {
    /** Fester Schlüssel für Log und Einstellungen; Anzeige über [moduleDisplayName]. */
    val label: String

    fun isEnabled(context: Context): Boolean

    /** Android-Laufzeitberechtigungen, ohne die das Modul nicht laufen darf. */
    val requiredPermissions: List<String>

    fun backup(ctx: RunContext): ModuleResult
}

/** Anzeigename eines Moduls in der eingestellten Sprache. SMS, Signal und WhatsApp heißen überall gleich. */
fun moduleDisplayName(label: String): String = if (label == BackupModules.CALLS) tr(R.string.anrufliste) else label

/** Registrierte Module in fester Reihenfolge (Ergebniszeile: SMS, Anrufe, Signal, WhatsApp). */
object BackupModules {
    const val CALLS = "Anrufliste"

    val sms = YearFileModule(
        label = "SMS",
        folder = "SMS",
        filePrefix = "sms_",
        dataset = "sms",
        unit = { "SMS" },
        requiredPermissions = listOf(Manifest.permission.READ_SMS),
        enabled = AppSettings::isSmsEnabled,
        merge = SnapshotExporter::mergeSms
    )
    val calls = YearFileModule(
        label = CALLS,
        folder = "Calls",
        filePrefix = "calls_",
        dataset = "calls",
        unit = { tr(R.string.anrufe) },
        requiredPermissions = listOf(Manifest.permission.READ_CALL_LOG),
        enabled = AppSettings::isCallLogEnabled,
        merge = SnapshotExporter::mergeCalls
    )
    val signal: BackupModule = SignalModule
    val whatsapp: BackupModule = WhatsAppModule

    val all: List<BackupModule> = listOf(sms, calls, signal, whatsapp)
}
