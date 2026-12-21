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
        val remoteRoot = "$basePath/WhatsAppBackups"
        val backupName = selectedBackupPath.substringAfterLast('/').takeIf {
            it.startsWith("whatsapp-backup-") && !it.contains('/') && !it.contains('\\')
        } ?: throw IOException("Der ausgewählte WhatsApp-Backup-Ordner ist ungültig.")
        if (selectedBackupPath.trimEnd('/') != "$remoteRoot/$backupName") {
            throw IOException("Der ausgewählte WhatsApp-Backup-Pfad passt nicht zum konfigurierten NAS-Ziel.")
        }

        val rawTreeUri = AppSettings.whatsappFolderUri(app)
            ?: throw IOException("Der lokale WhatsAppBackups-Ordner ist nicht ausgewählt.")
        val treeUri = runCatching { Uri.parse(rawTreeUri) }.getOrNull()
            ?: throw IOException("Der lokale WhatsAppBackups-Ordnerzugriff ist ungültig.")
        if (!SafTree.hasPersistedPermission(app, treeUri, write = true)) {
            throw IOException("Die Schreibfreigabe für den lokalen WhatsAppBackups-Ordner fehlt.")
        }
        val localRoot = DocumentFile.fromTreeUri(app, treeUri)
            ?: throw IOException("Der lokale WhatsAppBackups-Ordner kann nicht geöffnet werden.")
        if (!localRoot.exists() || !localRoot.isDirectory || !localRoot.canWrite() || localRoot.name != "WhatsAppBackups") {
            throw IOException("Der lokale Zielordner WhatsAppBackups ist nicht vorhanden oder nicht beschreibbar.")
        }

        val client = SynologyFileStationClient(app, config)
        try {
            onProgress(WhatsAppRestoreProgress(0, 0, 0L, 0L, "NAS-Verbindung wird aufgebaut …"))
            val loginStarted = System.nanoTime()
            client.login()
            BackupLog.step(app, "DSM-Anmeldung für Wiederherstellung", loginStarted, "erfolgreich")
            onProgress(WhatsAppRestoreProgress(0, 0, 0L, 0L, "WhatsApp-Backup wird geprüft …"))

            onProgress(WhatsAppRestoreProgress(0, 0, 0L, 0L, "WhatsApp-Backup-Ordner werden gesucht …"))
            val rootEntries = client.listDirectory(remoteRoot)
            val backupEntry = rootEntries.firstOrNull {
                it.name == backupName && it.isDirectory && it.path.trimEnd('/') == selectedBackupPath.trimEnd('/')
            } ?: throw IOException("Der ausgewählte WhatsApp-Backup-Ordner ist auf dem NAS nicht mehr vorhanden.")
            val filesEntry = rootEntries.firstOrNull { it.name == "files" && it.isDirectory }
                ?: throw IOException("Der gemeinsame WhatsApp-Ordner 'files' fehlt auf dem NAS.")

            BackupLog.event(app, "RESTORE_SCAN", "Backup-Ordner gefunden; starte vollständige Bestandsaufnahme der beiden Verzeichnisbäume.")
            val directories = linkedSetOf<String>()
            val files = linkedMapOf<String, RemoteFile>()
            directories += backupName
            directories += "files"
            val visited = hashSetOf<String>()
            var scannedDirectories = 0
            var scanBatchMillis = 0L

            suspend fun scanRemote(remoteStart: String, relativeStart: String) {
                val pending = java.util.ArrayDeque<Pair<String, String>>()
                pending.addLast(remoteStart to relativeStart)
                while (pending.isNotEmpty()) {
                    val (remoteParent, relativeParent) = pending.removeFirst()
                    if (!visited.add(remoteParent)) throw IOException("Doppelte Ordnerreferenz im NAS-Backup.")
                    val directoryStarted = System.nanoTime()
                    onProgress(WhatsAppRestoreProgress(
                        0, 0, 0L, 0L,
                        "NAS-Ordner wird geprüft: $relativeParent",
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
                        "NAS-Ordner geprüft: $relativeParent",
                        scannedDirectories
                    ))
                    for (entry in entries) {
                        val name = entry.name
                        if (name.isBlank() || name == "." || name == ".." || name.contains('/') || name.contains('\\')) {
                            throw IOException("Ungültiger Dateiname im NAS-Backup.")
                        }
                        val expectedPath = "${remoteParent.trimEnd('/')}/$name"
                        if (entry.path.trimEnd('/') != expectedPath) throw IOException("Der NAS-Pfad für '$name' ist nicht eindeutig.")
                        val relativePath = "$relativeParent/$name"
                        if (entry.isDirectory) {
                            if (!directories.add(relativePath)) throw IOException("Doppelter NAS-Ordner: $relativePath")
                            pending.addLast(entry.path to relativePath)
                        } else if (files.put(relativePath, RemoteFile(entry.path, entry.size)) != null) {
                            throw IOException("Doppelte NAS-Datei: $relativePath")
                        }
                    }
                }
            }

            scanRemote(backupEntry.path, backupName)
            scanRemote(filesEntry.path, "files")
            BackupLog.event(
                app,
                "RESTORE_SCAN",
                "NAS-Bestandsaufnahme abgeschlossen: $scannedDirectories Ordner, ${files.size} Dateien, ${directories.size} Verzeichnisse."
            )
            onProgress(WhatsAppRestoreProgress(0, files.size, 0L, files.values.sumOf { it.size }, "NAS-Bestandsaufnahme abgeschlossen; lokale Dateien werden geprüft …", scannedDirectories))
            if (files.keys.none { it.startsWith("$backupName/") }) {
                throw IOException("Der ausgewählte WhatsApp-Backup-Ordner enthält keine Sicherungsdateien.")
            }
            if (files.isEmpty()) throw IOException("Das WhatsApp-Backup enthält keine Dateien.")
            val conflicts = directories.intersect(files.keys)
            if (conflicts.isNotEmpty()) throw IOException("Widersprüchliche Datei-/Ordnerstruktur: ${conflicts.first()}")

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
                    ?: throw IOException("Der lokale Ordner '$relativeDirectory' konnte nicht aufgelöst werden.")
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
                            throw IOException("Der lokale Pfad '$parentPath/$segment' ist keine Ordnerstruktur.")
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
            onProgress(WhatsAppRestoreProgress(0, totalFiles, 0L, totalBytes, "Lokale Ordner werden geprüft …", scannedDirectories))
            val localScanStarted = System.nanoTime()
            directories.forEach { path ->
                val existing = findLocal(path)
                if (existing != null && !existing.isDirectory) {
                    throw IOException("Lokal existiert '$path' als Datei statt als Ordner. Es wurden keine Dateien übertragen.")
                }
                if (existing != null) {
                    localDirectories[path] = existing
                }
                val checked = localChildren.size
                if (checked - reportedLocalDirectories >= 10) {
                    reportedLocalDirectories = checked
                    onProgress(WhatsAppRestoreProgress(
                        0, totalFiles, 0L, totalBytes,
                        "Lokale Ordner geprüft: $checked",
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
                if (parent != null && !parent.isDirectory) throw IOException("Der lokale Elternpfad von '$path' ist keine Ordnerstruktur.")
                val existing = if (parent == null) null else childrenOf(parentPath)[path.substringAfterLast('/')]
                if (existing != null && !existing.isFile) throw IOException("Lokal existiert '$path' als Ordner statt als Datei.")
                if ((index + 1) % 50 == 0 || index == files.size - 1) {
                    val checked = index + 1
                    onProgress(WhatsAppRestoreProgress(
                        0, totalFiles, 0L, totalBytes,
                        "Lokale Dateien geprüft: $checked von ${totalFiles}",
                        scannedDirectories
                    ))
                }
            }
            BackupLog.event(
                app,
                "RESTORE_LOCAL",
                "Lokale Dateiprüfung abgeschlossen: ${totalFiles} Dateien in ${(System.nanoTime() - localFileScanStarted) / 1_000_000L} ms; ${localChildren.size} Verzeichnisse einmalig eingelesen."
            )
            onProgress(WhatsAppRestoreProgress(0, totalFiles, 0L, totalBytes, "Backup-Struktur geprüft; lokale Ordner werden vorbereitet …", scannedDirectories))

            fun ensureDirectory(path: String): DocumentFile {
                var currentPath = ""
                var current = localRoot
                for (segment in path.split('/')) {
                    val children = childrenOf(currentPath)
                    var child = children[segment]
                    if (child == null) {
                        child = current.createDirectory(segment)
                            ?: throw IOException("Lokaler Ordner '$path' konnte nicht angelegt werden.")
                        localChildren[currentPath] = children + (segment to child)
                        val childPath = if (currentPath.isBlank()) segment else "$currentPath/$segment"
                        localDirectories[childPath] = child
                    }
                    if (!child.isDirectory) throw IOException("Der lokale Pfad '$path' ist keine Ordnerstruktur.")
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
                    ?: throw IOException("Schreibstream konnte nicht geöffnet werden.")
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

            files.toSortedMap().forEach { (relativePath, remoteFile) ->
                if (completed == 0 || completed % 25 == 0) {
                    BackupLog.event(app, "RESTORE_FILES", "Dateiabgleich: $completed von $totalFiles bearbeitet; nächster Eintrag: $relativePath")
                }
                val parentPath = relativePath.substringBeforeLast('/', "")
                val parent = if (parentPath.isBlank()) localRoot else ensureDirectory(parentPath)
                val name = relativePath.substringAfterLast('/')
                val existing = childrenOf(parentPath)[name]
                if (existing != null && !existing.isFile) {
                    throw IOException("Der lokale Eintrag '$relativePath' ist keine Datei.")
                }
                if (existing != null && !replaceExisting) {
                    skipped++
                    completed++
                    completedBytes += remoteFile.size
                    onProgress(WhatsAppRestoreProgress(completed, totalFiles, completedBytes, totalBytes, "Vorhandene Datei bleibt unverändert: $relativePath"))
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
                        if (existing != null) "Datei wird ersetzt: $relativePath" else "Datei wird geladen: $relativePath"
                    ))
                    client.downloadToFile(remoteFile.remotePath, temp, remoteFile.size)
                    if (!temp.isFile || temp.length() != remoteFile.size) throw IOException("Download von '$relativePath' ist unvollständig.")

                    if (existing != null) {
                        val backupFile = previousContent
                            ?: throw IOException("Temporäre Sicherung des bisherigen Dateiinhalts konnte nicht angelegt werden.")
                        val originalLength = existing.length()
                        val backupInput = app.contentResolver.openInputStream(existing.uri)
                            ?: throw IOException("Vorhandene lokale Datei '$relativePath' kann vor dem Ersetzen nicht gesichert werden.")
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
                            throw IOException("Sicherung der bisherigen lokalen Datei '$relativePath' ist unvollständig.")
                        }
                        try {
                            val copied = copyCacheFileToDocument(temp, existing)
                            if (copied != remoteFile.size || existing.length() != remoteFile.size) {
                                throw IOException("Größenprüfung der ersetzten Datei '$relativePath' fehlgeschlagen.")
                            }
                        } catch (writeError: Exception) {
                            try {
                                val restored = copyCacheFileToDocument(backupFile, existing)
                                if (restored != backupFile.length() || existing.length() != backupFile.length()) {
                                    throw IOException("Größenprüfung der wiederhergestellten Originaldatei fehlgeschlagen.")
                                }
                            } catch (rollbackError: Exception) {
                                preservePreviousContent = true
                                BackupLog.failure(app, "RESTORE_ROLLBACK", rollbackError)
                                throw IOException(
                                    "Datei '$relativePath' konnte nicht ersetzt werden; auch die Wiederherstellung des vorherigen Inhalts ist fehlgeschlagen. Die lokale Sicherung bleibt im App-Zwischenspeicher erhalten.",
                                    rollbackError
                                )
                            }
                            throw writeError
                        }
                        replaced++
                        replacedBytes += remoteFile.size
                        completed++
                        completedBytes += remoteFile.size
                        onProgress(WhatsAppRestoreProgress(completed, totalFiles, completedBytes, totalBytes, "Datei ersetzt: $relativePath"))
                        return@forEach
                    }

                    val created = parent.createFile("application/octet-stream", name)
                    if (created == null) {
                        localChildren.remove(parentPath)
                        if (childrenOf(parentPath)[name]?.isFile == true) {
                            skipped++
                            completed++
                            completedBytes += remoteFile.size
                            onProgress(WhatsAppRestoreProgress(completed, totalFiles, completedBytes, totalBytes, "Datei ist inzwischen vorhanden: $relativePath"))
                            return@forEach
                        }
                        throw IOException("Lokale Datei '$relativePath' konnte nicht angelegt werden.")
                    }
                    if (created.name != name) {
                        created.delete()
                        localChildren.remove(parentPath)
                        if (childrenOf(parentPath)[name]?.isFile == true) {
                            skipped++
                            completed++
                            completedBytes += remoteFile.size
                            onProgress(WhatsAppRestoreProgress(completed, totalFiles, completedBytes, totalBytes, "Datei ist inzwischen vorhanden: $relativePath"))
                            return@forEach
                        }
                        throw IOException("Der Dateisystemanbieter hat den Namen '$relativePath' unerwartet geändert.")
                    }

                    localChildren[parentPath] = childrenOf(parentPath) + (name to created)
                    var keep = false
                    try {
                        val output = app.contentResolver.openOutputStream(created.uri, "w")
                            ?: throw IOException("Schreibstream für '$relativePath' konnte nicht geöffnet werden.")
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
                            throw IOException("Größenprüfung der lokalen Datei '$relativePath' fehlgeschlagen.")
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
                    onProgress(WhatsAppRestoreProgress(completed, totalFiles, completedBytes, totalBytes, "Datei ergänzt: $relativePath"))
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
            onProgress(WhatsAppRestoreProgress(totalFiles, totalFiles, totalBytes, totalBytes, "WhatsApp-Dateien erfolgreich bereitgestellt."))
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
