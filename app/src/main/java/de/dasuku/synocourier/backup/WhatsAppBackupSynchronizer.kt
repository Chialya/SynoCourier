package de.dasuku.synocourier.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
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
import de.dasuku.synocourier.settings.AppSettings

/** Sicherer Spiegelabgleich für den ausgewählten WhatsAppBackups-Ordner. */
object WhatsAppBackupSynchronizer {
    private const val ROOT = "WhatsAppBackups"
    private const val TAG = "WhatsAppBackup"
    /** Puffer auf die Referenzzeit für „geänderte Unterordner“ (Uhren-/Dateisystem-Ungenauigkeit). */
    private const val CHANGE_BUFFER_MS = 60 * 60_000L
    /** Unfertige Nachrichtenordner auf dem NAS (erst nach vollständigem Upload umbenannt). */
    private const val PARTIAL_PREFIX = ".partial-"
    @Volatile private var diagnosticContext: Context? = null
    /** Fortschritt (Anteil 0..1 oder null = unbestimmt, aktueller Schritt/Datei) für die Anzeige. */
    @Volatile private var progressSink: ((Float?, String) -> Unit)? = null

    private fun progress(fraction: Float?, detail: String) {
        RunCoordinator.throwIfBackupCancelled()
        progressSink?.invoke(fraction, detail)
    }

    private fun saveDiagnostic(line: String) {
        diagnosticContext?.let { BackupLog.event(it, "WHATSAPP", line) }
    }

    private inline fun <T> diagnosticStep(label: String, action: () -> T): T {
        val started = System.nanoTime()
        progress(null, label)
        try {
            val result = action()
            val line = "$label abgeschlossen in ${(System.nanoTime() - started) / 1_000_000L} ms"
            Log.i(TAG, line)
            saveDiagnostic(line)
            return result
        } catch (e: RunCoordinator.CancelledException) {
            throw e
        } catch (e: Exception) {
            val detail = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            val line = "$label nach ${(System.nanoTime() - started) / 1_000_000L} ms fehlgeschlagen: $detail"
            Log.e(TAG, line, e)
            saveDiagnostic(line)
            // Mit DSM-Fehlercode ist die Meldung bereits verständlich; der Schritt steht im Protokoll.
            if (e is NasException && e.code != null) throw NasException("WhatsApp: ${e.message}", e.retryable, e, e.code)
            throw NasException(
                "WhatsApp-Synchronisierung – $label fehlgeschlagen: $detail",
                (e as? NasException)?.retryable ?: false,
                e
            )
        }
    }
    private const val PREFIX = WhatsAppBackupNames.PREFIX
    private fun parse(name: String) = WhatsAppBackupNames.parse(name)
    private fun newest(names: Set<String>) = WhatsAppBackupNames.newest(names)
    private data class LocalFile(val uri: Uri, val size: Long)
    private data class LocalBackupFolder(val name: String, val documentId: String, val lastModified: Long?)
    private data class LocalSummary(val count: Long, val totalSize: Long)
    private data class LocalTree(val dirs: Set<String>, val files: Map<String, LocalFile>, val backups: Set<String>)
    private data class RemoteTree(val dirs: Set<String>, val files: Map<String, Long>, val backups: Set<String>)

