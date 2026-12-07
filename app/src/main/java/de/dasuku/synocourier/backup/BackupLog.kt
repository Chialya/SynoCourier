package de.dasuku.synocourier.backup

import android.content.Context
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Kurzlebiges Protokoll ausschließlich für den aktuellen/letzten Backup-Lauf. */
object BackupLog {
    private const val PREFS = "backup_diagnostic_log"
    private const val KEY_TEXT = "entries"
    private const val KEY_STARTED = "started_at"
    @Volatile private var startedNanos: Long = 0L
    @Volatile private var lastEventNanos: Long = 0L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun begin(context: Context, label: String = "Neuer Backup-Vorgang gestartet") {
        startedNanos = System.nanoTime()
        lastEventNanos = startedNanos
        prefs(context).edit().clear()
            .putLong(KEY_STARTED, System.currentTimeMillis())
            .putString(KEY_TEXT, "")
            .commit()
        event(context, "START", label)
    }

    fun event(context: Context, category: String, message: String) {
        val now = System.nanoTime()
        val start = startedNanos.takeIf { it > 0L } ?: now
        val previous = lastEventNanos.takeIf { it > 0L } ?: start
        lastEventNanos = now
        val clock = SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(Date())
        val elapsed = (now - start) / 1_000_000L
        val delta = (now - previous) / 1_000_000L
        append(context, "[$clock] +${elapsed} ms (Δ ${delta} ms) [$category] $message")
    }

    fun step(context: Context, label: String, startedNanos: Long, detail: String = "") {
        val duration = (System.nanoTime() - startedNanos) / 1_000_000L
        event(context, "ZEIT", "$label: ${duration} ms" + if (detail.isBlank()) "" else " – $detail")
    }

    fun networkRequest(context: Context, method: String, path: String) {
        event(context, "HTTP →", "$method $path")
    }

    fun serverResponse(context: Context, status: Int, protocol: String, elapsedMs: Long, body: String) {
        val summary = runCatching {
            val json = JSONObject(body)
            val data = json.optJSONObject("data")
            val files = data?.optJSONArray("files")
            when {
                !json.optBoolean("success", false) ->
                    "Fehlercode ${json.optJSONObject("error")?.optInt("code", -1) ?: -1}"
                files != null ->
                    "Dateiliste: ${files.length()} Einträge, insgesamt ${data?.optInt("total", -1) ?: -1}"
                data != null -> "JSON-Antwort erfolgreich"
                else -> "JSON-Antwort ohne Daten"
            }
        }.getOrElse { redact(body).take(500) }
        event(context, "HTTP ←", "HTTP $status | $protocol | ${elapsedMs} ms | $summary")
    }

    fun failure(context: Context, category: String, error: Throwable) {
        event(context, category, "FEHLER: ${error.javaClass.simpleName}: ${error.message.orEmpty()}")
    }

    fun read(context: Context): String =
        prefs(context).getString(KEY_TEXT, "").orEmpty()

    fun startedAt(context: Context): Long =
        prefs(context).getLong(KEY_STARTED, 0L)

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
        startedNanos = 0L
        lastEventNanos = 0L
    }

    private fun append(context: Context, line: String) {
        val p = prefs(context)
        val old = p.getString(KEY_TEXT, "").orEmpty()
        p.edit().putString(KEY_TEXT, (old + line + "\n").takeLast(60_000)).apply()
    }

    private fun redact(value: String): String {
        var result = value
        val sensitive = listOf("sid", "password", "passwd", "token", "authorization", "cookie")
        sensitive.forEach { key ->
            result = result.replace(
                Regex("(?i)(\\\"$key\\\"\\s*:\\s*\\\")[^\\\"]*(\\\")"),
                "$1[redacted]$2"
            )
        }
        return result
    }
}
