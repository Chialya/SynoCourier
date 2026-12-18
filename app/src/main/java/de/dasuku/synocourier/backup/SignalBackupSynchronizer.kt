package de.dasuku.synocourier.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.documentfile.provider.DocumentFile
import android.util.Log
import de.dasuku.synocourier.network.NasException
import de.dasuku.synocourier.network.SynologyFileStationClient
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/** Sicherer Spiegelabgleich für den ausgewählten SignalBackups-Ordner. */
object SignalBackupSynchronizer {
    private const val ROOT = "SignalBackups"
    private const val TAG = "SignalBackup"
    @Volatile private var diagnosticContext: Context? = null

    private fun saveDiagnostic(line: String) {
        diagnosticContext?.let {
            BackupRuntimeSettings.appendSignalDiagnostic(it, line)
            BackupLog.event(it, "SIGNAL", line)
        }
    }

    private inline fun <T> diagnosticStep(label: String, action: () -> T): T {
        val started = System.nanoTime()
        try {
            val result = action()
            val line = "$label abgeschlossen in ${(System.nanoTime() - started) / 1_000_000L} ms"
            Log.i(TAG, line)
            saveDiagnostic(line)
            return result
        } catch (e: Exception) {
            val detail = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            val line = "$label nach ${(System.nanoTime() - started) / 1_000_000L} ms fehlgeschlagen: $detail"
            Log.e(TAG, line, e)
            saveDiagnostic(line)
            throw NasException(
                "Signal-Synchronisierung – $label fehlgeschlagen: $detail",
                (e as? NasException)?.retryable ?: false,
                e
            )
        }
    }
    private const val PREFIX = "signal-backup-"
    private val formatters = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss", Locale.ROOT),
        DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm", Locale.ROOT)
    )
    private data class LocalFile(val uri: Uri, val size: Long)
    private data class LocalBackupFolder(val name: String, val documentId: String)
    private data class LocalSummary(val count: Long, val totalSize: Long)
    private data class LocalTree(val dirs: Set<String>, val files: Map<String, LocalFile>, val backups: Set<String>)
    private data class RemoteTree(val dirs: Set<String>, val files: Map<String, Long>, val backups: Set<String>)

    fun sync(context: Context, client: SynologyFileStationClient, base: String): String {
        val syncStarted = System.nanoTime()
        val app = context.applicationContext
        diagnosticContext = app
        BackupRuntimeSettings.beginSignalDiagnostics(app)
        Log.i(TAG, "Signal-Synchronisierung gestartet")
        saveDiagnostic("Signal-Synchronisierung gestartet")
        val uri = app.getSharedPreferences("module_settings", Context.MODE_PRIVATE)
            .getString("signal_folder_uri", null)?.let(Uri::parse)
            ?: throw IOException("Signal-Ordner ist nicht ausgewählt.")
        if (app.contentResolver.persistedUriPermissions.none { it.uri == uri && it.isReadPermission }) {
            throw IOException("Zugriffsrecht auf den Signal-Ordner fehlt.")
        }
        val root = DocumentFile.fromTreeUri(app, uri) ?: throw IOException("Signal-Ordner kann nicht geöffnet werden.")
        if (root.name != ROOT) throw IOException("Der ausgewählte Ordner heißt nicht SignalBackups.")

        val remoteRoot = "$base/$ROOT"
        val baseEntries = diagnosticStep("NAS-Zielpfad '$base' auflisten") {
            client.listDirectory(base)
        }
        val rootEntry = baseEntries.firstOrNull { it.name == ROOT }
        if (rootEntry != null && !rootEntry.isDirectory) {
            throw NasException("Signal-Ziel '$remoteRoot' existiert auf dem NAS als Datei statt als Ordner.", false)
        }
        if (rootEntry == null) {
            diagnosticStep("NAS-Ordner '$remoteRoot' anlegen") {
                client.createFolder(base, ROOT)
            }
        }

        // Der gemeinsame Signal-Dateibestand muss auch bei einem neuen oder leeren
        // SignalBackups-Ziel vorhanden sein, bevor Statistik oder Scan darauf zugreifen.
        val rootEntries = diagnosticStep("NAS-Signal-Zielordner '$remoteRoot' auflisten") {
            client.listDirectory(remoteRoot)
        }
        val filesEntry = rootEntries.firstOrNull { it.name == "files" }
        if (filesEntry != null && !filesEntry.isDirectory) {
            throw NasException("Signal-Dateibestand '$remoteRoot/files' existiert auf dem NAS als Datei statt als Ordner.", false)
        }
        if (filesEntry == null) {
            diagnosticStep("NAS-Ordner '$remoteRoot/files' anlegen") {
                client.createFolder(remoteRoot, "files")
            }
            val createdFilesEntry = diagnosticStep("NAS-Ordner '$remoteRoot/files' prüfen") {
                client.listDirectory(remoteRoot).firstOrNull { it.name == "files" }
            }
            if (createdFilesEntry?.isDirectory != true) {
                throw NasException("Signal-Dateibestand '$remoteRoot/files' konnte nicht erstellt und verifiziert werden.", false)
            }
        }

        // Der Zeitstempel der neuesten lokalen Nachrichtensicherung ist der Änderungsindikator.
        // Solange diese Sicherung bereits erfolgreich synchronisiert wurde, bleibt der Inhalt von 'files'
        // unangetastet: keine Inhaltsauflistung, keine Statistik und kein Dateiscan.
        val localBackupFolders = diagnosticStep("Lokale Signal-Nachrichtenordner ermitteln") {
            listLocalBackupFolders(app, uri)
        }
        val localBackupNames = localBackupFolders.map { it.name }.toSet()
        val newestLocalBackup = newest(localBackupNames)
            ?: throw IOException("Neuester Signal-Nachrichtenordner konnte nicht bestimmt werden.")
        val lastSyncedBackup = app.getSharedPreferences("signal_sync_state", Context.MODE_PRIVATE)
            .getString("last_synced_backup:$base", null)

        if (newestLocalBackup == lastSyncedBackup) {
            val totalLine = "Keine neue Signal-Chat-Sicherung (zuletzt synchronisiert: $newestLocalBackup); " +
                "'files'-Inhalt nicht geprüft; Gesamtdauer: ${(System.nanoTime() - syncStarted) / 1_000_000L} ms"
            Log.i(TAG, totalLine)
            saveDiagnostic(totalLine)
            return "Signal: Nachrichten-Backup bereits gesichert. Files-Inhalt nicht geprüft."
        }

        // Erst bei einer neuen Nachrichtensicherung wird der NAS-Nachrichtenbestand
        // ermittelt und anschließend ausschließlich 'files' auf Änderungen geprüft.
        val remoteBackupNames = rootEntries.asSequence()
            .filter { it.isDirectory && it.name.startsWith(PREFIX) }
            .map { entry ->
                if (parse(entry.name) == null) throw IOException("Ungültiger NAS-Nachrichtenordner '${entry.name}'.")
                entry.name
            }.toSet()
        val retainedBackupNames = determineRetainedBackupNames(localBackupNames, remoteBackupNames)

        val localSummary = diagnosticStep("Lokale Statistik des Signal-Dateibestands 'files' ermitteln") {
            summarizeLocalFiles(app, uri)
        }
        val remoteSummary = diagnosticStep("NAS-Statistik des Signal-Dateibestands 'files' ermitteln") {
            client.searchSummary("$remoteRoot/files")
        }
        val countDelta = localSummary.count - remoteSummary.count.toLong()
        val sizeDelta = localSummary.totalSize - remoteSummary.totalSize
        val filesChanged = countDelta != 0L || sizeDelta != 0L
        saveDiagnostic(
            "Statistikvergleich: lokal ${localSummary.count} Dateien/${localSummary.totalSize} Byte; " +
                "NAS ${remoteSummary.count} Dateien/${remoteSummary.totalSize} Byte; " +
                "Differenz ${countDelta} Dateien/${sizeDelta} Byte; rekursiver Scan erforderlich=$filesChanged"
        )

        if (!filesChanged) {
            // Die neue datierte Nachrichtensicherung übertragen, ohne den Ordner 'files' anzufassen.
            val missingBackups = localBackupFolders.filter { it.name !in remoteBackupNames }
            missingBackups.forEach { folder ->
                diagnosticStep("Neuen Signal-Nachrichtenordner '${folder.name}' übertragen") {
                    uploadLocalFolder(app, uri, folder, remoteRoot, client)
                }
            }
            (remoteBackupNames - retainedBackupNames).forEach { stale ->
                diagnosticStep("Veralteten Signal-Nachrichtenordner '$stale' entfernen") {
                    client.deletePath("$remoteRoot/$stale", true)
                }
            }
            rememberSyncedBackup(app, base, newestLocalBackup)
            return "Signal: Nachrichten-Backup gesichert. Files unverändert."
        }

        // Erst bei abweichender Dateistatistik erfolgt der vollständige Pfadvergleich.
        saveDiagnostic("Statistik weicht ab; starte vollständigen Abgleich. Löschungen bleiben bis zur erneuten Bestandsprüfung gesperrt.")
        val filesRoot = "$remoteRoot/files"
        val local = diagnosticStep("Lokalen Signal-Dateibestand 'files' vollständig einlesen") {
            scanLocalFiles(app, uri)
        }
        saveDiagnostic("Lokaler Bestand: ${local.dirs.size} Ordner, ${local.files.size} Dateien")

        val remote = diagnosticStep("NAS-Dateibestand '$filesRoot' rekursiv einlesen") {
            scanRemote(client, filesRoot)
        }
        saveDiagnostic("NAS-Bestand: ${remote.dirs.size} Ordner, ${remote.files.size} Dateien")
        val newest = newestLocalBackup

        // Nur bereits vorhandene Dateien vergleichen; fehlende Dateien werden anschließend hochgeladen.
        local.files.forEach { (path, file) ->
            val remoteSize = remote.files[path]
            if (remoteSize != null && remoteSize != file.size) {
                throw IOException("NAS-Datei '$path' hat eine andere Größe und wird nicht überschrieben.")
            }
            if (path in remote.dirs) {
                throw NasException("Signal-Datei '$path' existiert auf dem NAS bereits als Ordner.", false)
            }
        }

        val staleFiles = if (newest == null) emptyList() else
            remote.files.keys.filter { it !in local.files }
        val staleDirs = if (newest == null) emptyList() else
            remote.dirs.filter { it !in local.dirs }

        val knownDirs = remote.dirs.toMutableSet()
        val knownFiles = remote.files.keys.toMutableSet()
        local.dirs.sortedBy { it.count { ch -> ch == '/' } }.forEach { rel ->
            if (rel in knownFiles) {
                throw NasException("Signal-Ordner '$rel' existiert auf dem NAS bereits als Datei.", false)
            }
            if (rel !in knownDirs) {
                val parentRel = rel.substringBeforeLast('/', "")
                if (parentRel.isNotBlank() && parentRel !in knownDirs) {
                    throw NasException("NAS-Elternordner für Signal-Verzeichnis '$rel' fehlt.", false)
                }
                val parent = if (parentRel.isBlank()) filesRoot else "$filesRoot/$parentRel"
                val name = rel.substringAfterLast('/')
                diagnosticStep("NAS-Ordner '$filesRoot/$rel' anlegen") {
                    client.createFolder(parent, name)
                }
                knownDirs.add(rel)
            }
        }

        var uploaded = 0
        for ((rel, item) in local.files) {
            if (rel in remote.dirs) {
                throw NasException("Signal-Datei '$rel' existiert auf dem NAS bereits als Ordner.", false)
            }
            val oldSize = remote.files[rel]
            if (oldSize != null) {
                if (oldSize != item.size) throw IOException("NAS-Datei '$rel' hat eine andere Größe und wird nicht überschrieben.")
                continue
            }
            val temp = File(app.cacheDir, "signal-" + System.nanoTime() + ".tmp")
            try {
                val copied = diagnosticStep("Lokale Signal-Datei '$rel' lesen") {
                    app.contentResolver.openInputStream(item.uri)?.use { input ->
                        FileOutputStream(temp).use { output -> input.copyTo(output) }
                    } ?: throw IOException("Datei-Stream wurde nicht geöffnet.")
                }
                if (copied != item.size || temp.length() != item.size) {
                    throw IOException("Signal-Datei '$rel' wurde unvollständig gelesen (erwartet ${item.size} Byte, gelesen $copied Byte).")
                }
                val parent = rel.substringBeforeLast('/', "")
                val remoteDir = if (parent.isBlank()) filesRoot else "$filesRoot/$parent"
                diagnosticStep("Signal-Datei '$rel' in '$remoteDir' hochladen") {
                    client.upload(temp, remoteDir, overwrite = false, remoteFileName = rel.substringAfterLast('/'))
                }
                val sizeOk = diagnosticStep("Größe der NAS-Datei '$rel' prüfen") {
                    client.verifySize(remoteDir, rel.substringAfterLast('/'), item.size)
                }
                if (!sizeOk) throw IOException("Größenprüfung für Signal-Datei '$rel' fehlgeschlagen (erwartet ${item.size} Byte).")
                uploaded++
            } finally { temp.delete() }
        }

        // Ohne Bereinigungsbedarf sind die Anfangsscans und Einzelprüfungen ausreichend.
        if (staleFiles.isEmpty() && staleDirs.isEmpty()) {
            val missingBackups = localBackupFolders.filter { it.name !in remoteBackupNames }
            missingBackups.forEach { folder ->
                diagnosticStep("Neuen Signal-Nachrichtenordner '${folder.name}' übertragen") {
                    uploadLocalFolder(app, uri, folder, remoteRoot, client)
                }
            }
            (remoteBackupNames - retainedBackupNames).forEach { stale ->
                diagnosticStep("Veralteten Signal-Nachrichtenordner '$stale' entfernen") {
                    client.deletePath("$remoteRoot/$stale", true)
                }
            }
            rememberSyncedBackup(app, base, newestLocalBackup)
            return if (newest == null) {
                "Signal: Nachrichten-Backup gesichert. Files abgeglichen."
            } else {
                "Signal: Nachrichten-Backup gesichert. Files abgeglichen."
            }
        }

        // Löschen nur nach erneut vollständig bestätigtem lokalen und entfernten Bestand.
        if (newest == null) {
            throw IOException("Geschützter Nachrichtenordner konnte nicht sicher bestimmt werden. Keine Löschungen durchgeführt.")
        }
        val localBeforeDelete = diagnosticStep("Lokalen Signal-Ordner vor dem Löschen erneut einlesen") {
            scanLocalFiles(app, uri)
        }
        if (!same(local, localBeforeDelete)) {
            throw IOException("Signal-Ordner hat sich vor dem Löschen verändert. Keine Löschungen durchgeführt.")
        }
        val remoteBeforeDelete = diagnosticStep("NAS-Bestand vor dem Löschen erneut vollständig einlesen") {
            scanRemote(client, filesRoot)
        }
        diagnosticStep("Lokale und entfernte Signal-Dateien vor dem Löschen vergleichen") {
            verifyFiles(local, remoteBeforeDelete)
        }

        remoteBeforeDelete.files.keys.filter { it !in local.files }.forEach {
            diagnosticStep("Überflüssige NAS-Datei '$it' löschen") {
                client.deletePath("$filesRoot/$it", false)
            }
        }
        remoteBeforeDelete.dirs.filter { it !in local.dirs }
            .sortedByDescending { it.count { ch -> ch == '/' } }
            .forEach {
                diagnosticStep("Überflüssigen NAS-Ordner '$it' löschen") {
                    client.deletePath("$filesRoot/$it", true)
                }
            }

        val finalRemote = diagnosticStep("Abschließenden NAS-Bestand einlesen") {
            scanRemote(client, filesRoot)
        }
        diagnosticStep("Abschließende Größen- und Bestandsprüfung") {
            verifyFiles(local, finalRemote)
        }
        if (finalRemote.files.keys.any { it !in local.files } ||
            finalRemote.dirs.any { it !in local.dirs }) {
            throw IOException("NAS-Abgleich ist nach der Bereinigung unvollständig.")
        }
        val missingBackups = localBackupFolders.filter { it.name !in remoteBackupNames }
        missingBackups.forEach { folder ->
            diagnosticStep("Neuen Signal-Nachrichtenordner '${folder.name}' übertragen") {
                uploadLocalFolder(app, uri, folder, remoteRoot, client)
            }
        }
        (remoteBackupNames - retainedBackupNames).forEach { stale ->
            diagnosticStep("Veralteten Signal-Nachrichtenordner '$stale' entfernen") {
                client.deletePath("$remoteRoot/$stale", true)
            }
        }
        rememberSyncedBackup(app, base, newestLocalBackup)
        return "Signal: Nachrichten-Backup gesichert. Files abgeglichen."
    }

    private fun listLocalBackupFolders(context: Context, tree: Uri): List<LocalBackupFolder> {
        val parentId = DocumentsContract.getTreeDocumentId(tree)
        val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
        val cursor = context.contentResolver.query(childUri, columns, null, null, null)
            ?: throw IOException("Signal-Ordner konnte nicht aufgelistet werden.")
        val result = mutableListOf<LocalBackupFolder>()
        cursor.use { c ->
            val idCol = c.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
            val nameCol = c.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
            val mimeCol = c.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
            while (c.moveToNext()) {
                val name = c.getString(nameCol).orEmpty()
                if (c.getString(mimeCol) == Document.MIME_TYPE_DIR && name.startsWith(PREFIX)) {
                    if (parse(name) == null) throw IOException("Ungültiges Zeitformat im Nachrichtenordner '$name'.")
                    result += LocalBackupFolder(name, c.getString(idCol) ?: throw IOException("Ungültige Dokument-ID."))
                }
            }
        }
        if (result.size != 2) throw IOException("Signal muss genau zwei datierte Nachrichtenordner enthalten; gefunden: ${result.size}.")
        return result
    }

    private fun summarizeLocalFiles(context: Context, tree: Uri): LocalSummary {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
            throw IOException("Die Android-Ordnerstatistik benötigt Android 10 oder neuer.")
        }

        // Nur den gemeinsamen, gehashten Signal-Dateibestand vergleichen.
        // Datierte Nachrichtenordner werden separat behandelt und können auf dem NAS
        // absichtlich zusätzliche, gemäß Aufbewahrungsregel geschützte Sicherungen enthalten.
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId)
        val columns = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE
        )
        val cursor = context.contentResolver.query(childrenUri, columns, null, null, null)
            ?: throw IOException("Signal-Ordner konnte für die Statistik nicht aufgelistet werden.")
        val filesId = cursor.use { c ->
            val idCol = c.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
            val nameCol = c.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
            val mimeCol = c.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
            var found: String? = null
            while (c.moveToNext()) {
                if (c.getString(nameCol) == "files" &&
                    c.getString(mimeCol) == Document.MIME_TYPE_DIR
                ) {
                    if (found != null) throw IOException("Mehrere 'files'-Ordner im Signal-Ordner gefunden.")
                    found = c.getString(idCol)
                }
            }
            found
        } ?: throw IOException("Der lokale Signal-Dateibestand 'files' fehlt.")

        val documentUri = DocumentsContract.buildDocumentUriUsingTree(tree, filesId)
        val metadata = DocumentsContract.getDocumentMetadata(context.contentResolver, documentUri)
            ?: throw IOException("Der Android-Dateisystemanbieter unterstützt keine Ordnerstatistik.")

        val count = metadata.getLong(DocumentsContract.METADATA_TREE_COUNT, -1L)
        val totalSize = metadata.getLong(DocumentsContract.METADATA_TREE_SIZE, -1L)
        if (count < 0L || totalSize < 0L) {
            throw IOException("Android lieferte keine gültige Statistik für den Signal-Dateibestand 'files'.")
        }

        Log.d(TAG, "Signal-Dateibestand 'files' über Android-Metadaten: count=$count, size=$totalSize, authority=" + tree.authority)
        return LocalSummary(count, totalSize)
    }

    private fun uploadLocalFolder(
        context: Context,
        tree: Uri,
        folder: LocalBackupFolder,
        remoteRoot: String,
        client: SynologyFileStationClient
    ) {
        val targetRoot = "$remoteRoot/${folder.name}"
        client.createFolder(remoteRoot, folder.name)
        val visited = hashSetOf<String>()
        fun walk(parentId: String, remoteParent: String) {
            if (!visited.add(parentId)) throw IOException("Doppelte Ordnerreferenz in '${folder.name}'.")
            val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
            val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE)
            val cursor = context.contentResolver.query(childUri, columns, null, null, null)
                ?: throw IOException("Nachrichtenordner '${folder.name}' konnte nicht gelesen werden.")
            cursor.use { c ->
                val idCol = c.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
                val nameCol = c.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
                val mimeCol = c.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
                val sizeCol = c.getColumnIndexOrThrow(Document.COLUMN_SIZE)
                while (c.moveToNext()) {
                    val id = c.getString(idCol) ?: throw IOException("Ungültige Dokument-ID.")
                    val name = c.getString(nameCol)?.takeIf { it.isNotBlank() && it != "." && it != ".." && !it.contains('/') && !it.contains('\\') }
                        ?: throw IOException("Ungültiger Dateiname im Nachrichtenordner.")
                    if (c.getString(mimeCol) == Document.MIME_TYPE_DIR) {
                        client.createFolder(remoteParent, name)
                        walk(id, "$remoteParent/$name")
                    } else {
                        val size = if (c.isNull(sizeCol)) -1L else c.getLong(sizeCol)
                        if (size < 0) throw IOException("Dateigröße von '$name' konnte nicht gelesen werden.")
                        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                        val temp = File(context.cacheDir, "signal-message-" + System.nanoTime() + ".tmp")
                        try {
                            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                                FileOutputStream(temp).use { output -> input.copyTo(output) }
                            } ?: throw IOException("Datei-Stream '$name' wurde nicht geöffnet.")
                            if (copied != size || temp.length() != size) throw IOException("Datei '$name' wurde unvollständig gelesen.")
                            client.upload(temp, remoteParent, overwrite = false, remoteFileName = name)
                            if (!client.verifySize(remoteParent, name, size)) throw IOException("Größenprüfung für '$name' fehlgeschlagen.")
                        } finally {
                            temp.delete()
                        }
                    }
                }
            }
        }
        walk(folder.documentId, targetRoot)
    }

    private fun latestLocalBackup(context: Context, tree: Uri): String? {
        val parentId = DocumentsContract.getTreeDocumentId(tree)
        val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val columns = arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
        val cursor = context.contentResolver.query(childUri, columns, null, null, null)
            ?: throw IOException("Signal-Ordner konnte nicht aufgelistet werden.")
        val names = mutableListOf<Pair<String, LocalDateTime>>()
        cursor.use { c ->
            val nameCol = c.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
            val mimeCol = c.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
            while (c.moveToNext()) {
                val name = c.getString(nameCol).orEmpty()
                if (c.getString(mimeCol) == Document.MIME_TYPE_DIR && name.startsWith(PREFIX)) {
                    val parsed = parse(name)
                        ?: throw IOException("Ungültiges Zeitformat im Nachrichtenordner '$name'.")
                    names += name to parsed
                }
            }
        }
        return names.maxByOrNull { it.second }?.first
    }

    private fun latestRemoteBackup(client: SynologyFileStationClient, root: String): String? {
        return client.listDirectory(root).asSequence()
            .filter { it.isDirectory && it.name.startsWith(PREFIX) }
            .map { entry ->
                val parsed = parse(entry.name)
                    ?: throw IOException("Ungültiges NAS-Nachrichtenordnerformat '${entry.name}'.")
                entry.name to parsed
            }
            .maxByOrNull { it.second }?.first
    }

    private fun rememberSyncedBackup(context: Context, base: String, newest: String) {
        context.getSharedPreferences("signal_sync_state", Context.MODE_PRIVATE)
            .edit()
            .putString("last_synced_backup:$base", newest)
            .apply()
    }

    private fun scanLocalFiles(context: Context, tree: Uri): LocalTree {
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId)
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
        val cursor = context.contentResolver.query(childUri, columns, null, null, null)
            ?: throw IOException("Signal-Ordner konnte nicht nach 'files' durchsucht werden.")
        val filesId = cursor.use { c ->
            val idCol = c.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
            val nameCol = c.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
            val mimeCol = c.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
            var found: String? = null
            while (c.moveToNext()) {
                if (c.getString(nameCol) == "files" && c.getString(mimeCol) == Document.MIME_TYPE_DIR) {
                    if (found != null) throw IOException("Mehrere 'files'-Ordner im Signal-Ordner gefunden.")
                    found = c.getString(idCol)
                }
            }
            found
        } ?: throw IOException("Der lokale Signal-Dateibestand 'files' fehlt.")

        val dirs = linkedSetOf<String>()
        val files = linkedMapOf<String, LocalFile>()
        val visited = hashSetOf<String>()
        fun walk(parentId: String, prefix: String) {
            if (!visited.add(parentId)) throw IOException("Doppelte Ordnerreferenz im Signal-Dateibestand 'files'.")
            val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
            val childColumns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE)
            val childCursor = context.contentResolver.query(uri, childColumns, null, null, null)
                ?: throw IOException("Signal-Dateibestand 'files' konnte nicht gelesen werden.")
            childCursor.use { c ->
                val idCol = c.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
                val nameCol = c.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
                val mimeCol = c.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
                val sizeCol = c.getColumnIndexOrThrow(Document.COLUMN_SIZE)
                while (c.moveToNext()) {
                    val id = c.getString(idCol) ?: throw IOException("Ungültige Dokument-ID in 'files'.")
                    val name = c.getString(nameCol)?.takeIf { it.isNotBlank() && it != "." && it != ".." && !it.contains('/') && !it.contains('\\') }
                        ?: throw IOException("Ungültiger Dateiname im Signal-Dateibestand 'files'.")
                    val rel = if (prefix.isBlank()) name else "$prefix/$name"
                    if (c.getString(mimeCol) == Document.MIME_TYPE_DIR) {
                        if (!dirs.add(rel)) throw IOException("Doppelter Ordner in 'files': $rel")
                        walk(id, rel)
                    } else {
                        val size = if (c.isNull(sizeCol)) -1L else c.getLong(sizeCol)
                        if (size < 0L) throw IOException("Dateigröße von '$rel' konnte nicht gelesen werden.")
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                        if (files.put(rel, LocalFile(docUri, size)) != null) throw IOException("Doppelte Datei in 'files': $rel")
                    }
                }
            }
        }
        walk(filesId, "")
        return LocalTree(dirs, files, emptySet())
    }

    private fun scanLocal(context: Context, tree: Uri): LocalTree {
        val dirs = linkedSetOf<String>()
        val files = linkedMapOf<String, LocalFile>()
        val backups = linkedSetOf<String>()
        val visited = hashSetOf<String>()
        fun walk(parentId: String, prefix: String) {
            if (!visited.add(parentId)) throw IOException("Doppelte Ordnerreferenz im Signal-Verzeichnis.")
            val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
            val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE)
            val cursor = context.contentResolver.query(childUri, columns, null, null, null)
                ?: throw IOException("Signal-Ordnerinhalt konnte nicht gelesen werden.")
            cursor.use { c ->
                val idCol = c.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
                val nameCol = c.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
                val mimeCol = c.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
                val sizeCol = c.getColumnIndexOrThrow(Document.COLUMN_SIZE)
                while (c.moveToNext()) {
                    val id = c.getString(idCol) ?: throw IOException("Ungültige Dokument-ID.")
                    val name = c.getString(nameCol)?.takeIf { it.isNotBlank() && it != "." && it != ".." && !it.contains('/') && !it.contains('\\') }
                        ?: throw IOException("Ungültiger Dateiname im Signal-Ordner.")
                    val rel = if (prefix.isBlank()) name else "$prefix/$name"
                    if (c.getString(mimeCol) == Document.MIME_TYPE_DIR) {
                        if (!dirs.add(rel)) throw IOException("Doppelter Ordner: $rel")
                        if (prefix.isBlank() && name.startsWith(PREFIX)) {
                            if (parse(name) == null) throw IOException("Ungültiges Zeitformat im Nachrichtenordner '$name'.")
                            backups.add(name)
                        }
                        walk(id, rel)
                    } else {
                        val size = if (c.isNull(sizeCol)) -1L else c.getLong(sizeCol)
                        if (size < 0) throw IOException("Dateigröße von '$rel' konnte nicht gelesen werden.")
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                        if (files.put(rel, LocalFile(docUri, size)) != null) throw IOException("Doppelte Datei: $rel")
                    }
                }
            }
        }
        walk(DocumentsContract.getTreeDocumentId(tree), "")
        return LocalTree(dirs, files, backups)
    }

    private fun scanRemote(client: SynologyFileStationClient, root: String): RemoteTree {
        val dirs = linkedSetOf<String>()
        val files = linkedMapOf<String, Long>()
        val backups = linkedSetOf<String>()
        val visited = hashSetOf<String>()
        fun walk(path: String, top: Boolean) {
            if (!visited.add(path)) throw IOException("Zyklische NAS-Ordnerstruktur.")
            val entries = try {
                client.listDirectory(path)
            } catch (e: Exception) {
                val detail = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                throw NasException("NAS-Ordner '$path' konnte nicht aufgelistet werden: $detail", (e as? NasException)?.retryable ?: false, e)
            }
            entries.forEach { item ->
                if (!item.path.startsWith("$root/")) throw IOException("NAS-Pfad liegt außerhalb des Signal-Zielordners.")
                val rel = item.path.removePrefix("$root/")
                if (rel.isBlank() || rel.split('/').any { it.isBlank() || it == "." || it == ".." }) throw IOException("Ungültiger NAS-Pfad.")
                if (item.isDirectory) {
                    dirs.add(rel)
                    if (top && item.name.startsWith(PREFIX)) {
                        if (parse(item.name) == null) throw IOException("Ungültiger NAS-Nachrichtenordner '" + item.name + "'.")
                        backups.add(item.name)
                    }
                    walk(item.path, false)
                } else files[rel] = item.size
            }
        }
        walk(root, true)
        return RemoteTree(dirs, files, backups)
    }

    private fun verifyFiles(local: LocalTree, remote: RemoteTree) {
        local.files.forEach { (path, file) ->
            val size = remote.files[path] ?: throw IOException("Signal-Datei '$path' fehlt auf der NAS.")
            if (size != file.size) throw IOException("Größenabweichung bei Signal-Datei '$path'.")
        }
    }

    private fun same(a: LocalTree, b: LocalTree) =
        a.dirs == b.dirs && a.files.mapValues { it.value.size } == b.files.mapValues { it.value.size } && a.backups == b.backups

    private fun parse(name: String): LocalDateTime? {
        val value = name.removePrefix(PREFIX)
        return formatters.firstNotNullOfOrNull { formatter ->
            try {
                LocalDateTime.parse(value, formatter)
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }

    private fun newest(names: Set<String>): String? =
        names.mapNotNull { name -> parse(name)?.let { name to it } }.maxByOrNull { it.second }?.first

    private fun determineRetainedBackupNames(localNames: Set<String>, remoteNames: Set<String>): Set<String> {
        val localDays = localNames.mapNotNull { parse(it)?.toLocalDate() }.toSet()
        if (localDays.size != 1) return localNames

        val currentDay = localDays.single()
        val previousDay = remoteNames.mapNotNull { name ->
            parse(name)?.toLocalDate()?.takeIf { it.isBefore(currentDay) }
        }.maxOrNull() ?: return localNames

        val previousDayBackups = remoteNames
            .filter { parse(it)?.toLocalDate() == previousDay }
            .sortedByDescending { parse(it) ?: LocalDateTime.MIN }
            .take(2)
            .toSet()
        return localNames + previousDayBackups
    }

    private fun protectedByBackupRetention(path: String, retainedBackupNames: Set<String>): Boolean =
        retainedBackupNames.any { backup ->
            path == backup || path.startsWith("$backup/") || backup.startsWith("$path/")
        }
}