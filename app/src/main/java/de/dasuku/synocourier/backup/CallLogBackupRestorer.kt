package de.dasuku.synocourier.backup

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.network.SynologyFileStationClient
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.ArrayDeque
import java.util.UUID

data class CallLogRestoreProgress(
    val completedRecords: Int,
    val totalRecords: Int,
    val stage: String
) {
    val fraction: Float
        get() = if (totalRecords == 0) {
            if (stage.contains("abgeschlossen", ignoreCase = true)) 1f else 0f
        } else (completedRecords.toFloat() / totalRecords).coerceIn(0f, 1f)
}

object CallLogBackupRestorer {
    data class Result(
        val recordsInserted: Int,
        val recordsUpdated: Int,
        val recordsUnchanged: Int,
        val totalRecords: Int
    )

    private data class CallIdentity(
        val date: Long,
        val number: String?,
        val type: Int,
        val presentation: Int,
        val accountComponent: String?,
        val accountId: String?
    )

    private val writableColumns = setOf(
        "number", "presentation", "date", "duration", "type", "new",
        "name", "numbertype", "numberlabel", "countryiso", "is_read",
        "geocoded_location", "features", "phone_account_component_name",
        "phone_account_id", "via_number"
    )

    suspend fun restore(
        context: Context,
        config: BackupConfig,
        selectedBackupPath: String,
        replaceExisting: Boolean = false,
        onProgress: suspend (CallLogRestoreProgress) -> Unit
    ): Result {
        val app = context.applicationContext
        BackupLog.begin(app, "Anruflisten-Wiederherstellung gestartet")
        BackupLog.event(app, "RESTORE_CALLS", "Ausgewählter NAS-Pfad: $selectedBackupPath")
        config.validate()

        if (ContextCompat.checkSelfPermission(app, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            throw SecurityException("Die Berechtigung READ_CALL_LOG fehlt.")
        }
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.WRITE_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            throw SecurityException("Die Berechtigung WRITE_CALL_LOG fehlt.")
        }

        val basePath = BackupManager.normalizeBasePath(config.targetPath)
        val remoteDirectory = "$basePath/Calls"
        val backupName = selectedBackupPath.substringAfterLast('/').takeIf {
            Regex("""^calls_(\d{4})_(\d{8})(?:_(\d{6}))?\.json$""", RegexOption.IGNORE_CASE)
                .matches(it) && !it.contains('\\')
        } ?: throw IOException("Der ausgewählte Anruflisten-Backup-Dateiname ist ungültig.")
        if (selectedBackupPath.trimEnd('/') != "$remoteDirectory/$backupName") {
            throw IOException("Der ausgewählte Anruflisten-Backup-Pfad passt nicht zum konfigurierten NAS-Ziel.")
        }

        val nameMatch = Regex("""^calls_(\d{4})_(\d{8})(?:_(\d{6}))?\.json$""", RegexOption.IGNORE_CASE)
            .matchEntire(backupName) ?: throw IOException("Das Datum im Anruflisten-Backup ist ungültig.")
        val backupYear = nameMatch.groupValues[1].toIntOrNull()
            ?: throw IOException("Das Jahr im Anruflisten-Backup ist ungültig.")
        if (!nameMatch.groupValues[2].startsWith(nameMatch.groupValues[1])) {
            throw IOException("Jahr und Datum des Anruflisten-Backups stimmen nicht überein.")
        }

        val temporaryFile = File(app.cacheDir, "call-restore-" + UUID.randomUUID() + ".json")
        val client = SynologyFileStationClient(app, config)
        try {
            onProgress(CallLogRestoreProgress(0, 0, "NAS-Verbindung wird aufgebaut …"))
            val loginStarted = System.nanoTime()
            client.login()
            BackupLog.step(app, "DSM-Anmeldung für Anruflisten-Wiederherstellung", loginStarted, "erfolgreich")

            val remoteEntry = client.listDirectory(remoteDirectory).firstOrNull {
                it.name == backupName && !it.isDirectory && it.path.trimEnd('/') == selectedBackupPath.trimEnd('/')
            } ?: throw IOException("Das ausgewählte Anruflisten-Backup ist auf dem NAS nicht mehr vorhanden.")
            onProgress(CallLogRestoreProgress(0, 0, "Anruflisten-Backup wird heruntergeladen …"))
            client.downloadToFile(remoteEntry.path, temporaryFile, remoteEntry.size)

            val backup = runCatching { JSONObject(temporaryFile.readText(Charsets.UTF_8)) }
                .getOrElse { throw IOException("Die JSON-Datei des Anruflisten-Backups ist beschädigt.", it) }
            if (backup.optInt("formatVersion", -1) != 1 || backup.optString("dataset") != "calls") {
                throw IOException("Die ausgewählte Datei ist kein unterstütztes Anruflisten-Backup.")
            }
            if (backup.optInt("year", -1) != backupYear) {
                throw IOException("Das Jahr im Dateinamen und im Anruflisten-Backup stimmt nicht überein.")
            }
            val records = backup.optJSONArray("records")
                ?: throw IOException("Das Anruflisten-Backup enthält keine Datensatzliste.")
            if (backup.has("recordCount") && backup.optInt("recordCount", -1) != records.length()) {
                throw IOException("Die Datensatzanzahl im Anruflisten-Backup ist unvollständig.")
            }
            val total = records.length()
            BackupLog.event(app, "RESTORE_CALLS", "Backup geladen: $total Anruflisteneinträge, $backupYear.")
            onProgress(CallLogRestoreProgress(0, total, "Lokale Anrufliste wird eingelesen …"))

            val resolver = app.contentResolver
            val localRows = HashMap<CallIdentity, ArrayDeque<Long>>()
            var availableColumns: Set<String> = emptySet()
            val localScanStarted = System.nanoTime()
            val cursor = resolver.query(CallLog.Calls.CONTENT_URI, null, null, null, null)
                ?: throw IOException("Die lokale Android-Anrufliste konnte nicht gelesen werden.")
            cursor.use { c ->
                availableColumns = c.columnNames.toSet()
                val idIndex = c.getColumnIndexOrThrow("_id")
                val dateIndex = c.getColumnIndexOrThrow("date")
                val typeIndex = c.getColumnIndexOrThrow("type")
                val numberIndex = c.getColumnIndex("number")
                val presentationIndex = c.getColumnIndex("presentation")
                val accountComponentIndex = c.getColumnIndex("phone_account_component_name")
                val accountIdIndex = c.getColumnIndex("phone_account_id")
                while (c.moveToNext()) {
                    val identity = CallIdentity(
                        date = c.getLong(dateIndex),
                        number = numberIndex.takeIf { it >= 0 && !c.isNull(it) }?.let { c.getString(it) },
                        type = c.getInt(typeIndex),
                        presentation = presentationIndex.takeIf { it >= 0 && !c.isNull(it) }?.let { c.getInt(it) } ?: 0,
                        accountComponent = accountComponentIndex.takeIf { it >= 0 && !c.isNull(it) }?.let { c.getString(it) },
                        accountId = accountIdIndex.takeIf { it >= 0 && !c.isNull(it) }?.let { c.getString(it) }
                    )
                    localRows.getOrPut(identity) { ArrayDeque() }.addLast(c.getLong(idIndex))
                }
            }
            BackupLog.step(
                app,
                "Lokale Anrufliste einlesen",
                localScanStarted,
                localRows.values.sumOf { it.size }.toString() + " vorhandene Einträge"
            )

            var inserted = 0
            var updated = 0
            var unchanged = 0
            for (index in 0 until total) {
                if (index % 25 == 0) {
                    BackupLog.event(app, "RESTORE_CALLS", "Anruflisten-Abgleich: $index von $total Einträgen.")
                }
                val record = records.optJSONObject(index)
                    ?: throw IOException("Anruflisteneintrag " + (index + 1) + " ist beschädigt.")
                val identity = identityFromBackup(record)
                val values = contentValues(record, availableColumns)
                val matches = localRows[identity]
                val existingId = matches?.pollFirst()

                if (existingId != null && !replaceExisting) {
                    unchanged++
                } else if (existingId != null) {
                    val itemUri = ContentUris.withAppendedId(CallLog.Calls.CONTENT_URI, existingId)
                    val count = resolver.update(itemUri, values, null, null)
                    if (count != 1) {
                        throw IOException("Der vorhandene Anruflisteneintrag mit ID $existingId konnte nicht aktualisiert werden.")
                    }
                    updated++
                } else {
                    if (resolver.insert(CallLog.Calls.CONTENT_URI, values) == null) {
                        throw IOException("Ein Anruflisteneintrag aus dem Backup konnte nicht eingefügt werden.")
                    }
                    inserted++
                }

                val completed = index + 1
                if (completed % 25 == 0 || completed == total) {
                    onProgress(CallLogRestoreProgress(
                        completed,
                        total,
                        if (existingId != null && replaceExisting) "Anruflisteneintrag aktualisiert: $completed von $total"
                        else if (existingId != null) "Vorhandener Anruflisteneintrag bleibt unverändert: $completed von $total"
                        else "Anruflisteneintrag ergänzt: $completed von $total"
                    ))
                }
            }

            BackupLog.event(
                app,
                "RESTORE_CALLS",
                "Wiederherstellung abgeschlossen: $inserted ergänzt; $updated aktualisiert; $unchanged unverändert; $total Backup-Einträge."
            )
            onProgress(CallLogRestoreProgress(total, total, "Anruflisten-Wiederherstellung abgeschlossen."))
            return Result(inserted, updated, unchanged, total)
        } catch (e: SecurityException) {
            BackupLog.failure(app, "RESTORE_CALLS_PERMISSION", e)
            throw IOException("Android verweigert den Schreibzugriff auf die Anrufliste. Prüfe READ_CALL_LOG und WRITE_CALL_LOG.", e)
        } catch (e: Exception) {
            BackupLog.failure(app, "RESTORE_CALLS", e)
            throw e
        } finally {
            client.logoutQuietly()
            temporaryFile.delete()
            BackupLog.event(app, "RESTORE_CALLS", "Vorgang beendet.")
        }
    }

