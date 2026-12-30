package de.dasuku.synocourier

import android.content.Context
import androidx.annotation.StringRes
import java.util.Locale

/** Quelle aller angezeigten Texte: `strings.xml` je Sprachordner (`values`, `values-en` …), gewählt nach der App-Sprache. */
object Texts {
    @Volatile private var lookup: ((Int) -> String)? = null

    fun init(context: Context) {
        val app = context.applicationContext
        lookup = { id -> app.getString(id) }
    }

    /** Für Unit-Tests ohne Android. */
    fun useLookup(source: (Int) -> String) {
        lookup = source
    }

    fun get(@StringRes id: Int, args: Array<out Any?>): String {
        val text = lookup?.invoke(id) ?: return "[$id]"
        return if (args.isEmpty()) text else text.format(Locale.getDefault(), *args)
    }
}

/** Angezeigter Text aus der Sprachdatei. Protokolleinträge (FlowLog, BackupLog) bleiben fest deutsch. */
fun tr(@StringRes id: Int, vararg args: Any?): String = Texts.get(id, args)
