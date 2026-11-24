package de.dasuku.nasbackuptest.network

import de.dasuku.nasbackuptest.model.BackupConfig
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

class SynologyFileStationClient(private val config: BackupConfig) {
    private val baseUrl = config.nasUrl.trimEnd('/')
    private var sessionId: String? = null
    private var authPath = "auth.cgi"
    private var uploadPath = "entry.cgi"
    private var authVersion = 7
    private var uploadVersion = 2

    fun login() {
        val apiInfo = queryApiInfo()
        val authInfo = apiInfo.optJSONObject("SYNO.API.Auth")
        val uploadInfo = apiInfo.optJSONObject("SYNO.FileStation.Upload")

        authPath = authInfo?.optString("path")?.takeIf { it.isNotBlank() } ?: "auth.cgi"
        uploadPath = uploadInfo?.optString("path")?.takeIf { it.isNotBlank() } ?: "entry.cgi"
        authVersion = (authInfo?.optInt("maxVersion", 7) ?: 7).coerceAtLeast(1)
        uploadVersion = minOf(2, uploadInfo?.optInt("maxVersion", 2) ?: 2)
        check(uploadVersion >= 2) { "Die NAS bietet keine unterstützte FileStation-Upload-API Version 2." }

        val url = apiUrl(authPath) + "?" + query(
            "api" to "SYNO.API.Auth",
            "version" to authVersion.toString(),
            "method" to "login",
            "account" to config.username,
            "passwd" to config.password,
            "session" to "FileStation",
            "format" to "sid"
        )
        val response = getJson(url)
        ensureSuccess(response, "DSM-Anmeldung")
        sessionId = response.optJSONObject("data")?.optString("sid")
            ?.takeIf { it.isNotBlank() }
            ?: throw IOException("DSM hat keine Session-ID zurückgegeben.")
    }

    fun upload(folder: String, fileName: String, content: ByteArray) {
        val sid = sessionId ?: throw IllegalStateException("Nicht bei DSM angemeldet.")
        val boundary = "NasBackupBoundary" + UUID.randomUUID().toString().replace("-", "")
        // Der _sid-Wert steht absichtlich in der URL-Query und nicht nur im Multipart-Body.
        val url = apiUrl(uploadPath) + "?" + query("_sid" to sid)

        val body = ByteArrayOutputStream()
        writeTextPart(body, boundary, "api", "SYNO.FileStation.Upload")
        writeTextPart(body, boundary, "version", uploadVersion.toString())
        writeTextPart(body, boundary, "method", "upload")
        writeTextPart(body, boundary, "path", folder)
        writeTextPart(body, boundary, "create_parents", "true")
        writeTextPart(body, boundary, "overwrite", "true")

        body.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
        body.write(
            "Content-Disposition: form-data; name=\"file\"; filename=\"$fileName\"\r\n".toByteArray(Charsets.UTF_8)
        )
        body.write("Content-Type: application/json; charset=utf-8\r\n\r\n".toByteArray(Charsets.UTF_8))
        body.write(content)
        body.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
        val requestBody = body.toByteArray()

        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20_000
            connection.readTimeout = 120_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            connection.setFixedLengthStreamingMode(requestBody.size)
            connection.outputStream.use { it.write(requestBody) }

            val responseText = readResponse(connection)
            if (responseText.isNotBlank()) {
                ensureSuccess(JSONObject(responseText), "Upload von $fileName")
            } else if (connection.responseCode !in 200..299) {
                throw IOException("Upload von $fileName fehlgeschlagen: HTTP \${connection.responseCode}.")
            }
        } finally {
            connection.disconnect()
        }
    }

    fun logout() {
        val sid = sessionId ?: return
        sessionId = null
        try {
            val url = apiUrl(authPath) + "?" + query(
                "api" to "SYNO.API.Auth",
                "version" to authVersion.toString(),
                "method" to "logout",
                "session" to "FileStation",
                "_sid" to sid
            )
            getJson(url)
        } catch (_: Exception) {
            // Logout-Fehler ändern nicht den Status bereits bestätigter Uploads.
        }
    }

    private fun queryApiInfo(): JSONObject {
        val url = apiUrl("query.cgi") + "?" + query(
            "api" to "SYNO.API.Info",
            "version" to "1",
            "method" to "query",
            "query" to "SYNO.API.Auth,SYNO.FileStation.Upload"
        )
        val response = getJson(url)
        ensureSuccess(response, "Abfrage der DSM-API")
        return response.optJSONObject("data")
            ?: throw IOException("DSM lieferte keine API-Informationen.")
    }

    private fun apiUrl(path: String): String {
        val clean = path.trimStart('/')
        return if (clean.startsWith("webapi/")) "$baseUrl/$clean" else "$baseUrl/webapi/$clean"
    }

    private fun query(vararg values: Pair<String, String>): String =
        values.joinToString("&") { (key, value) -> encode(key) + "=" + encode(value) }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun getJson(url: String): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 20_000
            connection.readTimeout = 60_000
            val text = readResponse(connection)
            if (connection.responseCode !in 200..299) {
                throw IOException("DSM-API antwortet mit HTTP \${connection.responseCode}: $text")
            }
            return JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }

    private fun readResponse(connection: HttpURLConnection): String {
        val stream = (if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream)
            ?: return ""
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun ensureSuccess(response: JSONObject, operation: String) {
        if (!response.optBoolean("success", false)) {
            val code = response.optJSONObject("error")?.optInt("code", -1) ?: -1
            throw IOException("$operation fehlgeschlagen (DSM-Fehlercode $code).")
        }
    }

    private fun writeTextPart(
        output: ByteArrayOutputStream,
        boundary: String,
        name: String,
        value: String
    ) {
        output.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
        output.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n".toByteArray(Charsets.UTF_8))
        output.write(value.toByteArray(Charsets.UTF_8))
        output.write("\r\n".toByteArray(Charsets.UTF_8))
    }
}
