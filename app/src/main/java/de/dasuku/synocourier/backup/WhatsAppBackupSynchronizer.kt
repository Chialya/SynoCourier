package de.dasuku.synocourier.backup

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import de.dasuku.synocourier.R
import de.dasuku.synocourier.backup.WhatsAppSyncPlan.Stamp
import de.dasuku.synocourier.network.NasException
import de.dasuku.synocourier.network.SynologyFileStationClient
import de.dasuku.synocourier.settings.AppSettings
import de.dasuku.synocourier.tr
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Sichert den kompletten Ordner `Android/media/com.whatsapp/WhatsApp` mit allen Unterordnern nach
 * `WhatsAppBackups/WhatsApp` auf dem NAS. Regeln in [WhatsAppSyncPlan].
 */
object WhatsAppBackupSynchronizer {
    private const val TAG = "WhatsAppBackup"
    private const val DATABASES = "Databases"

    private class LocalFile(val id: String, val parentId: String, val stamp: Stamp)
    private class LocalTree(val dirs: Set<String>, val files: Map<String, LocalFile>)
    private class RemoteTree(val dirs: Set<String>, val files: Map<String, Long>)

    fun sync(
        context: Context,
        client: SynologyFileStationClient,
        base: String,
        /** Nachlauf nach 5 Minuten: kürzere Ruhezeit, siehe [FolderActivity]. */
        isFollowUp: Boolean = false,
        onProgress: (Float?, String) -> Unit = { _, _ -> }
    ): String = Run(context.applicationContext, client, base, isFollowUp, onProgress).sync()

    private class Run(
        private val app: Context,
        private val client: SynologyFileStationClient,
        private val base: String,
        private val isFollowUp: Boolean,
        private val onProgress: (Float?, String) -> Unit
    ) {
        private val remoteRoot = "$base/${WhatsAppSyncPlan.REMOTE_ROOT}"
        private val target = "$remoteRoot/${WhatsAppSyncPlan.FOLDER}"
        private lateinit var tree: Uri
        private val savedFiles = hashMapOf<String, Stamp>()
        private var missingSince: Map<String, Long> = emptyMap()

        fun sync(): String {
            log("WhatsApp-Sicherung gestartet")
            tree = openSource()
            val local = step("Ordner WhatsApp auf dem Handy einlesen") { scanLocal() }
            log("Handy: ${local.dirs.size} Ordner, ${local.files.size} Dateien, ${local.files.values.sumOf { it.stamp.size }} Byte")
            // Leerer Ordner oder noch keine Chat-Sicherung (z. B. frisch installiert): NAS-Stand nicht anfassen.
            if (local.files.keys.none(WhatsAppSyncPlan::isMainDatabase)) {
                throw NasException(tr(R.string.whatsapp_keine_chat_sicherung), false)
            }
            throwIfWriting(local.files.filterKeys(WhatsAppSyncPlan::isDatabase).values.map { it.stamp })

            ensureFolder(base, WhatsAppSyncPlan.REMOTE_ROOT)
            ensureFolder(remoteRoot, WhatsAppSyncPlan.FOLDER)
            var remote = step("NAS-Ordner '$target' einlesen") { scanRemote() }
            log("NAS: ${remote.dirs.size} Ordner, ${remote.files.size} Dateien")
            val state = readState(AppSettings.whatsappSyncState(app, base))

            val setAside = !WhatsAppSyncPlan.sameHistory(local.files.mapValues { it.value.stamp.size }, remote.files)
            if (setAside) {
                val name = WhatsAppSyncPlan.PREVIOUS_PREFIX + SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.ROOT).format(Date())
                step("Anderer Chatverlauf auf dem Handy – bisherigen NAS-Stand als '$name' behalten") { client.renamePath(target, name) }
                ensureFolder(remoteRoot, WhatsAppSyncPlan.FOLDER)
                remote = RemoteTree(emptySet(), emptyMap())
            } else {
                savedFiles += state.files
                missingSince = state.missingSince
            }

            try {
                return transfer(local, remote, setAside)
            } finally {
                // Auch nach einem Abbruch: Bereits Übertragenes wird beim nächsten Lauf nicht wiederholt.
                AppSettings.setWhatsAppSyncState(app, base, writeState(WhatsAppSyncPlan.State(savedFiles, missingSince)))
            }
        }

