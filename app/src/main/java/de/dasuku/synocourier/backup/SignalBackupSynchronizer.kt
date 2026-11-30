package de.dasuku.synocourier.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.documentfile.provider.DocumentFile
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
    private const val PREFIX = "signal-backup-"
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm", Locale.ROOT)
    private data class LocalFile(val uri: Uri, val size: Long)
    private data class LocalTree(val dirs: Set<String>, val files: Map<String, LocalFile>, val backups: Set<String>)
    private data class RemoteTree(val dirs: Set<String>, val files: Map<String, Long>, val backups: Set<String>)

    fun sync(context: Context, client: SynologyFileStationClient, base: String): String {
        val app = context.applicationContext
        val uri = app.getSharedPreferences("module_settings", Context.MODE_PRIVATE)
            .getString("signal_folder_uri", null)?.let(Uri::parse)
            ?: throw IOException("Signal-Ordner ist nicht ausgewählt.")
        if (app.contentResolver.persistedUriPermissions.none { it.uri == uri && it.isReadPermission }) {
            throw IOException("Zugriffsrecht auf den Signal-Ordner fehlt.")
        }
        val root = DocumentFile.fromTreeUri(app, uri) ?: throw IOException("Signal-Ordner kann nicht geöffnet werden.")
        if (root.name != ROOT) throw IOException("Der ausgewählte Ordner heißt nicht SignalBackups.")

        val local = scanLocal(app, uri)
        if (!same(local, scanLocal(app, uri))) throw IOException("Signal-Ordner wurde während des Einlesens verändert. Keine Löschungen durchgeführt.")

        val remoteRoot = "$base/$ROOT"
        runCatching { client.createFolder(base, ROOT) }
        val remote = scanRemote(client, remoteRoot)
        val newest = newest(local.backups + remote.backups)

        // Ordnerstruktur inklusive leerer Verzeichnisse anlegen.
        local.dirs.sortedBy { it.count { ch -> ch == '/' } }.forEach { rel ->
            var parent = remoteRoot
            rel.split('/').forEach { part ->
                val exists = runCatching { client.listDirectory(parent).any { it.isDirectory && it.name == part } }.getOrDefault(false)
                if (!exists) client.createFolder(parent, part)
                parent += "/$part"
            }
        }

        var uploaded = 0
        for ((rel, item) in local.files) {
            val oldSize = remote.files[rel]
            if (oldSize != null) {
                if (oldSize != item.size) throw IOException("NAS-Datei '$rel' hat eine andere Größe und wird nicht überschrieben.")
                continue
            }
            val temp = File(app.cacheDir, "signal-" + System.nanoTime() + ".tmp")
            try {
                val copied = app.contentResolver.openInputStream(item.uri)?.use { input ->
                    FileOutputStream(temp).use { output -> input.copyTo(output) }
                } ?: throw IOException("Signal-Datei '$rel' kann nicht gelesen werden.")
                if (copied != item.size || temp.length() != item.size) throw IOException("Signal-Datei '$rel' wurde unvollständig gelesen.")
                val parent = rel.substringBeforeLast('/', "")
                val remoteDir = if (parent.isBlank()) remoteRoot else "$remoteRoot/$parent"
                client.upload(temp, remoteDir, overwrite = false, remoteFileName = rel.substringAfterLast('/'))
                if (!client.verifySize(remoteDir, rel.substringAfterLast('/'), item.size)) throw IOException("Größenprüfung für '$rel' fehlgeschlagen.")
                uploaded++
            } finally { temp.delete() }
        }

        val afterUpload = scanRemote(client, remoteRoot)
        verifyFiles(local, afterUpload)

        // Ohne sicher identifizierten Zeitstempel wird grundsätzlich nichts gelöscht.
        if (newest != null) {
            if (!same(local, scanLocal(app, uri))) throw IOException("Signal-Ordner hat sich vor dem Löschen verändert. Keine Löschungen durchgeführt.")
            afterUpload.files.keys.filter { it !in local.files && !protected(it, newest) }.forEach {
                client.deletePath("$remoteRoot/$it", false)
            }
            afterUpload.dirs.filter { it !in local.dirs && !protected(it, newest) }
                .sortedByDescending { it.count { ch -> ch == '/' } }
                .forEach { client.deletePath("$remoteRoot/$it", true) }
        }

        val finalRemote = scanRemote(client, remoteRoot)
        verifyFiles(local, finalRemote)
        if (newest != null && (finalRemote.files.keys.any { it !in local.files && !protected(it, newest) } ||
                finalRemote.dirs.any { it !in local.dirs && !protected(it, newest) })) {
            throw IOException("NAS-Abgleich ist nach der Bereinigung unvollständig.")
        }
        return if (newest == null) {
            "Signal: $uploaded neue Dateien übertragen und geprüft. Löschungen aus Sicherheitsgründen ausgelassen."
        } else {
            "Signal: $uploaded neue Dateien übertragen und geprüft. Geschützter Nachrichtenordner: $newest."
        }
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
            client.listDirectory(path).forEach { item ->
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

    private fun parse(name: String): LocalDateTime? = try {
        LocalDateTime.parse(name.removePrefix(PREFIX), formatter)
    } catch (_: DateTimeParseException) { null }

    private fun newest(names: Set<String>): String? =
        names.mapNotNull { name -> parse(name)?.let { name to it } }.maxByOrNull { it.second }?.first

    private fun protected(path: String, newest: String) =
        path == newest || path.startsWith("$newest/") || newest.startsWith("$path/")
}
