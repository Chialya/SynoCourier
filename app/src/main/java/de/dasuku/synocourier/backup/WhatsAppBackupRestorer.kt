package de.dasuku.synocourier.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.network.SynologyFileStationClient
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import de.dasuku.synocourier.settings.AppSettings
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

data class WhatsAppRestoreProgress(
    val completedFiles: Int,
    val totalFiles: Int,
    val completedBytes: Long,
    val totalBytes: Long,
    val stage: String,
    val scannedDirectories: Int = 0
) {
    val fraction: Float
        get() = if (totalFiles <= 0) 0f else (completedFiles.toFloat() / totalFiles).coerceIn(0f, 1f)
}

data class WhatsAppRestoreResult(
    val filesAdded: Int,
    val filesAlreadyPresent: Int,
    val bytesAdded: Long,
    val totalFiles: Int,
    val filesReplaced: Int = 0,
    val bytesReplaced: Long = 0L
)

object WhatsAppBackupRestorer {
    private data class RemoteFile(val remotePath: String, val size: Long)

    suspend fun restore(
        context: Context,
        config: BackupConfig,
        selectedBackupPath: String,
        replaceExisting: Boolean = false,
        onProgress: suspend (WhatsAppRestoreProgress) -> Unit
    ): WhatsAppRestoreResult = RunCoordinator.exclusive(RunCoordinator.RESTORE_WHATSAPP) {
        restoreExclusive(context, config, selectedBackupPath, replaceExisting, onProgress)
    }

