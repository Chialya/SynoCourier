package de.dasuku.synocourier.backup

import android.content.Context
import java.io.File

/**
 * Textprotokoll als Datei im App-Speicher (statt SharedPreferences).
 * Zeilen werden angehängt; sichtbar sind immer höchstens [maxChars] Zeichen (die jüngsten).
 * Die Datei wird erst bei doppelter Größe auf [maxChars] gekürzt, damit nicht jede Zeile
 * den Gesamttext neu schreibt. Übernimmt einmalig den alten Inhalt aus SharedPreferences.
 */
class TextLogFile(
    private val fileName: String,
    private val maxChars: Int,
    private val legacyPrefs: String,
    private val legacyKey: String
) {
    private val lock = Any()

    private fun file(context: Context): File =
        File(File(context.applicationContext.filesDir, "logs").apply { mkdirs() }, fileName)

    fun append(context: Context, line: String) {
        synchronized(lock) {
            val f = migrate(context)
            f.appendText(line + "\n", Charsets.UTF_8)
            if (f.length() > maxChars.toLong() * 2 * 2) { // grob: UTF-8 bis 2 Byte/Zeichen, doppelte Grenze
                f.writeText(f.readText(Charsets.UTF_8).takeLast(maxChars), Charsets.UTF_8)
            }
        }
    }

    fun read(context: Context): String = synchronized(lock) {
        val f = migrate(context)
        if (f.exists()) f.readText(Charsets.UTF_8).takeLast(maxChars) else ""
    }

    fun clear(context: Context) {
        synchronized(lock) {
            migrate(context)
            file(context).writeText("", Charsets.UTF_8)
        }
    }

    private fun migrate(context: Context): File {
        val f = file(context)
        if (!f.exists()) {
            val prefs = context.applicationContext.getSharedPreferences(legacyPrefs, Context.MODE_PRIVATE)
            f.writeText(prefs.getString(legacyKey, "").orEmpty().takeLast(maxChars), Charsets.UTF_8)
            prefs.edit().remove(legacyKey).apply()
        }
        return f
    }
}