        private fun transfer(local: LocalTree, remote: RemoteTree, setAside: Boolean): String {
            (local.files.keys.firstOrNull { it in remote.dirs } ?: local.dirs.firstOrNull { it in remote.files })?.let {
                throw NasException(tr(R.string.whatsapp_datei_und_ordner_vertauscht, it), false)
            }
            local.dirs.filter { it !in remote.dirs }.sortedBy { dir -> dir.count { it == '/' } }.forEach { dir ->
                step("NAS-Ordner '$dir' anlegen") { client.createFolder(remotePath(parentOf(dir)), dir.substringAfterLast('/')) }
            }

            val uploads = WhatsAppSyncPlan.uploadOrder(local.files.filter { (path, file) ->
                WhatsAppSyncPlan.needsUpload(path, file.stamp, remote.files[path], savedFiles[path])
            }.keys)
            local.files.forEach { (path, file) -> if (path !in uploads) savedFiles[path] = file.stamp }
            log("${uploads.size} Dateien neu oder geändert")

            val (databases, others) = uploads.partition(WhatsAppSyncPlan::isDatabase)
            var uploaded = 0
            var skipped = 0
            fun uploadAll(paths: List<String>) = paths.forEach { path ->
                progress((uploaded + skipped).toFloat() / uploads.size, tr(R.string.whatsapp_datei_von, path, uploaded + skipped + 1, uploads.size))
                if (upload(path, local.files.getValue(path), remote)) uploaded++ else skipped++
            }

            uploadAll(databases)
            // Hat WhatsApp währenddessen neu gesichert, passt der übertragene Chat-Stand nicht zusammen: Nachlauf.
            val before = local.files.filterKeys(WhatsAppSyncPlan::isDatabase).mapValues { it.value.stamp }
            if (scanDatabases() != before) {
                log("Chat-Sicherung hat sich während der Übertragung geändert")
                throw WhatsAppBusyException()
            }
            uploadAll(others)

            val removed = removeDeleted(remote)
            if (skipped > 0) log("$skipped Dateien während der Übertragung gelöscht oder geändert; folgen beim nächsten Backup")
            return when {
                setAside -> tr(R.string.whatsapp_neuer_verlauf_gesichert, uploaded)
                uploaded == 0 && removed == 0 -> tr(R.string.unveraendert, "WhatsApp")
                else -> tr(R.string.whatsapp_gesichert, uploaded, removed)
            }
        }

        /** Löscht nach erneuter Prüfung auf dem Handy, was dort fehlt und fällig ist. Rückgabe: Anzahl Dateien. */
        private fun removeDeleted(remote: RemoteTree): Int {
            val now = System.currentTimeMillis()
            val local = step("Ordner WhatsApp vor dem Aufräumen erneut einlesen") { scanLocal() }
            // Ohne Chat-Sicherung wurde der Ordner gerade geleert (z. B. Deinstallation): nichts löschen.
            if (local.files.keys.none(WhatsAppSyncPlan::isMainDatabase)) throw NasException(tr(R.string.whatsapp_keine_chat_sicherung), false)
            val plan = WhatsAppSyncPlan.deletions(local.files.keys, remote.files.keys, missingSince, now)
            missingSince = plan.missingSince
            log("Auf dem Handy gelöscht: ${plan.missingSince.size} Dateien vorgemerkt, ${plan.due.size} fällig")
            plan.due.forEach { path ->
                step("Auf dem Handy gelöschte Datei '$path' vom NAS entfernen") { client.deletePath(remotePath(path), false) }
                missingSince = missingSince - path
            }
            savedFiles.keys.retainAll(local.files.keys)

            // Reste unterbrochener Übertragungen: Das Original ist jetzt wieder vollständig oder auf dem Handy gelöscht.
            val leftovers = remote.files.keys.filter { WhatsAppSyncPlan.isTemporary(it) && it !in removedTemporaries }
            leftovers.forEach { path -> step("Rest '$path' vom NAS entfernen") { client.deletePath(remotePath(path), false) } }

            val remaining = remote.files.keys - plan.due.toSet() - leftovers.toSet()
            remote.dirs.filter { dir -> dir !in local.dirs && remaining.none { it.startsWith("$dir/") } }
                .sortedByDescending { dir -> dir.count { it == '/' } }
                .forEach { dir -> step("Leeren NAS-Ordner '$dir' entfernen") { client.deletePath(remotePath(dir), true) } }
            return plan.due.size
        }

        private val removedTemporaries = hashSetOf<String>()