    private suspend fun restoreExclusive(
        context: Context,
        config: BackupConfig,
        selectedBackupPath: String,
        replaceExisting: Boolean,
        onProgress: suspend (WhatsAppRestoreProgress) -> Unit
    ): WhatsAppRestoreResult {
        val app = context.applicationContext
        BackupLog.begin(app, "WhatsApp-Wiederherstellung gestartet")
        BackupLog.event(app, "RESTORE_WHATSAPP", "Ausgewählter NAS-Pfad: $selectedBackupPath")
        config.validate()
        val basePath = BackupManager.normalizeBasePath(config.targetPath)
        val remoteRoot = "$basePath/${WhatsAppSyncPlan.REMOTE_ROOT}"
        val backupName = selectedBackupPath.substringAfterLast('/').takeIf {
            it == WhatsAppSyncPlan.FOLDER || it.startsWith(WhatsAppSyncPlan.PREVIOUS_PREFIX)
        } ?: throw IOException(tr(R.string.der_ausgewaehlte_backup_ordner_ist_ungueltig, "WhatsApp"))
        if (selectedBackupPath.trimEnd('/') != "$remoteRoot/$backupName") {
            throw IOException(tr(R.string.der_ausgewaehlte_backup_pfad_passt_nicht_zum, "WhatsApp"))
        }

        val rawTreeUri = AppSettings.whatsappFolderUri(app)
            ?: throw IOException(tr(R.string.der_lokale_backups_ordner_ist_nicht, "WhatsApp"))
        val treeUri = runCatching { Uri.parse(rawTreeUri) }.getOrNull()
            ?: throw IOException(tr(R.string.der_lokale_backups_ordnerzugriff_ist, "WhatsApp"))
        if (!SafTree.hasPersistedPermission(app, treeUri, write = true)) {
            throw IOException(tr(R.string.die_schreibfreigabe_fuer_den_lokalen_backups, "WhatsApp"))
        }
        val localRoot = DocumentFile.fromTreeUri(app, treeUri)
            ?: throw IOException(tr(R.string.der_lokale_backups_ordner_kann_nicht, "WhatsApp"))
        if (!localRoot.exists() || !localRoot.isDirectory || !localRoot.canWrite() || !WhatsAppSyncPlan.isValidSource(AppSettings.whatsappFolderDisplay(app).orEmpty())) {
            throw IOException(tr(R.string.der_lokale_zielordner_backups_ist_nicht, "WhatsApp"))
        }

        val client = SynologyFileStationClient(app, config)
        try {
            onProgress(WhatsAppRestoreProgress(0, 0, 0L, 0L, tr(R.string.nas_verbindung_wird_aufgebaut)))
            val loginStarted = System.nanoTime()
            client.login()
            BackupLog.step(app, "DSM-Anmeldung für Wiederherstellung", loginStarted, "erfolgreich")
            onProgress(WhatsAppRestoreProgress(0, 0, 0L, 0L, tr(R.string.backup_wird_geprueft, "WhatsApp")))

            onProgress(WhatsAppRestoreProgress(0, 0, 0L, 0L, tr(R.string.backup_ordner_werden_gesucht, "WhatsApp")))
            val rootEntries = client.listDirectory(remoteRoot)
            val backupEntry = rootEntries.firstOrNull {
                it.name == backupName && it.isDirectory && it.path.trimEnd('/') == selectedBackupPath.trimEnd('/')
            } ?: throw IOException(tr(R.string.der_ausgewaehlte_backup_ordner_ist_auf_dem, "WhatsApp"))

            BackupLog.event(app, "RESTORE_SCAN", "Backup-Ordner gefunden; starte vollständige Bestandsaufnahme des Verzeichnisbaums.")
            val directories = linkedSetOf<String>()
            val files = linkedMapOf<String, RemoteFile>()
            val visited = hashSetOf<String>()
            var scannedDirectories = 0
            var scanBatchMillis = 0L

            suspend fun scanRemote(remoteStart: String, relativeStart: String) {
                val pending = java.util.ArrayDeque<Pair<String, String>>()
                pending.addLast(remoteStart to relativeStart)
                while (pending.isNotEmpty()) {
                    val (remoteParent, relativeParent) = pending.removeFirst()
                    if (!visited.add(remoteParent)) throw IOException(tr(R.string.doppelte_ordnerreferenz_im_nas_backup))
                    val directoryStarted = System.nanoTime()
                    onProgress(WhatsAppRestoreProgress(
                        0, 0, 0L, 0L,
                        tr(R.string.nas_ordner_wird_geprueft, relativeParent),
                        scannedDirectories
                    ))
                    val entries = client.listDirectory(remoteParent)
                    scannedDirectories++
                    val directoryFiles = entries.count { !it.isDirectory }
                    val directoryFolders = entries.size - directoryFiles
                    scanBatchMillis += (System.nanoTime() - directoryStarted) / 1_000_000L
                    if (scannedDirectories % 25 == 0) {
                        BackupLog.event(
                            app,
                            "RESTORE_SCAN",
                            "$scannedDirectories NAS-Ordner geprüft; letzter Bereich: $relativeParent; letzter Ordner: $directoryFiles Dateien, $directoryFolders Unterordner; letzte 25 Ordner: $scanBatchMillis ms."
                        )
                        scanBatchMillis = 0L
                    }
                    onProgress(WhatsAppRestoreProgress(
                        0, 0, 0L, 0L,
                        tr(R.string.nas_ordner_geprueft, relativeParent),
                        scannedDirectories
                    ))
                    for (entry in entries) {
                        val name = entry.name
                        if (name.isBlank() || name == "." || name == ".." || name.contains('/') || name.contains('\\')) {
                            throw IOException(tr(R.string.ungueltiger_dateiname_im_nas_backup))
                        }
                        val expectedPath = "${remoteParent.trimEnd('/')}/$name"
                        if (entry.path.trimEnd('/') != expectedPath) throw IOException(tr(R.string.der_nas_pfad_fuer_ist_nicht_eindeutig, name))
                        val relativePath = if (relativeParent.isEmpty()) name else "$relativeParent/$name"
                        // Zwischenstände einer unterbrochenen Sicherung gehören nicht zum Backup.
                        if (!entry.isDirectory && WhatsAppSyncPlan.isTemporary(name)) continue
                        if (entry.isDirectory) {
                            if (!directories.add(relativePath)) throw IOException(tr(R.string.doppelter_nas_ordner, relativePath))
                            pending.addLast(entry.path to relativePath)
                        } else if (files.put(relativePath, RemoteFile(entry.path, entry.size)) != null) {
                            throw IOException(tr(R.string.doppelte_nas_datei, relativePath))
                        }
                    }
                }
            }

            scanRemote(backupEntry.path, "")
            BackupLog.event(
                app,
                "RESTORE_SCAN",
                "NAS-Bestandsaufnahme abgeschlossen: $scannedDirectories Ordner, ${files.size} Dateien, ${directories.size} Verzeichnisse."
            )
            onProgress(WhatsAppRestoreProgress(0, files.size, 0L, files.values.sumOf { it.size }, tr(R.string.nas_bestandsaufnahme_abgeschlossen_lokale), scannedDirectories))
            if (files.keys.none(WhatsAppSyncPlan::isMainDatabase)) {
                throw IOException(tr(R.string.der_ausgewaehlte_backup_ordner_enthaelt_keine, "WhatsApp"))
            }
            val conflicts = directories.intersect(files.keys)
            if (conflicts.isNotEmpty()) throw IOException(tr(R.string.widerspruechliche_datei_ordnerstruktur, conflicts.first()))

            val totalFiles = files.size
            val totalBytes = files.values.sumOf { it.size }

            // SAF-Verzeichnisinhalte einmalig einlesen und während der Wiederherstellung
            // wiederverwenden. DocumentFile.findFile() listet intern bei jedem Aufruf
            // den gesamten Elternordner erneut auf.
            val localDirectories = linkedMapOf("" to localRoot)
            val localChildren = linkedMapOf<String, Map<String, DocumentFile>>()
            var reportedLocalDirectories = 0
            var loggedLocalDirectories = 0

            fun childrenOf(relativeDirectory: String): Map<String, DocumentFile> {
                localChildren[relativeDirectory]?.let { return it }
                val directory = localDirectories[relativeDirectory]
                    ?: throw IOException(tr(R.string.der_lokale_ordner_konnte_nicht_aufgeloest, relativeDirectory))
                val children = directory.listFiles().mapNotNull { child ->
                    child.name?.let { name -> name to child }
                }.toMap()
                localChildren[relativeDirectory] = children
                val checked = localChildren.size
                if (checked - loggedLocalDirectories >= 10) {
                    loggedLocalDirectories = checked
                    BackupLog.event(app, "RESTORE_LOCAL", "Lokale Ordner geprüft: $checked")
                }
                return children
            }

            fun findLocal(relativePath: String): DocumentFile? {
                var parentPath = ""
                var found: DocumentFile? = null
                val segments = relativePath.split('/')
                segments.forEachIndexed { index, segment ->
                    found = childrenOf(parentPath)[segment] ?: return null
                    if (index < segments.lastIndex) {
                        if (found?.isDirectory != true) {
                            throw IOException(tr(R.string.der_lokale_pfad_ist_keine_ordnerstruktur, parentPath, segment))
                        }
                        parentPath = if (parentPath.isBlank()) segment else "$parentPath/$segment"
                        localDirectories[parentPath] = found!!
                    }
                }
                return found
            }

            BackupLog.event(
                app,
                "RESTORE_LOCAL",
                "Starte lokale Bestandsaufnahme: ${directories.size} NAS-Ordner und ${totalFiles} Dateien."
            )
            onProgress(WhatsAppRestoreProgress(0, totalFiles, 0L, totalBytes, tr(R.string.lokale_ordner_werden_geprueft), scannedDirectories))
            val localScanStarted = System.nanoTime()
            directories.forEach { path ->
                val existing = findLocal(path)
                if (existing != null && !existing.isDirectory) {
                    throw IOException(tr(R.string.lokal_existiert_als_datei_statt_als_ordner_es, path))
                }
                if (existing != null) {
                    localDirectories[path] = existing
                }
                val checked = localChildren.size
                if (checked - reportedLocalDirectories >= 10) {
                    reportedLocalDirectories = checked
                    onProgress(WhatsAppRestoreProgress(
                        0, totalFiles, 0L, totalBytes,
                        tr(R.string.lokale_ordner_geprueft, checked),
                        scannedDirectories
                    ))
                }
            }
            BackupLog.event(
                app,
                "RESTORE_LOCAL",
                "Lokale Ordnerprüfung abgeschlossen: ${localChildren.size} Verzeichnisse in ${(System.nanoTime() - localScanStarted) / 1_000_000L} ms."
            )

            val localFileScanStarted = System.nanoTime()
            BackupLog.event(app, "RESTORE_LOCAL", "Prüfe lokale Dateikonflikte für ${totalFiles} Dateien.")
            files.keys.forEachIndexed { index, path ->
                val parentPath = path.substringBeforeLast('/', "")
                val parent = if (parentPath.isBlank()) localRoot else findLocal(parentPath)
                if (parent != null && !parent.isDirectory) throw IOException(tr(R.string.der_lokale_elternpfad_von_ist_keine, path))
                val existing = if (parent == null) null else childrenOf(parentPath)[path.substringAfterLast('/')]
                if (existing != null && !existing.isFile) throw IOException(tr(R.string.lokal_existiert_als_ordner_statt_als_datei, path))
                if ((index + 1) % 50 == 0 || index == files.size - 1) {
                    val checked = index + 1
                    onProgress(WhatsAppRestoreProgress(
                        0, totalFiles, 0L, totalBytes,
                        tr(R.string.lokale_dateien_geprueft_von, checked, totalFiles),
                        scannedDirectories
                    ))
                }
            }
            BackupLog.event(
                app,
                "RESTORE_LOCAL",
                "Lokale Dateiprüfung abgeschlossen: ${totalFiles} Dateien in ${(System.nanoTime() - localFileScanStarted) / 1_000_000L} ms; ${localChildren.size} Verzeichnisse einmalig eingelesen."
            )
            onProgress(WhatsAppRestoreProgress(0, totalFiles, 0L, totalBytes, tr(R.string.backup_struktur_geprueft_lokale_ordner_werden), scannedDirectories))

            fun ensureDirectory(path: String): DocumentFile {
                var currentPath = ""
                var current = localRoot
                for (segment in path.split('/')) {
                    val children = childrenOf(currentPath)
                    var child = children[segment]
                    if (child == null) {
                        child = current.createDirectory(segment)
                            ?: throw IOException(tr(R.string.lokaler_ordner_konnte_nicht_angelegt_werden, path))
                        localChildren[currentPath] = children + (segment to child)
                        val childPath = if (currentPath.isBlank()) segment else "$currentPath/$segment"
                        localDirectories[childPath] = child
                    }
                    if (!child.isDirectory) throw IOException(tr(R.string.der_lokale_pfad_ist_keine_ordnerstruktur_2, path))
                    currentPath = if (currentPath.isBlank()) segment else "$currentPath/$segment"
                    localDirectories[currentPath] = child
                    current = child
                }
                return current
            }

            BackupLog.event(app, "RESTORE_LOCAL", "Fehlende lokale Verzeichnisse werden vorbereitet.")
            directories.sortedWith(compareBy<String> { it.count { c -> c == '/' } }.thenBy { it })
                .forEach { ensureDirectory(it) }
            BackupLog.event(app, "RESTORE_LOCAL", "Lokale Verzeichnisstruktur ist vorbereitet; Datei-Abgleich beginnt.")

            var completed = 0
            var completedBytes = 0L
            var added = 0
            var skipped = 0
            var addedBytes = 0L
            var replaced = 0
            var replacedBytes = 0L

            fun copyCacheFileToDocument(source: File, target: DocumentFile): Long {
                val output = app.contentResolver.openOutputStream(target.uri, "wt")
                    ?: throw IOException(tr(R.string.schreibstream_konnte_nicht_geoeffnet_werden))
                var copied = 0L
                FileInputStream(source).use { input ->
                    output.use { destination ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            destination.write(buffer, 0, count)
                            copied += count
                        }
                        destination.flush()
                    }
                }
                return copied
            }

            // Chat-Dateien bauen aufeinander auf: Hat das Handy schon eine Chat-Sicherung, nicht mit der vom NAS mischen.
            // Innerhalb von Databases kommt die Hauptdatei zuletzt, ein unterbrochener Lauf lässt sich also fortsetzen.
            val keepLocalChats = !replaceExisting && files.keys.any { WhatsAppSyncPlan.isMainDatabase(it) } &&
                localDirectories.containsKey("Databases") && childrenOf("Databases").keys.any { WhatsAppSyncPlan.isMainDatabase("Databases/$it") }
            if (keepLocalChats) BackupLog.event(app, "RESTORE_FILES", "Chat-Sicherung auf dem Handy vorhanden; Databases bleibt unverändert.")

            files.toSortedMap().forEach { (relativePath, remoteFile) ->
                if (completed == 0 || completed % 25 == 0) {
                    BackupLog.event(app, "RESTORE_FILES", "Dateiabgleich: $completed von $totalFiles bearbeitet; nächster Eintrag: $relativePath")
                }
                val parentPath = relativePath.substringBeforeLast('/', "")
                val parent = if (parentPath.isBlank()) localRoot else ensureDirectory(parentPath)
                val name = relativePath.substringAfterLast('/')
                val existing = childrenOf(parentPath)[name]
                if (existing != null && !existing.isFile) {
                    throw IOException(tr(R.string.der_lokale_eintrag_ist_keine_datei, relativePath))
                }
                if ((existing != null && !replaceExisting) || (keepLocalChats && WhatsAppSyncPlan.isDatabase(relativePath))) {
                    skipped++
                    completed++
                    completedBytes += remoteFile.size
                    onProgress(WhatsAppRestoreProgress(completed, totalFiles, completedBytes, totalBytes, tr(R.string.vorhandene_datei_bleibt_unveraendert, relativePath)))
                    return@forEach
                }

                val temp = File(app.cacheDir, "whatsapp-restore-${UUID.randomUUID()}.tmp")
                val previousContent = if (existing != null) {
                    File(app.cacheDir, "whatsapp-restore-previous-${UUID.randomUUID()}.tmp")
                } else null
                var preservePreviousContent = false
                try {
                    onProgress(WhatsAppRestoreProgress(
                        completed, totalFiles, completedBytes, totalBytes,
                        if (existing != null) tr(R.string.datei_wird_ersetzt, relativePath) else tr(R.string.datei_wird_geladen, relativePath)
                    ))
                    client.downloadToFile(remoteFile.remotePath, temp, remoteFile.size)
                    if (!temp.isFile || temp.length() != remoteFile.size) throw IOException(tr(R.string.download_von_ist_unvollstaendig, relativePath))

                    if (existing != null) {
                        val backupFile = previousContent
                            ?: throw IOException(tr(R.string.temporaere_sicherung_des_bisherigen))
                        val originalLength = existing.length()
                        val backupInput = app.contentResolver.openInputStream(existing.uri)
                            ?: throw IOException(tr(R.string.vorhandene_lokale_datei_kann_vor_dem_ersetzen, relativePath))
                        backupInput.use { input ->
                            FileOutputStream(backupFile).use { output ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    output.write(buffer, 0, count)
                                }
                                output.flush()
                            }
                        }
                        if (originalLength >= 0L && backupFile.length() != originalLength) {
                            throw IOException(tr(R.string.sicherung_der_bisherigen_lokalen_datei_ist, relativePath))
                        }
                        try {
                            val copied = copyCacheFileToDocument(temp, existing)
                            if (copied != remoteFile.size || existing.length() != remoteFile.size) {
                                throw IOException(tr(R.string.groessenpruefung_der_ersetzten_datei, relativePath))
                            }
                        } catch (writeError: Exception) {
                            try {
                                val restored = copyCacheFileToDocument(backupFile, existing)
                                if (restored != backupFile.length() || existing.length() != backupFile.length()) {
                                    throw IOException(tr(R.string.groessenpruefung_der_wiederhergestellten))
                                }
                            } catch (rollbackError: Exception) {
                                preservePreviousContent = true
                                BackupLog.failure(app, "RESTORE_ROLLBACK", rollbackError)
                                throw IOException(
                                    tr(R.string.datei_konnte_nicht_ersetzt_werden_auch_die, relativePath),
                                    rollbackError
                                )
                            }
                            throw writeError
                        }
                        replaced++
                        replacedBytes += remoteFile.size
                        completed++
                        completedBytes += remoteFile.size
                        onProgress(WhatsAppRestoreProgress(completed, totalFiles, completedBytes, totalBytes, tr(R.string.datei_ersetzt, relativePath)))
                        return@forEach
                    }

                    val created = parent.createFile("application/octet-stream", name)
                    if (created == null) {
                        localChildren.remove(parentPath)
                        if (childrenOf(parentPath)[name]?.isFile == true) {
                            skipped++
                            completed++
                            completedBytes += remoteFile.size
                            onProgress(WhatsAppRestoreProgress(completed, totalFiles, completedBytes, totalBytes, tr(R.string.datei_ist_inzwischen_vorhanden, relativePath)))
                            return@forEach
                        }
                        throw IOException(tr(R.string.lokale_datei_konnte_nicht_angelegt_werden, relativePath))
                    }
                    if (created.name != name) {
                        created.delete()
                        localChildren.remove(parentPath)
                        if (childrenOf(parentPath)[name]?.isFile == true) {
                            skipped++
                            completed++
                            completedBytes += remoteFile.size
                            onProgress(WhatsAppRestoreProgress(completed, totalFiles, completedBytes, totalBytes, tr(R.string.datei_ist_inzwischen_vorhanden, relativePath)))
                            return@forEach
                        }
                        throw IOException(tr(R.string.der_dateisystemanbieter_hat_den_namen, relativePath))
                    }

                    localChildren[parentPath] = childrenOf(parentPath) + (name to created)
                    var keep = false
                    try {
                        val output = app.contentResolver.openOutputStream(created.uri, "w")
                            ?: throw IOException(tr(R.string.schreibstream_fuer_konnte_nicht_geoeffnet, relativePath))
                        var copied = 0L
                        FileInputStream(temp).use { input ->
                            output.use { target ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    target.write(buffer, 0, count)
                                    copied += count
                                }
                                target.flush()
                            }
                        }
                        if (copied != remoteFile.size || created.length() != remoteFile.size) {
                            throw IOException(tr(R.string.groessenpruefung_der_lokalen_datei, relativePath))
                        }
                        keep = true
                    } finally {
                        if (!keep) {
                            created.delete()
                            localChildren[parentPath] = localChildren[parentPath].orEmpty() - name
                        }
                    }

                    added++
                    addedBytes += remoteFile.size
                    completed++
                    completedBytes += remoteFile.size
                    onProgress(WhatsAppRestoreProgress(completed, totalFiles, completedBytes, totalBytes, tr(R.string.datei_ergaenzt, relativePath)))
                } finally {
                    temp.delete()
                    if (!preservePreviousContent) previousContent?.delete()
                }
            }

            BackupLog.event(
                app,
                "RESTORE_WHATSAPP",
                "Wiederherstellung abgeschlossen: $added Dateien ergänzt; $replaced vorhandene Dateien ersetzt; $skipped vorhandene Dateien unverändert gelassen; $addedBytes Byte ergänzt, $replacedBytes Byte ersetzt; $totalFiles Dateien insgesamt."
            )
            onProgress(WhatsAppRestoreProgress(totalFiles, totalFiles, totalBytes, totalBytes, tr(R.string.dateien_erfolgreich_bereitgestellt, "WhatsApp")))
            return WhatsAppRestoreResult(added, skipped, addedBytes, totalFiles, replaced, replacedBytes)
        } catch (e: Exception) {
            BackupLog.failure(app, "RESTORE_WHATSAPP", e)
            throw e
        } finally {
            BackupLog.event(app, "RESTORE_WHATSAPP", "Vorgang beendet.")
            client.logoutQuietly()
        }
    }
}
