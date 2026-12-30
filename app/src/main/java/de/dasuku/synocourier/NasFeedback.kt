package de.dasuku.synocourier

/**
 * Rückmeldung unter den NAS-Einstellungen. Farbe und Verhalten hängen an [kind] und [transient],
 * nie am Wortlaut, damit sie in jeder Sprache stimmen.
 */
internal data class NasFeedback(
    val text: String = "",
    val kind: Kind = Kind.INFO,
    /** Verschwindet, sobald ein Eingabefeld verlassen wird. */
    val transient: Boolean = false
) {
    enum class Kind { INFO, SUCCESS, ERROR }

    companion object {
        fun error(reason: String, transient: Boolean = false) = NasFeedback(tr(R.string.fehler, reason), Kind.ERROR, transient)

        fun saved() = NasFeedback(tr(R.string.einstellungen_gespeichert, tr(R.string.bitte_verbindung_testen)), transient = true)
    }
}