        /** Überträgt eine Datei; false, wenn sie auf dem Handy inzwischen gelöscht oder geändert wurde. */
        private fun upload(path: String, file: LocalFile, remote: RemoteTree): Boolean {
            val temp = File(app.cacheDir, "whatsapp-" + System.nanoTime() + ".tmp")
            try {
                val copied = try {
                    app.contentResolver.openInputStream(SafTree.documentUri(tree, file.id))?.use { input ->
                        FileOutputStream(temp).use { output -> input.copyTo(output) }
                    } ?: throw IOException(tr(R.string.datei_stream_wurde_nicht_geoeffnet_2, path))
                } catch (e: Exception) {
                    if (changedMeanwhile(path, file)) return skippedOrBusy(path)
                    throw NasException(tr(R.string.synchronisierung_fehlgeschlagen, "WhatsApp", path, e.message.orEmpty()), false, e)
                }
                if (copied != file.stamp.size || temp.length() != file.stamp.size) {
                    if (changedMeanwhile(path, file)) return skippedOrBusy(path)
                    throw IOException(tr(R.string.datei_wurde_unvollstaendig_gelesen_2, "WhatsApp", path))
                }
                step("Datei '$path' übertragen (${file.stamp.size} Byte)") { store(path, temp, remote) }
                savedFiles[path] = file.stamp
                return true
            } finally {
                temp.delete()
            }
        }

        private fun skippedOrBusy(path: String): Boolean {
            log("Datei '$path' wurde auf dem Handy gerade gelöscht oder geändert")
            if (WhatsAppSyncPlan.isDatabase(path)) throw WhatsAppBusyException()
            return false
        }

        private fun changedMeanwhile(path: String, file: LocalFile): Boolean {
            val current = SafTree.children(app, tree, file.parentId, tr(R.string.ordner_konnte_nicht_aufgelistet_werden, "WhatsApp"))
                .firstOrNull { it.name == path.substringAfterLast('/') }
            return current == null || Stamp(current.size ?: -1L, current.lastModified) != file.stamp
        }

        /** Neue Datei direkt; eine vorhandene wird erst ersetzt, wenn die neue vollständig auf dem NAS liegt. */
        private fun store(path: String, source: File, remote: RemoteTree) {
            val directory = remotePath(parentOf(path))
            val name = path.substringAfterLast('/')
            val replace = path in remote.files
            val uploadName = if (replace) name + WhatsAppSyncPlan.NEW_SUFFIX else name
            client.upload(source, directory, overwrite = true, remoteFileName = uploadName)
            if (!client.verifySize(directory, uploadName, source.length())) {
                throw IOException(tr(R.string.groessenpruefung_fuer_datei_fehlgeschlagen, "WhatsApp", path, source.length()))
            }
            if (!replace) return
            val old = path + WhatsAppSyncPlan.OLD_SUFFIX
            if (old in remote.files) client.deletePath(remotePath(old), false)
            client.renamePath(remotePath(path), name + WhatsAppSyncPlan.OLD_SUFFIX)
            client.renamePath("$directory/$uploadName", name)
            client.deletePath(remotePath(old), false)
            removedTemporaries += listOf(old, path + WhatsAppSyncPlan.NEW_SUFFIX)
        }

        private fun openSource(): Uri {
            val uri = AppSettings.whatsappFolderUri(app)?.let(Uri::parse)
                ?: throw IOException(tr(R.string.ordner_ist_nicht_ausgewaehlt, "WhatsApp"))
            if (!WhatsAppSyncPlan.isValidSource(AppSettings.whatsappFolderDisplay(app).orEmpty())) {
                throw NasException(tr(R.string.der_ausgewaehlte_ordner_heisst_nicht_backups, WhatsAppSyncPlan.SOURCE_PATH), false)
            }
            if (!SafTree.hasPersistedPermission(app, uri, write = false)) {
                throw IOException(tr(R.string.zugriffsrecht_auf_den_ordner_fehlt, "WhatsApp"))
            }
            if (DocumentFile.fromTreeUri(app, uri)?.isDirectory != true) {
                throw NasException(tr(R.string.ordner_kann_nicht_geoeffnet_werden, "WhatsApp"), false)
            }
            return uri
        }

        private fun throwIfWriting(stamps: List<Stamp>) {
            val window = if (isFollowUp) FolderActivity.FOLLOW_UP_WINDOW_MS else FolderActivity.BUSY_WINDOW_MS
            if (FolderActivity.changedWithin(stamps.map { it.modified }, System.currentTimeMillis(), window)) {
                log("Chat-Sicherung gerade erst geändert – WhatsApp schreibt vermutlich noch.")
                throw WhatsAppBusyException()
            }
        }

        private fun ensureFolder(parent: String, name: String) {
            val entry = step("NAS-Ordner '$parent' auflisten") { client.listDirectory(parent) }.firstOrNull { it.name == name }
            if (entry == null) step("NAS-Ordner '$parent/$name' anlegen") { client.createFolder(parent, name) }
            else if (!entry.isDirectory) throw NasException(tr(R.string.ziel_existiert_auf_dem_nas_als_datei_statt, "WhatsApp", "$parent/$name"), false)
        }