    fun sync(
        context: Context,
        client: SynologyFileStationClient,
        base: String,
        /** Nachlauf nach 5 Minuten: kürzere Ruhezeit, siehe [FolderActivity]. */
        isFollowUp: Boolean = false,
        onProgress: (Float?, String) -> Unit = { _, _ -> }
    ): String {
        val syncStarted = System.nanoTime()
        val app = context.applicationContext
        diagnosticContext = app
        progressSink = onProgress
        Log.i(TAG, "WhatsApp-Synchronisierung gestartet")
        saveDiagnostic("WhatsApp-Synchronisierung gestartet")
        val uri = AppSettings.whatsappFolderUri(app)?.let(Uri::parse)
            ?: throw IOException("WhatsApp-Ordner ist nicht ausgewählt.")
        if (!SafTree.hasPersistedPermission(app, uri, write = false)) {
            throw IOException("Zugriffsrecht auf den WhatsApp-Ordner fehlt.")
        }
        val root = DocumentFile.fromTreeUri(app, uri) ?: throw IOException("WhatsApp-Ordner kann nicht geöffnet werden.")
        if (root.name != ROOT) throw IOException("Der ausgewählte Ordner heißt nicht WhatsAppBackups.")

        val remoteRoot = "$base/$ROOT"
        val baseEntries = diagnosticStep("NAS-Zielpfad '$base' auflisten") {
            client.listDirectory(base)
        }
        val rootEntry = baseEntries.firstOrNull { it.name == ROOT }
        if (rootEntry != null && !rootEntry.isDirectory) {
            throw NasException("WhatsApp-Ziel '$remoteRoot' existiert auf dem NAS als Datei statt als Ordner.", false)
        }
        if (rootEntry == null) {
            diagnosticStep("NAS-Ordner '$remoteRoot' anlegen") {
                client.createFolder(base, ROOT)
            }
        }

        // Der gemeinsame WhatsApp-Dateibestand muss auch bei einem neuen oder leeren
        // WhatsAppBackups-Ziel vorhanden sein, bevor Statistik oder Scan darauf zugreifen.
        val rootEntries = diagnosticStep("NAS-WhatsApp-Zielordner '$remoteRoot' auflisten") {
            client.listDirectory(remoteRoot)
        }
        val filesEntry = rootEntries.firstOrNull { it.name == "files" }
        if (filesEntry != null && !filesEntry.isDirectory) {
            throw NasException("WhatsApp-Dateibestand '$remoteRoot/files' existiert auf dem NAS als Datei statt als Ordner.", false)
        }
        if (filesEntry == null) {
            diagnosticStep("NAS-Ordner '$remoteRoot/files' anlegen") {
                client.createFolder(remoteRoot, "files")
            }
            val createdFilesEntry = diagnosticStep("NAS-Ordner '$remoteRoot/files' prüfen") {
                client.listDirectory(remoteRoot).firstOrNull { it.name == "files" }
            }
            if (createdFilesEntry?.isDirectory != true) {
                throw NasException("WhatsApp-Dateibestand '$remoteRoot/files' konnte nicht erstellt und verifiziert werden.", false)
            }
        }

        val runStartedAt = System.currentTimeMillis()
        val filesRoot = "$remoteRoot/files"

        // Lokaler Bestand: genau zwei Nachrichtenordner (sonst Abbruch ohne Änderungen) und die
        // Unterordner von 'files' – je eine Abfrage, ohne die Unterordner zu öffnen.
        val busyWindowMs = if (isFollowUp) FolderActivity.FOLLOW_UP_WINDOW_MS else FolderActivity.BUSY_WINDOW_MS
        val localFolderEntries = diagnosticStep("Lokale WhatsApp-Nachrichtenordner ermitteln") {
            SafTree.children(app, uri, SafTree.rootId(uri), "WhatsApp-Ordner konnte nicht aufgelistet werden.")
                .filter { it.isDirectory && it.name.startsWith(PREFIX) }
        }
        // Außerhalb von diagnosticStep, sonst würde daraus ein endgültiger Fehler statt des Nachlaufs.
        if (FolderActivity.isWriting(localFolderEntries.map { FolderActivity.Folder(it.name, it.lastModified) }, System.currentTimeMillis(), busyWindowMs)) {
            saveDiagnostic("WhatsApp schreibt gerade: ${localFolderEntries.joinToString { it.name }}")
            throw WhatsAppBusyException()
        }
        val localBackupFolders = diagnosticStep("Lokale WhatsApp-Nachrichtenordner prüfen") {
            checkedBackupFolders(localFolderEntries)
        }
        val localBackupNames = localBackupFolders.map { it.name }.toSet()
        val newestLocalBackup = newest(localBackupNames)
            ?: throw IOException("Neuester WhatsApp-Nachrichtenordner konnte nicht bestimmt werden.")
        val localFilesId = SafTree.findDirectory(app, uri, SafTree.rootId(uri), "files", "WhatsApp-Ordner konnte nicht nach 'files' durchsucht werden.")
            ?: throw IOException("Der lokale WhatsApp-Dateibestand 'files' fehlt. Auf dem NAS wird nichts geändert.")
        val localFilesChildren = diagnosticStep("Lokale Unterordner von 'files' auflisten") {
            SafTree.children(app, uri, localFilesId, "WhatsApp-Dateibestand 'files' konnte nicht gelesen werden.")
        }
        if (localFilesChildren.isEmpty()) {
            throw IOException("Der lokale WhatsApp-Dateibestand 'files' ist leer. Auf dem NAS wird nichts geändert.")
        }

        // Schreibt WhatsApp gerade (Ruhezeit siehe FolderActivity), wird WhatsApp ausgelassen.
        val now = System.currentTimeMillis()
        val latestChange = (localBackupFolders.mapNotNull { it.lastModified } + localFilesChildren.mapNotNull { it.lastModified })
            .filter { it <= now }
            .maxOrNull()
        if (latestChange != null && now - latestChange < busyWindowMs) {
            saveDiagnostic("Letzte Änderung im WhatsApp-Ordner vor ${(now - latestChange) / 1000} s – WhatsApp schreibt vermutlich noch.")
            throw WhatsAppBusyException()
        }

        val remoteBackupNames = rootEntries.asSequence()
            .filter { it.isDirectory && it.name.startsWith(PREFIX) }
            .map { entry ->
                if (parse(entry.name) == null) throw IOException("Ungültiger NAS-Nachrichtenordner '${entry.name}'.")
                entry.name
            }.toSet()

        // Nachrichtenordner: fehlende hochladen (über unfertigen Namen, erst danach umbenennen),
        // danach Rotation – das NAS behält genau die Nachrichtenordner, die auf dem Handy liegen.
        // Erst am Ende eines vollständig erfolgreichen Laufs wird die Referenzzeit gespeichert.
        fun finishMessageBackups() {
            rootEntries.filter { it.isDirectory && it.name.startsWith(PARTIAL_PREFIX) }.forEach { partial ->
                diagnosticStep("Unfertigen NAS-Nachrichtenordner '${partial.name}' entfernen") {
                    client.deletePath("$remoteRoot/${partial.name}", true)
                }
            }
            val missingBackups = localBackupFolders.filter { it.name !in remoteBackupNames }
            missingBackups.forEach { folder ->
                diagnosticStep("Neuen WhatsApp-Nachrichtenordner '${folder.name}' übertragen") {
                    uploadLocalFolder(app, uri, folder, remoteRoot, client)
                }
            }
            (remoteBackupNames - localBackupNames).forEach { stale ->
                diagnosticStep("Veralteten WhatsApp-Nachrichtenordner '$stale' entfernen") {
                    client.deletePath("$remoteRoot/$stale", true)
                }
            }
            rememberSyncedBackup(app, base, newestLocalBackup)
            AppSettings.setWhatsAppLastSuccessAt(app, base, runStartedAt)
        }

        fun filesStatisticsEqual(label: String): Boolean {
            val local = diagnosticStep("Lokale Statistik von 'files' ermitteln ($label)") {
                summarizeLocalFiles(app, uri)
            }
            val remote = diagnosticStep("NAS-Statistik von 'files' ermitteln ($label)") {
                client.searchSummary(filesRoot)
            }
            val equal = local.count == remote.count.toLong() && local.totalSize == remote.totalSize
            saveDiagnostic(
                "Statistik ($label): lokal ${local.count} Dateien/${local.totalSize} Byte; " +
                    "NAS ${remote.count} Dateien/${remote.totalSize} Byte; gleich=$equal"
            )
            return equal
        }

        // 1. Schnellprüfung: gleiche Nachrichtenordner und gleiche Anzahl/Größe in 'files'.
        if (filesStatisticsEqual("Schnellprüfung")) {
            val unchanged = remoteBackupNames == localBackupNames
            finishMessageBackups()
            return if (unchanged) "WhatsApp: unverändert." else "WhatsApp: Nachrichten-Backup gesichert. Files unverändert."
        }

        // 2. Gezielt: nur seit dem letzten erfolgreichen Lauf geänderte oder neue Unterordner.
        //    Ohne gespeicherte Referenz (Neuinstallation, App-Daten gelöscht) direkt vollständig.
        val reference = AppSettings.whatsappLastSuccessAt(app, base)
        if (reference == null) {
            saveDiagnostic("Kein gespeicherter Stand des letzten Abgleichs – vollständiger Abgleich.")
        } else {
            val targetedDone = syncChangedSubfolders(app, uri, client, filesRoot, localFilesId, localFilesChildren, reference - CHANGE_BUFFER_MS)
            if (targetedDone && filesStatisticsEqual("nach gezieltem Abgleich")) {
                finishMessageBackups()
                return "WhatsApp: Nachrichten-Backup gesichert. Files gezielt abgeglichen."
            }
        }

        // 3. Vollständig: alle Unterordner in beide Richtungen.
        // Erst bei abweichender Dateistatistik erfolgt der vollständige Pfadvergleich.
        saveDiagnostic("Statistik weicht ab; starte vollständigen Abgleich. Löschungen bleiben bis zur erneuten Bestandsprüfung gesperrt.")
        val local = diagnosticStep("Lokalen WhatsApp-Dateibestand 'files' vollständig einlesen") {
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
                throw NasException("WhatsApp-Datei '$path' existiert auf dem NAS bereits als Ordner.", false)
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
                throw NasException("WhatsApp-Ordner '$rel' existiert auf dem NAS bereits als Datei.", false)
            }
            if (rel !in knownDirs) {
                val parentRel = rel.substringBeforeLast('/', "")
                if (parentRel.isNotBlank() && parentRel !in knownDirs) {
                    throw NasException("NAS-Elternordner für WhatsApp-Verzeichnis '$rel' fehlt.", false)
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
        val filesToUpload = local.files.count { (rel, _) -> rel !in remote.files }.coerceAtLeast(1)
        for ((rel, item) in local.files) {
            if (rel in remote.dirs) {
                throw NasException("WhatsApp-Datei '$rel' existiert auf dem NAS bereits als Ordner.", false)
            }
            val oldSize = remote.files[rel]
            if (oldSize != null) {
                if (oldSize != item.size) throw IOException("NAS-Datei '$rel' hat eine andere Größe und wird nicht überschrieben.")
                continue
            }
            progress(uploaded.toFloat() / filesToUpload, "files/$rel (${uploaded + 1} von $filesToUpload)")
            val temp = File(app.cacheDir, "whatsapp-" + System.nanoTime() + ".tmp")
            try {
                val copied = diagnosticStep("Lokale WhatsApp-Datei '$rel' lesen") {
                    app.contentResolver.openInputStream(item.uri)?.use { input ->
                        FileOutputStream(temp).use { output -> input.copyTo(output) }
                    } ?: throw IOException("Datei-Stream wurde nicht geöffnet.")
                }
                if (copied != item.size || temp.length() != item.size) {
                    throw IOException("WhatsApp-Datei '$rel' wurde unvollständig gelesen (erwartet ${item.size} Byte, gelesen $copied Byte).")
                }
                val parent = rel.substringBeforeLast('/', "")
                val remoteDir = if (parent.isBlank()) filesRoot else "$filesRoot/$parent"
                diagnosticStep("WhatsApp-Datei '$rel' in '$remoteDir' hochladen") {
                    client.upload(temp, remoteDir, overwrite = false, remoteFileName = rel.substringAfterLast('/'))
                }
                val sizeOk = diagnosticStep("Größe der NAS-Datei '$rel' prüfen") {
                    client.verifySize(remoteDir, rel.substringAfterLast('/'), item.size)
                }
                if (!sizeOk) throw IOException("Größenprüfung für WhatsApp-Datei '$rel' fehlgeschlagen (erwartet ${item.size} Byte).")
                uploaded++
            } finally { temp.delete() }
        }

        // Ohne Bereinigungsbedarf sind die Anfangsscans und Einzelprüfungen ausreichend.
        if (staleFiles.isEmpty() && staleDirs.isEmpty()) {
            finishMessageBackups()
            return "WhatsApp: Nachrichten-Backup gesichert. Files abgeglichen."
        }

        // Löschen nur nach erneut vollständig bestätigtem lokalen und entfernten Bestand.
        if (newest == null) {
            throw IOException("Geschützter Nachrichtenordner konnte nicht sicher bestimmt werden. Keine Löschungen durchgeführt.")
        }
        val localBeforeDelete = diagnosticStep("Lokalen WhatsApp-Ordner vor dem Löschen erneut einlesen") {
            scanLocalFiles(app, uri)
        }
        if (!same(local, localBeforeDelete)) {
            throw IOException("WhatsApp-Ordner hat sich vor dem Löschen verändert. Keine Löschungen durchgeführt.")
        }
        val remoteBeforeDelete = diagnosticStep("NAS-Bestand vor dem Löschen erneut vollständig einlesen") {
            scanRemote(client, filesRoot)
        }
        diagnosticStep("Lokale und entfernte WhatsApp-Dateien vor dem Löschen vergleichen") {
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
        finishMessageBackups()
        return "WhatsApp: Nachrichten-Backup gesichert. Files abgeglichen."
    }

    /** Genau zwei fertige Nachrichtenordner; Reste abgebrochener Sicherungen (`-tmp`) zählen nicht. */
    private fun checkedBackupFolders(entries: List<SafTree.Child>): List<LocalBackupFolder> {
        val result = entries
            .filterNot { FolderActivity.isTemporary(it.name) }
            .map { child ->
                if (parse(child.name) == null) throw IOException("Ungültiges Zeitformat im Nachrichtenordner '${child.name}'.")
                LocalBackupFolder(child.name, child.id, child.lastModified)
            }
        if (result.size != 2) throw IOException("WhatsApp muss genau zwei datierte Nachrichtenordner enthalten; gefunden: ${result.size}.")
        return result
    }

    private fun summarizeLocalFiles(context: Context, tree: Uri): LocalSummary {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
            throw IOException("Die Android-Ordnerstatistik benötigt Android 10 oder neuer.")
        }

        // Nur den gemeinsamen, gehashten WhatsApp-Dateibestand vergleichen.
        // Datierte Nachrichtenordner werden separat behandelt und können auf dem NAS
        // absichtlich zusätzliche, gemäß Aufbewahrungsregel geschützte Sicherungen enthalten.
        val filesId = SafTree.findDirectory(context, tree, SafTree.rootId(tree), "files", "WhatsApp-Ordner konnte für die Statistik nicht aufgelistet werden.")
            ?: throw IOException("Der lokale WhatsApp-Dateibestand 'files' fehlt.")

        val documentUri = SafTree.documentUri(tree, filesId)
        val metadata = DocumentsContract.getDocumentMetadata(context.contentResolver, documentUri)
            ?: throw IOException("Der Android-Dateisystemanbieter unterstützt keine Ordnerstatistik.")

        val count = metadata.getLong(DocumentsContract.METADATA_TREE_COUNT, -1L)
        val totalSize = metadata.getLong(DocumentsContract.METADATA_TREE_SIZE, -1L)
        if (count < 0L || totalSize < 0L) {
            throw IOException("Android lieferte keine gültige Statistik für den WhatsApp-Dateibestand 'files'.")
        }

        Log.d(TAG, "WhatsApp-Dateibestand 'files' über Android-Metadaten: count=$count, size=$totalSize, authority=" + tree.authority)
        return LocalSummary(count, totalSize)
    }

    private fun uploadLocalFolder(
        context: Context,
        tree: Uri,
        folder: LocalBackupFolder,
        remoteRoot: String,
        client: SynologyFileStationClient
    ) {
        // Erst unter unfertigem Namen hochladen; ein Ordner mit dem endgültigen Namen ist damit immer vollständig.
        val partialName = PARTIAL_PREFIX + folder.name
        val targetRoot = "$remoteRoot/$partialName"
        client.createFolder(remoteRoot, partialName)
        val visited = hashSetOf<String>()
        fun walk(parentId: String, remoteParent: String) {
            if (!visited.add(parentId)) throw IOException("Doppelte Ordnerreferenz in '${folder.name}'.")
            for (child in SafTree.children(context, tree, parentId, "Nachrichtenordner '${folder.name}' konnte nicht gelesen werden.")) {
                val name = SafTree.safeName(child.name) ?: throw IOException("Ungültiger Dateiname im Nachrichtenordner.")
                if (child.isDirectory) {
                    client.createFolder(remoteParent, name)
                    walk(child.id, "$remoteParent/$name")
                } else {
                    val size = child.size ?: -1L
                    if (size < 0) throw IOException("Dateigröße von '$name' konnte nicht gelesen werden.")
                    val uri = SafTree.documentUri(tree, child.id)
                    progress(null, "${folder.name}/$name")
                    val temp = File(context.cacheDir, "whatsapp-message-" + System.nanoTime() + ".tmp")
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
        walk(folder.documentId, targetRoot)
        client.renamePath(targetRoot, folder.name)
    }

    /**
     * Gezielter Abgleich von 'files': nur Unterordner, die auf dem Handy neu sind oder seit [changedSince]
     * geändert wurden; auf dem Handy gelöschte Dateien/Ordner werden nach erneuter lokaler Prüfung
     * auf dem NAS entfernt. false = nicht möglich (verschachtelte Ordner) → vollständiger Abgleich.
     */
    private fun syncChangedSubfolders(
        context: Context,
        tree: Uri,
        client: SynologyFileStationClient,
        filesRoot: String,
        localFilesId: String,
        localChildren: List<SafTree.Child>,
        changedSince: Long
    ): Boolean {
        val remoteTop = diagnosticStep("NAS-Unterordner von 'files' auflisten") { client.listDirectory(filesRoot) }
        val remoteDirs = remoteTop.filter { it.isDirectory }.map { it.name }.toSet()
        val remoteTopFiles = remoteTop.filter { !it.isDirectory }.associate { it.name to it.size }

        localChildren.filter { !it.isDirectory }.forEach { file ->
            val name = SafTree.safeName(file.name) ?: throw IOException("Ungültiger Dateiname im WhatsApp-Dateibestand 'files'.")
            val size = file.size ?: throw IOException("Dateigröße von '$name' konnte nicht gelesen werden.")
            val remoteSize = remoteTopFiles[name]
            if (remoteSize == null) uploadVerified(context, SafTree.documentUri(tree, file.id), size, filesRoot, name, client)
            else if (remoteSize != size) throw IOException("NAS-Datei '$name' hat eine andere Größe und wird nicht überschrieben.")
        }

        val changed = localChildren.filter { child ->
            child.isDirectory && (child.name !in remoteDirs || (child.lastModified ?: Long.MAX_VALUE) >= changedSince)
        }
        saveDiagnostic("Gezielter Abgleich: ${changed.size} von ${localChildren.count { it.isDirectory }} Unterordnern neu oder geändert")
        changed.forEachIndexed { index, dir ->
            val name = SafTree.safeName(dir.name) ?: throw IOException("Ungültiger Ordnername im WhatsApp-Dateibestand 'files'.")
            progress(index.toFloat() / changed.size, "files/$name (${index + 1} von ${changed.size})")
            val localFiles = SafTree.children(context, tree, dir.id, "WhatsApp-Unterordner '$name' konnte nicht gelesen werden.")
            if (localFiles.any { it.isDirectory }) {
                saveDiagnostic("Unterordner '$name' enthält weitere Ordner – vollständiger Abgleich nötig.")
                return false
            }
            val remoteDir = "$filesRoot/$name"
            val remoteFiles = if (name in remoteDirs) {
                client.listDirectory(remoteDir).also { entries ->
                    if (entries.any { it.isDirectory }) {
                        saveDiagnostic("NAS-Unterordner '$name' enthält weitere Ordner – vollständiger Abgleich nötig.")
                        return false
                    }
                }.associate { it.name to it.size }
            } else {
                diagnosticStep("NAS-Ordner '$remoteDir' anlegen") { client.createFolder(filesRoot, name) }
                emptyMap()
            }
            localFiles.forEach { file ->
                val fileName = SafTree.safeName(file.name) ?: throw IOException("Ungültiger Dateiname in 'files/$name'.")
                val size = file.size ?: throw IOException("Dateigröße von '$name/$fileName' konnte nicht gelesen werden.")
                val remoteSize = remoteFiles[fileName]
                if (remoteSize == null) uploadVerified(context, SafTree.documentUri(tree, file.id), size, remoteDir, fileName, client)
                else if (remoteSize != size) throw IOException("NAS-Datei '$name/$fileName' hat eine andere Größe und wird nicht überschrieben.")
            }
            // Auf dem Handy gelöschte Dateien: lokal erneut prüfen, erst dann auf dem NAS löschen.
            val stale = remoteFiles.keys - localFiles.map { it.name }.toSet()
            if (stale.isNotEmpty()) {
                val recheck = SafTree.children(context, tree, dir.id, "WhatsApp-Unterordner '$name' konnte nicht erneut gelesen werden.")
                    .map { it.name }.toSet()
                stale.filter { it !in recheck }.forEach { fileName ->
                    diagnosticStep("Überflüssige NAS-Datei '$name/$fileName' löschen") {
                        client.deletePath("$remoteDir/$fileName", false)
                    }
                }
            }
        }

        // Auf dem Handy ganz gelöschte Unterordner: lokal erneut prüfen, erst dann auf dem NAS löschen.
        val staleDirs = remoteDirs - localChildren.filter { it.isDirectory }.map { it.name }.toSet()
        if (staleDirs.isNotEmpty()) {
            val recheck = SafTree.children(context, tree, localFilesId, "WhatsApp-Dateibestand 'files' konnte nicht erneut gelesen werden.")
                .filter { it.isDirectory }.map { it.name }.toSet()
            if (recheck.isEmpty()) throw IOException("Lokaler WhatsApp-Dateibestand 'files' ist leer. Keine Löschungen durchgeführt.")
            staleDirs.filter { it !in recheck }.forEach { dirName ->
                diagnosticStep("Überflüssigen NAS-Ordner 'files/$dirName' löschen") {
                    client.deletePath("$filesRoot/$dirName", true)
                }
            }
        }
        return true
    }

    /** Lokale Datei über eine Temp-Datei hochladen und die Größe auf dem NAS prüfen. */
    private fun uploadVerified(
        context: Context,
        uri: Uri,
        size: Long,
        remoteDir: String,
        fileName: String,
        client: SynologyFileStationClient
    ) {
        val temp = File(context.cacheDir, "whatsapp-" + System.nanoTime() + ".tmp")
        try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { output -> input.copyTo(output) }
            } ?: throw IOException("Datei-Stream '$fileName' wurde nicht geöffnet.")
            if (copied != size || temp.length() != size) throw IOException("WhatsApp-Datei '$fileName' wurde unvollständig gelesen.")
            diagnosticStep("WhatsApp-Datei '$fileName' in '$remoteDir' hochladen") {
                client.upload(temp, remoteDir, overwrite = false, remoteFileName = fileName)
            }
            if (!client.verifySize(remoteDir, fileName, size)) {
                throw IOException("Größenprüfung für WhatsApp-Datei '$fileName' fehlgeschlagen (erwartet $size Byte).")
            }
        } finally {
            temp.delete()
        }
    }

    private fun rememberSyncedBackup(context: Context, base: String, newest: String) {
        AppSettings.setLastSyncedWhatsAppBackup(context, base, newest)
    }

    private fun scanLocalFiles(context: Context, tree: Uri): LocalTree {
        val filesId = SafTree.findDirectory(context, tree, SafTree.rootId(tree), "files", "WhatsApp-Ordner konnte nicht nach 'files' durchsucht werden.")
            ?: throw IOException("Der lokale WhatsApp-Dateibestand 'files' fehlt.")

        val dirs = linkedSetOf<String>()
        val files = linkedMapOf<String, LocalFile>()
        val visited = hashSetOf<String>()
        fun walk(parentId: String, prefix: String) {
            if (!visited.add(parentId)) throw IOException("Doppelte Ordnerreferenz im WhatsApp-Dateibestand 'files'.")
            for (child in SafTree.children(context, tree, parentId, "WhatsApp-Dateibestand 'files' konnte nicht gelesen werden.")) {
                val name = SafTree.safeName(child.name) ?: throw IOException("Ungültiger Dateiname im WhatsApp-Dateibestand 'files'.")
                val rel = if (prefix.isBlank()) name else "$prefix/$name"
                if (child.isDirectory) {
                    if (!dirs.add(rel)) throw IOException("Doppelter Ordner in 'files': $rel")
                    walk(child.id, rel)
                } else {
                    val size = child.size ?: -1L
                    if (size < 0L) throw IOException("Dateigröße von '$rel' konnte nicht gelesen werden.")
                    if (files.put(rel, LocalFile(SafTree.documentUri(tree, child.id), size)) != null) throw IOException("Doppelte Datei in 'files': $rel")
                }
            }
        }
        walk(filesId, "")
        return LocalTree(dirs, files, emptySet())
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
                if (e is NasException && e.code != null) throw e
                val detail = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                throw NasException("NAS-Ordner '$path' konnte nicht aufgelistet werden: $detail", (e as? NasException)?.retryable ?: false, e)
            }
            entries.forEach { item ->
                if (!item.path.startsWith("$root/")) throw IOException("NAS-Pfad liegt außerhalb des WhatsApp-Zielordners.")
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
            val size = remote.files[path] ?: throw IOException("WhatsApp-Datei '$path' fehlt auf der NAS.")
            if (size != file.size) throw IOException("Größenabweichung bei WhatsApp-Datei '$path'.")
        }
    }

    private fun same(a: LocalTree, b: LocalTree) =
        a.dirs == b.dirs && a.files.mapValues { it.value.size } == b.files.mapValues { it.value.size } && a.backups == b.backups
}

/** WhatsApp schreibt gerade eine Sicherung (siehe [FolderActivity]). */
class WhatsAppBusyException : IOException("WhatsApp schreibt gerade eine Sicherung.")
