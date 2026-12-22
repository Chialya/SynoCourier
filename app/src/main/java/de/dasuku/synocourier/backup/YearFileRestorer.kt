package de.dasuku.synocourier.backup

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.network.SynologyFileStationClient
import de.dasuku.synocourier.permissions.Requirements
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

data class YearRestoreProgress(
    val completedRecords: Int,
    val totalRecords: Int,
    val stage: String
) {
    val fraction: Float
        get() = if (totalRecords == 0) 0f else (completedRecords.toFloat() / totalRecords).coerceIn(0f, 1f)
}

data class YearRestoreResult(
    val recordsInserted: Int,
    val recordsUnchanged: Int
)

/**
 * Gemeinsame Wiederherstellung „Nur fehlende Einträge“ aus Jahresdateien (Anrufliste, SMS).
 * Alle gewählten Dateien werden erst geladen und geprüft; geschrieben wird nur, wenn alle gültig sind.
 * Unterklassen legen Datenquelle, Vergleichsschlüssel und Schreibwerte fest.
 */
abstract class YearFileRestorer(
    private val runLabel: String,
    protected val logTag: String,
    /** Wortteil für Meldungen: „Anruflisten“ → „Anruflisten-Backup“. */
    private val label: () -> String,
    protected val entryLabel: () -> String,
    private val folder: String,
    private val dataset: String,
    private val formatVersion: Int,
    private val fileNamePattern: Regex,
    private val requiredPermissions: List<String>,
    private val contentUri: Uri
) {
    /** Lokaler Bestand: Vorkommen je Vergleichsschlüssel und vorhandene Spalten. */
    protected class LocalEntries(val occurrences: HashMap<String, Int>, val columns: Set<String>)

    protected open fun checkAccess(context: Context) {
        requiredPermissions.forEach { permission ->
            if (!Requirements.isGranted(context, permission)) {
                throw SecurityException(tr(R.string.die_berechtigung_fehlt, permission.substringAfterLast('.')))
            }
        }
    }

    /** Prüft einen Datensatz und liefert ihn in der Form, die verglichen und geschrieben wird. */
    protected abstract fun validateRecord(input: JSONObject, position: Int): JSONObject

    /** Datensätze zusammenfassen oder aussortieren, bevor verglichen wird. */
    protected open fun consolidate(context: Context, records: List<JSONObject>): List<JSONObject> = records

    protected abstract fun keyOf(record: JSONObject): String

    /** Liest lokale Einträge mit Zeitstempel zwischen [from] und [to] (beide einschließlich). */
    protected abstract fun readLocal(context: Context, from: Long, to: Long): LocalEntries

    protected abstract fun contentValues(record: JSONObject, columns: Set<String>): ContentValues

    /** Abschlussprüfung nach dem Schreiben. */
    protected open fun verify(context: Context, records: List<JSONObject>, from: Long, to: Long) = Unit

    protected abstract val accessDeniedMessage: String

    suspend fun restore(
        context: Context,
        config: BackupConfig,
        selectedBackupPaths: List<String>,
        onProgress: suspend (YearRestoreProgress) -> Unit
    ): YearRestoreResult = RunCoordinator.exclusive(runLabel) {
        restoreExclusive(context.applicationContext, config, selectedBackupPaths, onProgress)
    }

    private suspend fun restoreExclusive(
        app: Context,
        config: BackupConfig,
        paths: List<String>,
        onProgress: suspend (YearRestoreProgress) -> Unit
    ): YearRestoreResult {
        BackupLog.begin(app, "$runLabel gestartet")
        try {
            BackupLog.event(app, logTag, "Ausgewählte NAS-Pfade: ${paths.joinToString()}")
            config.validate()
            checkAccess(app)
            if (paths.isEmpty()) throw IOException(tr(R.string.es_ist_kein_backup_ausgewaehlt, label()))

            val records = consolidate(app, loadRecords(app, config, paths, onProgress))
            val total = records.size
            BackupLog.event(app, logTag, "Backup geladen: $total Einträge aus ${paths.size} Datei(en).")
            if (records.isEmpty()) return YearRestoreResult(0, 0)

            onProgress(YearRestoreProgress(0, total, tr(R.string.lokale_eintraege_werden_eingelesen)))
            val from = records.minOf { it.getLong("date") }
            val to = records.maxOf { it.getLong("date") }
            val scanStarted = System.nanoTime()
            val local = readLocal(app, from, to)
            BackupLog.step(app, "Lokale Einträge einlesen", scanStarted, "${local.occurrences.values.sum()} vorhanden")

            val result = insertMissing(app, records, local, onProgress)
            if (result.recordsInserted > 0) {
                onProgress(YearRestoreProgress(total, total, tr(R.string.ergaenzte_eintraege_werden_geprueft)))
                verify(app, records, from, to)
            }
            BackupLog.event(
                app,
                logTag,
                "Wiederherstellung abgeschlossen: ${result.recordsInserted} ergänzt; ${result.recordsUnchanged} unverändert; $total Backup-Einträge."
            )
            onProgress(YearRestoreProgress(total, total, tr(R.string.abgeschlossen, RunCoordinator.displayName(runLabel))))
            return result
        } catch (e: SecurityException) {
            BackupLog.failure(app, "${logTag}_PERMISSION", e)
            throw IOException(accessDeniedMessage, e)
        } catch (e: Exception) {
            BackupLog.failure(app, logTag, e)
            throw e
        } finally {
            BackupLog.event(app, logTag, "Vorgang beendet.")
        }
    }

    private suspend fun loadRecords(
        app: Context,
        config: BackupConfig,
        paths: List<String>,
        onProgress: suspend (YearRestoreProgress) -> Unit
    ): List<JSONObject> {
        val remoteDirectory = "${BackupManager.normalizeBasePath(config.targetPath)}/$folder"
        val files = paths.map { path ->
            val name = path.trimEnd('/').substringAfterLast('/')
            val year = fileNamePattern.matchEntire(name)?.groupValues?.get(1)?.toIntOrNull()
                ?: throw IOException(tr(R.string.der_ausgewaehlte_backup_dateiname_ist, label()))
            if (path.trimEnd('/') != "$remoteDirectory/$name") {
                throw IOException(tr(R.string.der_ausgewaehlte_backup_pfad_passt_nicht_zum, label()))
            }
            name to year
        }

        val client = SynologyFileStationClient(app, config)
        try {
            onProgress(YearRestoreProgress(0, 0, tr(R.string.nas_verbindung_wird_aufgebaut)))
            val loginStarted = System.nanoTime()
            client.login()
            BackupLog.step(app, "DSM-Anmeldung für $runLabel", loginStarted, "erfolgreich")
            val remoteEntries = client.listDirectory(remoteDirectory)

            return files.sortedBy { it.second }.flatMap { (name, year) ->
                val entry = remoteEntries.firstOrNull { it.name == name && !it.isDirectory }
                    ?: throw IOException(tr(R.string.das_ausgewaehlte_backup_ist_auf_dem_nas_nicht, label(), name))
                onProgress(YearRestoreProgress(0, 0, tr(R.string.backup_wird_heruntergeladen, label(), year)))
                val temporaryFile = File(app.cacheDir, "$dataset-restore-${UUID.randomUUID()}.json")
                try {
                    client.downloadToFile(entry.path, temporaryFile, entry.size)
                    parseFile(temporaryFile, year)
                } finally {
                    temporaryFile.delete()
                }
            }
        } finally {
            client.logoutQuietly()
        }
    }

    private fun parseFile(file: File, year: Int): List<JSONObject> {
        val backup = runCatching { JSONObject(file.readText(Charsets.UTF_8)) }
            .getOrElse { throw IOException(tr(R.string.die_json_datei_des_backups_ist_beschaedigt, label(), year), it) }
        if (backup.optInt("formatVersion", -1) != formatVersion || backup.optString("dataset") != dataset) {
            throw IOException(tr(R.string.das_backup_verwendet_ein_unbekanntes_json, label(), year))
        }
        if (backup.optInt("year", -1) != year) {
            throw IOException(tr(R.string.das_jahr_im_dateinamen_und_im_backup_stimmen, label()))
        }
        val zone = runCatching {
            ZoneId.of(backup.optString("timeZone").ifBlank { ZoneId.systemDefault().id })
        }.getOrElse {
            throw IOException(tr(R.string.die_zeitzone_im_backup_ist_ungueltig, label()), it)
        }
        val records = backup.optJSONArray("records")
            ?: throw IOException(tr(R.string.das_backup_enthaelt_keine_datensatzliste, label(), year))
        if (backup.has("recordCount") && backup.optInt("recordCount", -1) != records.length()) {
            throw IOException(tr(R.string.die_datensatzanzahl_im_backup_ist, label(), year))
        }
        return List(records.length()) { index ->
            val position = index + 1
            val input = records.optJSONObject(index)
                ?: throw IOException(tr(R.string.ist_beschaedigt, entryLabel(), position))
            validateRecord(input, position).also { record ->
                if (Instant.ofEpochMilli(record.getLong("date")).atZone(zone).year != year) {
                    throw IOException(tr(R.string.liegt_ausserhalb_des_kalenderjahres, entryLabel(), position, year))
                }
            }
        }
    }

    private suspend fun insertMissing(
        app: Context,
        records: List<JSONObject>,
        local: LocalEntries,
        onProgress: suspend (YearRestoreProgress) -> Unit
    ): YearRestoreResult {
        val total = records.size
        val backupOccurrences = HashMap<String, Int>()
        var inserted = 0
        var unchanged = 0
        records.forEachIndexed { index, record ->
            val key = keyOf(record)
            val required = (backupOccurrences[key] ?: 0) + 1
            backupOccurrences[key] = required
            val present = required <= (local.occurrences[key] ?: 0)
            if (present) {
                unchanged++
            } else {
                val uri = app.contentResolver.insert(contentUri, contentValues(record, local.columns))
                // Ohne Schreibrecht liefert Android keinen Fehler, sondern eine Schein-Adresse mit ID 0.
                if (uri == null || uri.lastPathSegment == "0") {
                    throw IOException(tr(R.string.konnte_nicht_eingefuegt_werden_bereits, entryLabel(), inserted))
                }
                inserted++
            }

            val completed = index + 1
            if (completed % 25 == 0 || completed == total) {
                onProgress(
                    YearRestoreProgress(
                        completed,
                        total,
                        if (present) tr(R.string.vorhandene_eintraege_bleiben_unveraendert) else tr(R.string.fehlende_eintraege_werden_ergaenzt)
                    )
                )
            }
            if (completed % 500 == 0) {
                BackupLog.event(app, logTag, "Abgleich: $completed von $total Einträgen; $inserted ergänzt.")
            }
        }
        return YearRestoreResult(inserted, unchanged)
    }
}
