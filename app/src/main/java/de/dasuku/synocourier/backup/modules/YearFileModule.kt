package de.dasuku.synocourier.backup.modules

import android.content.Context
import android.util.Log
import de.dasuku.synocourier.backup.BackupLog
import de.dasuku.synocourier.backup.SnapshotExporter
import de.dasuku.synocourier.network.SynologyFileStationClient
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * Gemeinsame Logik für Jahresdateien (`sms_YYYY.json`, `calls_YYYY.json`):
 * Jahresauswahl (vollständig/fortlaufend), Abgleich mit NAS-Datei, sicheres Veröffentlichen.
 * SMS und Anrufliste unterscheiden sich nur in Ordner, Präfix, Datenquelle und Merge-Funktion.
 */
class YearFileModule(
    override val label: String,
    private val folder: String,
    private val filePrefix: String,
    private val dataset: String,
    private val unit: String,
    override val requiredPermissions: List<String>,
    private val enabled: (Context) -> Boolean,
    private val merge: (Context, File, File?, Int, ZoneId, Boolean) -> SnapshotExporter.MergeResult
) : BackupModule {

    override fun isEnabled(context: Context): Boolean = enabled(context)

    override fun backup(ctx: RunContext): ModuleResult {
        val app = ctx.app
        val client = ctx.client
        val remoteDirectory = "${ctx.basePath}/$folder"
        val started = System.nanoTime()

        val localYears = SnapshotExporter.availableYears(app, dataset, ctx.zone)
        val remoteFiles = moduleFiles(ctx)
        val currentYear = LocalDate.now(ctx.zone).year
        val years = yearsToProcess(localYears, remoteFiles, currentYear, ctx.continuousBackup)

        var total = 0
        var unchanged = 0
        val toPublish = ArrayList<Pair<File, Boolean>>()
        for ((index, year) in years.withIndex()) {
            val name = "$filePrefix$year.json"
            ctx.report(index.toFloat() / (years.size * 2).coerceAtLeast(1), "$name abgleichen")
            val matching = remoteFiles.firstOrNull { it.name == name }
            if (matching?.isDirectory == true) {
                throw IOException("NAS-Ziel '$remoteDirectory/$name' existiert als Ordner.")
            }
            val existingFile = matching?.let { remote ->
                File(ctx.exportDirectory, "nas-$name").also { local ->
                    client.downloadToFile(remote.path, local, remote.size)
                }
            }
            val target = File(ctx.exportDirectory, name)
            val result = merge(app, target, existingFile, year, ctx.zone, ctx.continuousBackup)
            total += result.totalRecords
            if (result.changedRecords > 0) toPublish += target to (matching != null) else unchanged++
        }
        BackupLog.step(app, "$label-Jahresabgleich", started, "${toPublish.size} Jahresdateien zum Upload; $unchanged unverändert")

        val transferStarted = System.nanoTime()
        toPublish.forEachIndexed { index, (file, overwrite) ->
            ctx.report(0.5f + index.toFloat() / (toPublish.size * 2), "${file.name} hochladen")
            publishYearFile(client, file, remoteDirectory, overwrite)
        }
        BackupLog.step(
            app,
            "$label-Jahresdateien übertragen und geprüft",
            transferStarted,
            "${toPublish.size} Dateien veröffentlicht; jede neue Jahresdatei wurde vor dem Austausch geprüft"
        )
        return ModuleResult("$total $unit")
    }

    private fun moduleFiles(ctx: RunContext): List<SynologyFileStationClient.RemoteEntry> {
        val entry = ctx.remoteBaseEntries.firstOrNull { it.name == folder } ?: return emptyList()
        if (!entry.isDirectory) throw IOException("NAS-Ziel '${ctx.basePath}/$folder' existiert als Datei.")
        return ctx.client.listDirectory("${ctx.basePath}/$folder")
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
        currentYear: Int,
        continuous: Boolean
    ): List<Int> = selectYears(filePrefix, localYears, remoteFiles.map { YearFileEntry(it.name, it.isDirectory) }, currentYear, continuous)

    /**
     * Veröffentlicht eine aktualisierte Jahresdatei ohne das bisherige NAS-Backup
     * vor erfolgreicher Prüfung zu entfernen. Die neue Datei wird zuerst unter
     * einem temporären Namen übertragen und geprüft. Erst danach wird die alte
     * Datei umbenannt und die geprüfte neue Datei an ihren endgültigen Namen gesetzt.
     */
    private fun publishYearFile(
        client: SynologyFileStationClient,
        file: File,
        directory: String,
        overwrite: Boolean
    ) {
        val finalName = file.name
        val finalPath = "$directory/$finalName"
        val pendingName = ".$finalName.pending-" + UUID.randomUUID().toString()
        val previousName = ".$finalName.previous-" + UUID.randomUUID().toString()
        val pendingPath = "$directory/$pendingName"
        val previousPath = "$directory/$previousName"

        client.upload(
            file,
            directory,
            overwrite = false,
            remoteFileName = pendingName
        )
        if (!client.verifySize(directory, pendingName, file.length())) {
            throw IOException("Die temporäre Jahresdatei $pendingName konnte auf der NAS nicht vollständig geprüft werden. Die bisherige Jahresdatei blieb unangetastet.")
        }

        var previousMoved = false
        try {
            if (overwrite) {
                client.renamePath(finalPath, previousName)
                previousMoved = true
            }
            client.renamePath(pendingPath, finalName)
            if (!client.verifySize(directory, finalName, file.length())) {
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
}

/** Name + Ordner-Flag einer NAS-Datei; reicht für die Jahresauswahl. */
data class YearFileEntry(val name: String, val isDirectory: Boolean)

/** Reine Jahresauswahl (unit-getestet), siehe Beschreibung an [YearFileModule]. */
fun selectYears(
    filePrefix: String,
    localYears: List<Int>,
    remoteFiles: List<YearFileEntry>,
    currentYear: Int,
    continuous: Boolean
): List<Int> {
    if (!continuous) return localYears
    val yearPattern = Regex("^" + Regex.escape(filePrefix) + "(\\d{4})\\.json$")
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