        private fun scanDatabases(): Map<String, Stamp> {
            val id = SafTree.findDirectory(app, tree, SafTree.rootId(tree), DATABASES, tr(R.string.ordner_konnte_nicht_aufgelistet_werden, "WhatsApp"))
                ?: return emptyMap()
            return scanLocal(id, DATABASES).files.mapValues { it.value.stamp }
        }

        private fun scanLocal(startId: String = SafTree.rootId(tree), startPath: String = ""): LocalTree {
            val dirs = linkedSetOf<String>()
            val files = linkedMapOf<String, LocalFile>()
            fun walk(parentId: String, prefix: String) {
                RunCoordinator.throwIfBackupCancelled()
                for (child in SafTree.children(app, tree, parentId, tr(R.string.ordner_konnte_nicht_aufgelistet_werden, "WhatsApp"))) {
                    val name = SafTree.safeName(child.name) ?: throw IOException(tr(R.string.whatsapp_ungueltiger_name, prefix))
                    val path = if (prefix.isEmpty()) name else "$prefix/$name"
                    if (child.isDirectory) {
                        dirs += path
                        walk(child.id, path)
                    } else {
                        val size = child.size ?: throw IOException(tr(R.string.dateigroesse_von_konnte_nicht_gelesen_werden, path))
                        files[path] = LocalFile(child.id, parentId, Stamp(size, child.lastModified))
                    }
                }
            }
            walk(startId, startPath)
            return LocalTree(dirs, files)
        }

        private fun scanRemote(): RemoteTree {
            val dirs = linkedSetOf<String>()
            val files = linkedMapOf<String, Long>()
            fun walk(path: String, prefix: String) {
                RunCoordinator.throwIfBackupCancelled()
                for (entry in client.listDirectory(path)) {
                    val relative = if (prefix.isEmpty()) entry.name else "$prefix/${entry.name}"
                    if (entry.isDirectory) {
                        dirs += relative
                        walk("$path/${entry.name}", relative)
                    } else files[relative] = entry.size
                }
            }
            walk(target, "")
            return RemoteTree(dirs, files)
        }

        private fun remotePath(relative: String) = if (relative.isEmpty()) target else "$target/$relative"

        private fun parentOf(path: String) = path.substringBeforeLast('/', "")

        private fun progress(fraction: Float?, detail: String) {
            RunCoordinator.throwIfBackupCancelled()
            onProgress(fraction, detail)
        }

        private fun log(line: String) {
            Log.i(TAG, line)
            BackupLog.event(app, "WHATSAPP", line)
        }

        private inline fun <T> step(label: String, action: () -> T): T {
            RunCoordinator.throwIfBackupCancelled()
            val started = System.nanoTime()
            try {
                return action().also { log("$label abgeschlossen in ${(System.nanoTime() - started) / 1_000_000L} ms") }
            } catch (e: RunCoordinator.CancelledException) {
                throw e
            } catch (e: Exception) {
                val detail = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                log("$label nach ${(System.nanoTime() - started) / 1_000_000L} ms fehlgeschlagen: $detail")
                // Mit DSM-Fehlercode ist die Meldung bereits verständlich; der Schritt steht im Protokoll.
                if (e is NasException && e.code != null) throw NasException("WhatsApp: ${e.message}", e.retryable, e, e.code)
                throw NasException(tr(R.string.synchronisierung_fehlgeschlagen, "WhatsApp", label, detail), (e as? NasException)?.retryable ?: false, e)
            }
        }
    }

    private fun readState(raw: String?): WhatsAppSyncPlan.State = runCatching {
        val json = JSONObject(raw ?: return WhatsAppSyncPlan.State())
        val files = json.getJSONObject("files")
        val missing = json.getJSONObject("missing")
        WhatsAppSyncPlan.State(
            files.keys().asSequence().associateWith { path ->
                files.getJSONArray(path).let { Stamp(it.getLong(0), if (it.isNull(1)) null else it.getLong(1)) }
            },
            missing.keys().asSequence().associateWith { missing.getLong(it) }
        )
    }.getOrDefault(WhatsAppSyncPlan.State())

    private fun writeState(state: WhatsAppSyncPlan.State): String {
        val files = JSONObject()
        state.files.forEach { (path, stamp) -> files.put(path, JSONArray().put(stamp.size).put(stamp.modified ?: JSONObject.NULL)) }
        val missing = JSONObject()
        state.missingSince.forEach { (path, since) -> missing.put(path, since) }
        return JSONObject().put("files", files).put("missing", missing).toString()
    }
}

/** WhatsApp schreibt gerade eine Sicherung (siehe [FolderActivity]). */
class WhatsAppBusyException : IOException(tr(R.string.schreibt_gerade_eine_sicherung, "WhatsApp"))