    private fun identityFromBackup(record: JSONObject): CallIdentity {
        if (!record.has("date") || record.isNull("date") || !record.has("type") || record.isNull("type")) {
            throw IOException("Ein Anruflisteneintrag enthält keinen Zeitstempel oder Anruftyp.")
        }
        return CallIdentity(
            date = record.optLong("date", Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }
                ?: throw IOException("Ungültiger Zeitstempel im Anruflisten-Backup."),
            number = record.optString("number").takeUnless { !record.has("number") || record.isNull("number") },
            type = record.optInt("type", Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }
                ?: throw IOException("Ungültiger Anruftyp im Anruflisten-Backup."),
            presentation = record.optInt("presentation", 0),
            accountComponent = record.optString("phone_account_component_name").takeUnless {
                !record.has("phone_account_component_name") || record.isNull("phone_account_component_name")
            },
            accountId = record.optString("phone_account_id").takeUnless {
                !record.has("phone_account_id") || record.isNull("phone_account_id")
            }
        )
    }

    private fun contentValues(record: JSONObject, availableColumns: Set<String>): ContentValues {
        val values = ContentValues()
        val keys = record.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key !in writableColumns || key !in availableColumns) continue
            when (val value = record.opt(key)) {
                null, JSONObject.NULL -> values.putNull(key)
                is String -> values.put(key, value)
                is Int -> values.put(key, value)
                is Long -> values.put(key, value)
                is Double -> values.put(key, value)
                is Float -> values.put(key, value)
                is Boolean -> values.put(key, if (value) 1 else 0)
                is Number -> values.put(key, value.toLong())
                else -> throw IOException("Nicht unterstützter Wert '$key' im Anruflisten-Backup.")
            }
        }
        if (!values.containsKey("date") || !values.containsKey("type") || !values.containsKey("number")) {
            throw IOException("Ein Anruflisteneintrag enthält nicht alle erforderlichen Schreibfelder.")
        }
        return values
    }
}
