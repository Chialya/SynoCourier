package de.dasuku.synocourier.network

import de.dasuku.synocourier.backup.BackupLog
import de.dasuku.synocourier.backup.RunConditions

import android.content.Context
import android.util.Log
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.security.CredentialVault
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.net.URL
import java.net.URLEncoder
import okhttp3.ConnectionPool
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.UUID
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

/**
 * Synology DSM FileStation-Client: API-Erkennung, Login per POST, HTTPS-/Zertifikatsprüfung,
 * dateibasierter Streaming-Upload und anschließende serverseitige Größenkontrolle.
 */
class SynologyFileStationClient(
    private val context: Context,
    private val config: BackupConfig,
    timeoutMs: Int? = null,
    wifiOnly: Boolean = false,
    /** false = Nebenvorgang (Log-Upload): ändert die Anzeige „Verbindungstest“ auf der Startseite nicht. */
    private val recordContact: Boolean = true
) {
    private val deadlineNanos = timeoutMs?.let { System.nanoTime() + it.toLong() * 1_000_000L }
    private val endpoint = URI(config.nasUrl.trim())
    private val host = endpoint.host
    private val port = endpoint.port.takeIf { it > 0 } ?: 443
    private val basePath = endpoint.path.orEmpty().trimEnd('/')
    private val baseApiPath = "$basePath/webapi"
    private val pin = normalizePin(config.certPin)
    private val acceptSelfSignedCertificates = config.acceptSelfSignedCertificates
    private val pinnedTls = createPinnedTls(pin, acceptSelfSignedCertificates)
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(5, 5, java.util.concurrent.TimeUnit.MINUTES))
        .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(120, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(120, java.util.concurrent.TimeUnit.SECONDS)
        .apply {
            if (wifiOnly) {
                addInterceptor { chain ->
                    if (!RunConditions.usesWifi(context)) throw IOException(tr(R.string.keine_wlan_verbindung))
                    chain.proceed(chain.request())
                }
            }
            pinnedTls?.let { sslSocketFactory(it.socketFactory, it.trustManager) }
            if (acceptSelfSignedCertificates) {
                hostnameVerifier(javax.net.ssl.HostnameVerifier { _, _ -> true })
            }
        }
        .build()

    private var authPath = "entry.cgi"
    private var authVersion = 6
    private var uploadPath = "entry.cgi"
    private var uploadVersion = 2
    private var listPath = "entry.cgi"
    private var listVersion = 2
    private var createPath = "entry.cgi"
    private var createVersion = 2
    private var deleteApiPath = "entry.cgi"
    private var deleteVersion = 2
    private var md5Path = "entry.cgi"
    private var md5Version = 0
    private var dirSizePath = "entry.cgi"
    private var dirSizeVersion = 0
    private var downloadPath = "entry.cgi"
    private var downloadVersion = 0
    private var renameApiPath = "entry.cgi"
    private var renameVersion = 0
    private var sessionId: String? = null
    private var sessionRenewed = false
    @Volatile private var loggedHttpProtocol: String? = null
    @Volatile private var directoryListCalls: Long = 0
    @Volatile private var directoryListElapsedMs: Long = 0
    private var apiInformationText: String = ""

    fun apiInformation(): String = apiInformationText

    fun listMetrics(): String = "NAS-Listen: $directoryListCalls Aufrufe/${directoryListElapsedMs}ms"

    fun login() {
        try {
            loginInternal()
            if (recordContact) CredentialVault.recordNasContact(context, true)
        } catch (e: Exception) {
            if (recordContact) CredentialVault.recordNasContact(context, false)
            throw e
        }
    }

    private fun loginInternal() {
        discoverApis()

        val savedSessionId = CredentialVault.loadSessionId(context, config.nasUrl, config.username)
        if (!savedSessionId.isNullOrBlank() && listVersion > 0) {
            sessionId = savedSessionId
            try {
                val probe = get(
                    "$listPath?${form("api" to "SYNO.FileStation.List", "version" to listVersion.toString(), "method" to "list_share")}",
                    renewSession = false
                )
                ensureSuccess(probe, tr(R.string.wiederverwendung_der_dsm_sitzung))
                return
            } catch (e: NasException) {
                if (e.code !in NasErrors.SESSION_LOST) throw e
            }
        }
        authenticate()
    }

    /** Neue Anmeldung mit Benutzername und Passwort; verwirft die bisherige Sitzung. */
    private fun authenticate() {
        sessionId = null
        CredentialVault.clearSessionId(context, config.nasUrl, config.username)
        CredentialVault.clearSessionCookie(context, config.nasUrl, config.username)

        val body = form(
            "api" to "SYNO.API.Auth",
            "version" to authVersion.toString(),
            "method" to "login",
            "account" to config.username,
            "passwd" to config.password,
            "session" to "FileStation",
            "format" to "sid"
        )
        val response = post(authPath, body)
        ensureSuccess(response, tr(R.string.dsm_anmeldung), authApi = true)
        val sid = response.optJSONObject("data")?.optString("sid").orEmpty()
        if (sid.isBlank()) {
            throw NasException(tr(R.string.dsm_hat_keine_session_id_zurueckgegeben), false)
        }

        sessionId = sid
        CredentialVault.saveSessionId(context, config.nasUrl, config.username, sid)
    }

    /** Meldet sich bei abgelaufener Sitzung höchstens einmal je Verbindung neu an und wiederholt [action]. */
    private fun <T> withSessionRenewal(action: () -> T): T = try {
        action()
    } catch (e: NasException) {
        if (e.code !in NasErrors.SESSION_LOST || sessionId.isNullOrBlank() || sessionRenewed) throw e
        sessionRenewed = true
        BackupLog.event(context, "NAS", "Sitzung abgelaufen (${e.code}), einmalige Neuanmeldung")
        try {
            authenticate()
        } catch (error: Exception) {
            if (recordContact) CredentialVault.recordNasContact(context, false)
            throw error
        }
        action()
    }

    fun upload(file: File, remoteDirectory: String, overwrite: Boolean = true, remoteFileName: String = file.name) =
        withSessionRenewal { uploadOnce(file, remoteDirectory, overwrite, remoteFileName) }

    private fun uploadOnce(file: File, remoteDirectory: String, overwrite: Boolean, remoteFileName: String) {
        requireSession()
        if (!file.isFile) throw NasException(tr(R.string.lokale_exportdatei_fehlt, file.name), false)

        val boundary = "----SynoCourier-${UUID.randomUUID().toString().replace("-", "")}"
        val head = (
            textPart(boundary, "path", remoteDirectory) +
            textPart(boundary, "create_parents", "true") +
            textPart(boundary, "overwrite", overwrite.toString()) +
            "--$boundary\r\n" +
            "Content-Disposition: form-data; name=\"file\"; filename=\"$remoteFileName\"\r\n" +
            "Content-Type: application/json; charset=utf-8\r\n\r\n"
        ).toByteArray(StandardCharsets.UTF_8)
        val tail = "\r\n--$boundary--\r\n".toByteArray(StandardCharsets.UTF_8)
        val contentLength = head.size.toLong() + file.length() + tail.size
        val body = object : RequestBody() {
            override fun contentType(): MediaType = "multipart/form-data; boundary=$boundary".toMediaType()
            override fun contentLength(): Long = contentLength
            override fun writeTo(sink: BufferedSink) {
                sink.write(head)
                file.source().use { source -> sink.writeAll(source) }
                sink.write(tail)
            }
        }
        val query = form(
            "api" to "SYNO.FileStation.Upload",
            "version" to uploadVersion.toString(),
            "method" to "upload",
            "_sid" to (sessionId ?: throw NasException(tr(R.string.es_besteht_keine_dsm_sitzung), false))
        )
        val response = executeJson(requestBuilder("$uploadPath?$query").post(body).build(), isUpload = true)
        ensureSuccess(response, tr(R.string.upload_von, file.name), path = remoteDirectory, isFolder = true)
        if (response.optJSONObject("data")?.optBoolean("blSkip", false) == true) {
            throw NasException(tr(R.string.die_nas_hat_den_upload_von_uebersprungen, file.name), false)
        }
    }

    data class RemoteEntry(
        val name: String,
        val path: String,
        val isDirectory: Boolean,
        val size: Long,
        val creationTimeMillis: Long? = null
    )
    data class SearchSummary(val count: Int, val totalSize: Long)

    fun searchSummary(folder: String): SearchSummary {
        requireSession()
        if (dirSizeVersion < 2) throw NasException(tr(R.string.dsm_stellt_syno_filestation_dirsize_nicht), false)
        val started = post(dirSizePath, form(
            "api" to "SYNO.FileStation.DirSize",
            "version" to dirSizeVersion.toString(),
            "method" to "start",
            "path" to JSONArray().put(folder).toString()
        ))
        ensureSuccess(started, tr(R.string.nas_ordnerstatistik_starten), path = folder, isFolder = true)
        val taskId = started.optJSONObject("data")?.optString("taskid").orEmpty()
        if (taskId.isBlank()) throw NasException(tr(R.string.nas_lieferte_keine_dirsize_auftrags_id), false)
        repeat(240) {
            val status = post(dirSizePath, form(
                "api" to "SYNO.FileStation.DirSize",
                "version" to dirSizeVersion.toString(),
                "method" to "status",
                "taskid" to JSONObject.quote(taskId)
            ))
            ensureSuccess(status, tr(R.string.nas_ordnerstatistik_abfragen), path = folder, isFolder = true)
            val data = status.optJSONObject("data")
                ?: throw NasException(tr(R.string.nas_lieferte_keinen_dirsize_status), false)
            if (data.optBoolean("finished", false)) {
                val count = data.optInt("num_file", -1)
                val totalSize = data.optLong("total_size", -1L)
                if (count < 0 || totalSize < 0L) {
                    throw NasException(tr(R.string.nas_lieferte_keine_gueltige_dirsize), false)
                }
                return SearchSummary(count, totalSize)
            }
            Thread.sleep(250)
        }
        throw NasException(tr(R.string.zeitueberschreitung_bei_der_nas), true)
    }

    fun listDirectory(folder: String): List<RemoteEntry> {
        val listStarted = System.nanoTime()
        try {
        requireSession()
        if (listVersion < 2) throw NasException(tr(R.string.dsm_unterstuetzt_keine_dateigroessen_beim), false)
        val output = mutableListOf<RemoteEntry>()
        var offset = 0
        var total = Int.MAX_VALUE
        while (offset < total) {
            val response = post(listPath, form(
                "api" to "SYNO.FileStation.List", "version" to listVersion.toString(),
                "method" to "list", "folder_path" to folder, "offset" to offset.toString(),
                "limit" to "200", "filetype" to "all",
                "additional" to JSONArray().put("size").put("time").toString()
            ), logHttp = false)
            ensureSuccess(response, tr(R.string.ordner_auflisten), path = folder, isFolder = true)
            val data = response.optJSONObject("data") ?: throw NasException(tr(R.string.nas_ordnerdaten_fehlen), false)
            val files = data.optJSONArray("files") ?: throw NasException(tr(R.string.nas_dateiliste_fehlt), false)
            total = data.optInt("total", -1)
            if (total < 0 || (files.length() == 0 && offset < total)) throw NasException(tr(R.string.nas_dateiliste_unvollstaendig), false)
            for (i in 0 until files.length()) {
                val item = files.getJSONObject(i)
                val name = item.optString("name")
                val path = item.optString("path")
                if (name.isBlank() || path.isBlank() || name == "." || name == ".." || name.contains('/') || name.contains('\\')) {
                    throw NasException(tr(R.string.ungueltiger_eintrag_in_der_nas_dateiliste), false)
                }
                val dir = item.optBoolean("isdir", false)
                val additional = item.optJSONObject("additional")
                val size = if (dir) 0L else additional?.takeIf { it.has("size") }?.optLong("size", -1L) ?: -1L
                if (size < 0) throw NasException(tr(R.string.dateigroesse_fehlt, path), false)
                val creationSeconds = additional?.optJSONObject("time")?.optLong("crtime", 0L)?.takeIf { it > 0L }
                output += RemoteEntry(name, path, dir, size, creationSeconds?.times(1000L))
            }
            offset += files.length()
        }
        if (output.size != total) throw NasException(tr(R.string.nas_dateiliste_unvollstaendig), false)
        return output
        } finally {
            directoryListCalls++
            directoryListElapsedMs += (System.nanoTime() - listStarted) / 1_000_000L
        }
    }

    /** Freigegebene Ordner der NAS (oberste Ebene für die Zielordner-Auswahl). */
    fun listShares(): List<RemoteEntry> {
        requireSession()
        return listFolderEntries(tr(R.string.freigaben_auflisten), "list_share", emptyList(), "shares")
    }

    /** Nur Unterordner eines NAS-Ordners, ohne Dateien und Größen (für die Zielordner-Auswahl). */
    fun listSubfolders(folder: String): List<RemoteEntry> {
        requireSession()
        return listFolderEntries(tr(R.string.ordner_auflisten), "list", listOf("folder_path" to folder, "filetype" to "dir"), "files")
    }

    private fun listFolderEntries(
        action: String,
        method: String,
        params: List<Pair<String, String>>,
        arrayName: String
    ): List<RemoteEntry> {
        val output = mutableListOf<RemoteEntry>()
        var offset = 0
        var total = Int.MAX_VALUE
        while (offset < total) {
            val response = post(listPath, form(
                *(listOf(
                    "api" to "SYNO.FileStation.List", "version" to listVersion.toString(),
                    "method" to method, "offset" to offset.toString(), "limit" to "500",
                    "sort_by" to "name"
                ) + params).toTypedArray()
            ), logHttp = false)
            ensureSuccess(response, action, path = params.firstOrNull { it.first == "folder_path" }?.second, isFolder = true)
            val data = response.optJSONObject("data") ?: throw NasException(tr(R.string.nas_ordnerdaten_fehlen), false)
            val items = data.optJSONArray(arrayName) ?: throw NasException(tr(R.string.nas_ordnerliste_fehlt), false)
            total = data.optInt("total", items.length())
            if (items.length() == 0) break
            for (i in 0 until items.length()) {
                val item = items.getJSONObject(i)
                val name = item.optString("name")
                val path = item.optString("path")
                if (name.isBlank() || path.isBlank() || name.startsWith("#") || name.startsWith("@")) continue
                if (method == "list" && !item.optBoolean("isdir", false)) continue
                output += RemoteEntry(name, path, true, 0L)
            }
            offset += items.length()
        }
        return output.sortedBy { it.name.lowercase() }
    }

    fun createFolder(parent: String, name: String) {
        requireSession()
        if (createVersion < 1) throw NasException(tr(R.string.dsm_bietet_keine_filestation_funktion_zum), false)
        val response = post(createPath, form(
            "api" to "SYNO.FileStation.CreateFolder", "version" to createVersion.toString(),
            "method" to "create", "folder_path" to JSONArray().put(parent).toString(),
            "name" to JSONArray().put(name).toString(), "force_parent" to "true"
        ))
        ensureSuccess(response, tr(R.string.ordner_anlegen), path = "$parent/$name", isFolder = true)
    }

    fun renamePath(path: String, newName: String) {
        requireSession()
        if (renameVersion < 1) {
            throw NasException(tr(R.string.dsm_bietet_keine_filestation_funktion_zum_2), false)
        }
        require(path.isNotBlank() && newName.isNotBlank() && !newName.contains('/') && !newName.contains('\\')) {
            tr(R.string.der_nas_umbenennungspfad_ist_ungueltig)
        }
        val response = post(renameApiPath, form(
            "api" to "SYNO.FileStation.Rename",
            "version" to renameVersion.toString(),
            "method" to "rename",
            "path" to JSONArray().put(path).toString(),
            "name" to JSONArray().put(newName).toString()
        ))
        ensureSuccess(response, tr(R.string.umbenennen), path = path)
    }

    fun deletePath(path: String, recursive: Boolean) {
        requireSession()
        if (deleteVersion < 1) throw NasException(tr(R.string.dsm_bietet_keine_filestation_funktion_zum_3), false)
        val start = post(deleteApiPath, form(
            "api" to "SYNO.FileStation.Delete", "version" to deleteVersion.toString(),
            "method" to "start", "path" to JSONArray().put(path).toString(),
            "recursive" to recursive.toString()
        ))
        ensureSuccess(start, tr(R.string.loeschen), path = path)
        val task = start.optJSONObject("data")?.optString("taskid").orEmpty()
        if (task.isBlank()) throw NasException(tr(R.string.nas_lieferte_keine_loeschauftrags_id), false)
        repeat(240) {
            Thread.sleep(500)
            val status = post(deleteApiPath, form(
                "api" to "SYNO.FileStation.Delete", "version" to deleteVersion.toString(),
                "method" to "status", "taskid" to task
            ))
            ensureSuccess(status, tr(R.string.loeschen), path = path)
            if (status.optJSONObject("data")?.optBoolean("finished", false) == true) return
        }
        throw NasException(tr(R.string.zeitueberschreitung_beim_loeschen_von, path), true)
    }

    fun md5(filePath: String): String {
        requireSession()
        if (md5Version < 1) throw NasException(tr(R.string.dsm_stellt_die_filestation_md5_api_nicht), false)

        val started = post(md5Path, form(
            "api" to "SYNO.FileStation.MD5",
            "version" to md5Version.toString(),
            "method" to "start",
            "file_path" to JSONObject.quote(filePath)
        ))
        ensureSuccess(started, tr(R.string.pruefsumme_berechnen), path = filePath)
        val taskId = started.optJSONObject("data")?.let {
            it.optString("taskid").ifBlank { it.optString("task_id") }
        }.orEmpty()
        if (taskId.isBlank()) throw NasException(tr(R.string.die_nas_lieferte_keine_md5_auftrags_id), false)

        // DSM benötigt kurz Zeit, um den MD5-Auftrag anzulegen.
        Thread.sleep(500)
        repeat(120) {
            val status = post(md5Path, form(
                "api" to "SYNO.FileStation.MD5",
                "version" to md5Version.toString(),
                "method" to "status",
                "taskid" to JSONObject.quote(taskId)
            ))
            ensureSuccess(status, tr(R.string.pruefsumme_berechnen), path = filePath)
            val data = status.optJSONObject("data")
                ?: throw NasException(tr(R.string.nas_lieferte_keinen_md5_status), false)
            if (data.optBoolean("finished", false)) {
                val hash = data.optString("md5").lowercase()
                if (!hash.matches(Regex("[0-9a-f]{32}"))) {
                    throw NasException(tr(R.string.nas_lieferte_keine_gueltige_md5_pruefsumme), false)
                }
                return hash
            }
            Thread.sleep(250)
        }
        throw NasException(tr(R.string.zeitueberschreitung_bei_der_md5_berechnung), true)
    }

    fun downloadToFile(remoteFilePath: String, destination: File, expectedSize: Long): Long =
        withSessionRenewal { downloadOnce(remoteFilePath, destination, expectedSize) }

    private fun downloadOnce(remoteFilePath: String, destination: File, expectedSize: Long): Long {
        requireSession()
        if (downloadVersion < 2) {
            throw NasException(tr(R.string.dsm_stellt_die_filestation_download_api_nicht), false)
        }
        val sid = sessionId ?: throw NasException(tr(R.string.es_besteht_keine_dsm_sitzung), false)
        val query = form(
            "api" to "SYNO.FileStation.Download",
            "version" to downloadVersion.toString(),
            "method" to "download",
            "path" to JSONArray().put(remoteFilePath).toString(),
            "mode" to JSONObject.quote("download"),
            "_sid" to sid
        )
        val request = requestBuilder("$downloadPath?$query").get().build()
        BackupLog.networkRequest(context, "GET", request.url.encodedPath)
        try {
            val call = httpClient.newCall(request)
            remainingTimeoutMs()?.let {
                call.timeout().timeout(it.toLong(), java.util.concurrent.TimeUnit.MILLISECONDS)
            }
            call.execute().use { response ->
                val body = response.body
                    ?: throw NasException(tr(R.string.die_nas_lieferte_keinen_dateiinhalt_fuer, remoteFilePath), false)
                val contentType = body.contentType()?.toString().orEmpty()
                if (!response.isSuccessful || contentType.contains("application/json", ignoreCase = true) ||
                    contentType.contains("text/html", ignoreCase = true)
                ) {
                    val responseText = body.string()
                    val json = runCatching { JSONObject(responseText) }.getOrNull()
                    if (json != null) ensureSuccess(json, tr(R.string.herunterladen), path = remoteFilePath)
                    throw NasException(
                        tr(R.string.download_von_fehlgeschlagen_http, remoteFilePath, response.code),
                        response.code >= 500
                    )
                }

                var received = 0L
                body.byteStream().use { input ->
                    FileOutputStream(destination).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            received += count
                        }
                        output.flush()
                        output.fd.sync()
                    }
                }
                if (received != expectedSize || destination.length() != expectedSize) {
                    throw NasException(
                        tr(R.string.download_pruefung_fuer_fehlgeschlagen, remoteFilePath, expectedSize, received),
                        false
                    )
                }
                BackupLog.event(
                    context,
                    "HTTP",
                    "Download vollständig: $remoteFilePath, $received Byte, HTTP ${response.code} ${response.protocol}"
                )
                return received
            }
        } catch (e: NasException) {
            destination.delete()
            BackupLog.failure(context, "DOWNLOAD", e)
            throw e
        } catch (e: SSLException) {
            destination.delete()
            BackupLog.failure(context, "DOWNLOAD/TLS", e)
            throw NasException(tr(R.string.tls_fehler_beim_download, e.message), false, e)
        } catch (e: SocketTimeoutException) {
            destination.delete()
            BackupLog.failure(context, "DOWNLOAD-TIMEOUT", e)
            throw NasException(tr(R.string.zeitueberschreitung_beim_download_von, remoteFilePath), true, e)
        } catch (e: IOException) {
            destination.delete()
            BackupLog.failure(context, "DOWNLOAD/IO", e)
            if (findUnknownHost(e) != null) {
                throw NasException(
                    tr(R.string.dns_aufloesung_fehlgeschlagen_host_konnte, host),
                    true,
                    e
                )
            }
            throw NasException(tr(R.string.download_von_fehlgeschlagen, remoteFilePath, e.message), true, e)
        }
    }


    fun verifySize(remoteDirectory: String, fileName: String, expectedSize: Long): Boolean {
        if (listVersion < 1) return false
        requireSession()
        val path = "$remoteDirectory/$fileName"
        val body = form(
            "api" to "SYNO.FileStation.List",
            "version" to listVersion.toString(),
            "method" to "getinfo",
            "path" to JSONArray().put(path).toString(),
            "additional" to JSONArray().put("size").toString()
        )

        val response = try {
            post(listPath, body)
        } catch (e: NasException) {
            if (e.retryable) throw e
            return false
        }

        if (!response.optBoolean("success", false)) return false
        val first = response.optJSONObject("data")?.optJSONArray("files")?.optJSONObject(0)
        val size = first?.optJSONObject("additional")?.takeIf { it.has("size") }?.optLong("size")
            ?: return false

        if (size != expectedSize) {
            throw NasException(
                tr(R.string.groessenpruefung_fehlgeschlagen_fuer_lokal, fileName, expectedSize, size),
                true
            )
        }
        return true
    }

    fun logoutQuietly() {
        // Die NAS-Sitzung bleibt bestehen; die verschlüsselte SID wird bei Bedarf wiederverwendet.
        sessionId = null
    }

    private fun discoverApis() {
        val query = form(
            "api" to "SYNO.API.Info",
            "version" to "1",
            "method" to "query",
            "query" to "SYNO.API.Auth,SYNO.FileStation.Upload,SYNO.FileStation.List,SYNO.FileStation.CreateFolder,SYNO.FileStation.Delete,SYNO.FileStation.MD5,SYNO.FileStation.DirSize,SYNO.FileStation.Download,SYNO.FileStation.Rename"
        )
        val response = get("$baseApiPath/query.cgi?$query")
        ensureSuccess(response, tr(R.string.abfrage_der_dsm_api))
        val data = response.optJSONObject("data")
            ?: throw NasException(tr(R.string.dsm_lieferte_keine_api_informationen), false)
        apiInformationText = data.toString(2)
        val auth = data.optJSONObject("SYNO.API.Auth")
            ?: throw NasException(tr(R.string.dsm_stellt_syno_api_auth_nicht_bereit), false)
        val upload = data.optJSONObject("SYNO.FileStation.Upload")
            ?: throw NasException(tr(R.string.filestation_upload_api_ist_nicht_verfuegbar), false)
        val list = data.optJSONObject("SYNO.FileStation.List")
        val create = data.optJSONObject("SYNO.FileStation.CreateFolder")
        val delete = data.optJSONObject("SYNO.FileStation.Delete")
        val md5 = data.optJSONObject("SYNO.FileStation.MD5")
        val dirSize = data.optJSONObject("SYNO.FileStation.DirSize")
        val download = data.optJSONObject("SYNO.FileStation.Download")
        val rename = data.optJSONObject("SYNO.FileStation.Rename")

        authPath = normalizeApiPath(auth.optString("path", authPath))
        authVersion = auth.optInt("maxVersion", authVersion).coerceAtMost(6).coerceAtLeast(1)
        uploadPath = normalizeApiPath(upload.optString("path", uploadPath))
        uploadVersion = upload.optInt("maxVersion", uploadVersion).coerceAtMost(2)
        if (uploadVersion < 2) {
            throw NasException(tr(R.string.die_nas_bietet_keine_unterstuetzte), false)
        }

        if (list != null) {
            listPath = normalizeApiPath(list.optString("path", listPath))
            listVersion = list.optInt("maxVersion", listVersion).coerceAtMost(2)
        } else {
            listVersion = 0
        }
        if (create != null) {
            createPath = normalizeApiPath(create.optString("path", createPath))
            createVersion = create.optInt("maxVersion", createVersion).coerceAtMost(2).coerceAtLeast(1)
        } else createVersion = 0
        if (delete != null) {
            deleteApiPath = normalizeApiPath(delete.optString("path", deleteApiPath))
            deleteVersion = delete.optInt("maxVersion", deleteVersion).coerceAtMost(2).coerceAtLeast(1)
        } else deleteVersion = 0

        if (md5 != null) {
            md5Path = normalizeApiPath(md5.optString("path", md5Path))
            md5Version = md5.optInt("maxVersion", 0).coerceAtMost(2)
        } else md5Version = 0

        if (dirSize != null) {
            dirSizePath = normalizeApiPath(dirSize.optString("path", dirSizePath))
            dirSizeVersion = dirSize.optInt("maxVersion", 0).coerceAtMost(2)
        } else dirSizeVersion = 0

        if (download != null) {
            downloadPath = normalizeApiPath(download.optString("path", downloadPath))
            downloadVersion = download.optInt("maxVersion", 0).coerceAtMost(2)
        } else downloadVersion = 0

        if (rename != null) {
            renameApiPath = normalizeApiPath(rename.optString("path", renameApiPath))
            renameVersion = rename.optInt("maxVersion", 0).coerceAtMost(2)
        } else renameVersion = 0
    }

    /** Wirft bei abgelaufener Sitzung, damit [withSessionRenewal] greift; andere Fehler wertet der Aufrufer aus. */
    private fun checkSession(response: JSONObject): JSONObject {
        if (!sessionId.isNullOrBlank() && errorCode(response) in NasErrors.SESSION_LOST) ensureSuccess(response, tr(R.string.nas_anfrage))
        return response
    }

    private fun get(pathAndQuery: String, renewSession: Boolean = true): JSONObject =
        if (renewSession) withSessionRenewal { checkSession(getOnce(pathAndQuery)) } else getOnce(pathAndQuery)

    private fun getOnce(pathAndQuery: String): JSONObject {
        val sid = sessionId
        val authenticatedPath = if (sid.isNullOrBlank()) pathAndQuery
            else "$pathAndQuery${if (pathAndQuery.contains("?")) "&" else "?"}_sid=${encode(sid)}"
        return executeJson(requestBuilder(authenticatedPath).get().build())
    }

    private fun post(pathAndQuery: String, body: String, logHttp: Boolean = true): JSONObject =
        withSessionRenewal { checkSession(postOnce(pathAndQuery, body, logHttp)) }

    private fun postOnce(pathAndQuery: String, body: String, logHttp: Boolean): JSONObject {
        val sid = sessionId
        val authenticatedBody = if (sid.isNullOrBlank()) body else "$body&${form("_sid" to sid)}"
        return executeJson(
            requestBuilder(pathAndQuery)
                .post(authenticatedBody.toRequestBody(FORM_MEDIA_TYPE))
                .build(),
            logHttp = logHttp
        )
    }

    private fun requestBuilder(pathAndQuery: String): Request.Builder {
        val normalized = pathAndQuery.trimStart('/')
        val full = if (normalized.startsWith("webapi/")) normalized else "webapi/$normalized"
        val url = URL("https", host, port, "$basePath/$full")
        return Request.Builder().url(url)
    }

    /**
     * Ein gemeinsamer OkHttpClient hält HTTPS-Verbindungen im Pool.
     * Vollständig gelesene Antworten können dadurch dieselbe TLS-Verbindung
     * für die nächste FileStation-Anfrage wiederverwenden.
     */
    private fun executeJson(
        request: Request,
        isUpload: Boolean = false,
        logHttp: Boolean = true
    ): JSONObject {
        val requestStarted = System.nanoTime()
        if (logHttp) BackupLog.networkRequest(context, request.method, request.url.encodedPath)
        val call = httpClient.newCall(request)
        remainingTimeoutMs()?.let { call.timeout().timeout(it.toLong(), java.util.concurrent.TimeUnit.MILLISECONDS) }
        try {
            call.execute().use { response ->
                val protocol = response.protocol.toString()
                if (loggedHttpProtocol != protocol) {
                    Log.i("SynologyFileStation", "Ausgehandeltes HTTP-Protokoll: $protocol")
                    loggedHttpProtocol = protocol
                }
                val result = readJson(response, logHttp)
                if (logHttp) BackupLog.event(context, "HTTP", "Antwort vollständig verarbeitet: ${response.code} $protocol, ${(System.nanoTime() - requestStarted) / 1_000_000L} ms")
                return result
            }
        } catch (e: NasException) {
            BackupLog.failure(context, "HTTP/NAS", e)
            throw e
        } catch (e: SSLException) {
            BackupLog.failure(context, "TLS", e)
            throw NasException(tr(R.string.tls_fehler, e.message), false, e)
        } catch (e: SocketTimeoutException) {
            BackupLog.failure(context, "HTTP-TIMEOUT", e)
            val message = if (isUpload) {
                tr(R.string.zeitueberschreitung_beim_upload_die_nas_hat)
            } else {
                tr(R.string.zeitueberschreitung_die_nas_hat_nicht)
            }
            throw NasException(message, true, e)
        } catch (e: IOException) {
            BackupLog.failure(context, "HTTP/IO", e)
            if (findUnknownHost(e) != null) {
                throw NasException(
                    tr(R.string.dns_aufloesung_fehlgeschlagen_host_konnte, host),
                    true,
                    e
                )
            }
            throw NasException(if (isUpload) tr(R.string.netzwerkfehler_beim_upload, e.message) else tr(R.string.nas_nicht_erreichbar, e.message), true, e)
        }
    }

    private fun readJson(response: Response, logResponse: Boolean = true): JSONObject {
        val status = response.code
        val text = response.body?.byteStream()?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                output.write(buffer, 0, count)
                if (output.size() > MAX_RESPONSE_BYTES) {
                    throw IOException(tr(R.string.die_antwort_der_nas_ist_unerwartet_gross))
                }
            }
            output.toString(StandardCharsets.UTF_8.name())
        }.orEmpty()

        if (logResponse) BackupLog.serverResponse(context, status, response.protocol.toString(), 0L, text)
        if (status !in 200..299) throw NasException(tr(R.string.http_status_von_der_nas, status), status >= 500)
        return try {
            JSONObject(text)
        } catch (e: Exception) {
            throw NasException(tr(R.string.die_nas_lieferte_keine_gueltige_json_antwort), false, e)
        }
    }

    private fun findUnknownHost(error: Throwable): UnknownHostException? {
        var current: Throwable? = error
        repeat(12) {
            if (current is UnknownHostException) return current
            current = current?.cause
        }
        return null
    }

    private fun remainingTimeoutMs(): Int? {
        val deadline = deadlineNanos ?: return null
        val remainingNanos = deadline - System.nanoTime()
        if (remainingNanos <= 0L) {
            throw SocketTimeoutException(tr(R.string.zeitueberschreitung_beim_verbindungstest))
        }
        return ((remainingNanos + 999_999L) / 1_000_000L)
            .coerceIn(1L, Int.MAX_VALUE.toLong())
            .toInt()
    }


    /** Fehlercode der Antwort oder null bei Erfolg. */
    private fun errorCode(response: JSONObject): Int? =
        if (response.optBoolean("success", false)) null else response.optJSONObject("error")?.optInt("code", -1) ?: -1

    private fun ensureSuccess(
        response: JSONObject,
        operation: String,
        authApi: Boolean = false,
        path: String? = null,
        isFolder: Boolean = false
    ) {
        var code = errorCode(response) ?: return
        var place = path
        if (!authApi && NasErrors.hasDetails(code)) {
            // Der eigentliche Grund (z. B. keine Berechtigung) steht in der Detailliste.
            val detail = response.optJSONObject("error")?.optJSONArray("errors")?.optJSONObject(0)
            val detailCode = detail?.optInt("code", -1) ?: -1
            if (detailCode > 0) {
                code = detailCode
                place = detail?.optString("path").orEmpty().ifBlank { path }
            }
        }
        val message = if (authApi && code !in NasErrors.SESSION_LOST) {
            NasErrors.loginMessage(code)
        } else {
            NasErrors.fileMessage(code, operation, place, isFolder, isTarget = place != null && isTargetPath(place))
        }
        throw NasException(message, NasErrors.isRetryable(code, authApi), code = code)
    }

    private fun isTargetPath(path: String): Boolean =
        path.trimEnd('/') == config.targetPath.trim().trimEnd('/')

    private fun requireSession() {
        if (sessionId.isNullOrBlank()) throw NasException(tr(R.string.es_besteht_keine_dsm_sitzung), false)
    }

    private fun normalizeApiPath(path: String): String =
        path.trim().trimStart('/').removePrefix("webapi/").ifBlank { "entry.cgi" }

    private fun form(vararg fields: Pair<String, String>): String =
        fields.joinToString("&") { (key, value) -> encode(key) + "=" + encode(value) }

    private fun textPart(boundary: String, name: String, value: String): String =
        "--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n"

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private data class PinnedTls(val socketFactory: SSLSocketFactory, val trustManager: X509TrustManager)

    companion object {
        private val FORM_MEDIA_TYPE = "application/x-www-form-urlencoded; charset=UTF-8".toMediaType()
        private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024

        fun normalizePin(input: String): String? {
            val normalized = input.replace(":", "").replace(" ", "").trim().lowercase()
            if (normalized.isEmpty()) return null
            return normalized.takeIf { it.length == 64 && it.all { char -> char.digitToIntOrNull(16) != null } }
        }

        private fun createPinnedTls(pin: String?, allowSelfSigned: Boolean): PinnedTls? {
            if (pin == null) return null
            return try {
                val expected = ByteArray(pin.length / 2) { index ->
                    pin.substring(index * 2, index * 2 + 2).toInt(16).toByte()
                }
                val systemTrustManager = if (allowSelfSigned) null else defaultTrustManager()
                val pinnedTrustManager = PinnedTrustManager(expected, systemTrustManager)
                val context = SSLContext.getInstance("TLS")
                context.init(null, arrayOf<TrustManager>(pinnedTrustManager), null)
                PinnedTls(context.socketFactory, pinnedTrustManager)
            } catch (e: GeneralSecurityException) {
                throw IllegalArgumentException(tr(R.string.nas_zertifikat_pinning_konnte_nicht), e)
            }
        }

        private fun defaultTrustManager(): X509TrustManager {
            val factory = javax.net.ssl.TrustManagerFactory.getInstance(
                javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm()
            )
            factory.init(null as java.security.KeyStore?)
            return factory.trustManagers.filterIsInstance<X509TrustManager>().firstOrNull()
                ?: throw GeneralSecurityException(tr(R.string.android_system_zertifikatspruefung_ist_nicht))
        }
    }

    private class PinnedTrustManager(
        private val expected: ByteArray,
        private val systemTrustManager: X509TrustManager?
    ) : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            throw CertificateException(tr(R.string.clientzertifikate_werden_nicht_unterstuetzt))
        }

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            val certificates = chain?.takeIf { it.isNotEmpty() }
                ?: throw CertificateException(tr(R.string.die_nas_hat_kein_serverzertifikat_geliefert))
            if (systemTrustManager != null) {
                systemTrustManager.checkServerTrusted(certificates, authType ?: throw CertificateException(tr(R.string.tls_authentifizierungstyp_fehlt)))
            }
            try {
                val actual = MessageDigest.getInstance("SHA-256").digest(certificates[0].encoded)
                if (!MessageDigest.isEqual(expected, actual)) {
                    throw CertificateException(tr(R.string.der_nas_zertifikat_fingerprint_stimmt_nicht))
                }
            } catch (e: GeneralSecurityException) {
                throw CertificateException(tr(R.string.das_nas_zertifikat_konnte_nicht_geprueft), e)
            }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }
}