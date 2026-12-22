package de.dasuku.synocourier.network

/**
 * Übersetzt DSM-Fehlercodes in verständliche Meldungen. Dieselbe Nummer bedeutet bei der Anmeldung
 * etwas anderes als bei Dateivorgängen (408: „Passwort abgelaufen“ bzw. „nicht gefunden“), deshalb
 * getrennte Funktionen. Quelle: Synology File Station API Guide / DSM Login Web API Guide.
 */
object NasErrors {
    /** Sitzung abgelaufen, durch andere Anmeldung ersetzt oder dem NAS unbekannt: neu anmelden hilft. */
    val SESSION_LOST = setOf(106, 107, 119)

    private const val CREATE_FOLDER_FAILED = 1100
    private const val RENAME_FAILED = 1200
    private const val DELETE_FAILED = 900

    /** Sammelcodes, deren eigentlicher Grund in der Detailliste der Antwort steht. */
    fun hasDetails(code: Int): Boolean = code == CREATE_FOLDER_FAILED || code == RENAME_FAILED || code == DELETE_FAILED

    /** Vorübergehende Zustände, bei denen ein zweiter Versuch sinnvoll ist. Anmeldefehler nie (Sperrgefahr). */
    fun isRetryable(code: Int, login: Boolean): Boolean =
        code in SESSION_LOST || (!login && code in setOf(402, 421, 599, 1800, 1801, 1803))

    fun loginMessage(code: Int): String = "Anmeldung am NAS nicht möglich: " + loginReason(code)

    private fun loginReason(code: Int): String = when (code) {
        400 -> "Benutzername oder Passwort falsch. Nach mehreren Fehlversuchen kann auch das Konto vorübergehend gesperrt sein. (400)"
        401 -> "Das NAS-Konto ist deaktiviert. (401)"
        402 -> "Das NAS-Konto darf sich hier nicht anmelden. Bitte im NAS die Berechtigung für File Station prüfen. (402)"
        403, 404, 406 -> "Das NAS verlangt eine 2-Faktor-Anmeldung. Bitte ein NAS-Konto ohne 2-Faktor-Anmeldung verwenden. ($code)"
        407 -> "Das NAS hat diese IP-Adresse nach zu vielen Fehlversuchen gesperrt. Bitte später erneut versuchen oder die Sperre im NAS unter Systemsteuerung › Sicherheit aufheben. (407)"
        408, 409, 410 -> "Das Passwort ist abgelaufen oder muss geändert werden. Bitte im Browser am NAS anmelden und ein neues festlegen. ($code)"
        else -> "Unbekannter Grund. (NAS-Fehler $code)"
    }

    /**
     * @param path betroffener Pfad, falls bekannt
     * @param isFolder true, wenn [path] sicher ein Ordner ist
     * @param isTarget true, wenn [path] der eingestellte Zielordner ist
     */
    fun fileMessage(code: Int, operation: String, path: String?, isFolder: Boolean, isTarget: Boolean): String {
        val place = path?.let { "„$it“" }
        return when (code) {
            in SESSION_LOST -> "Die Anmeldung am NAS ist abgelaufen. Bitte erneut versuchen. ($code)"
            105, 407 -> "Das NAS-Konto hat keine Berechtigung${place?.let { " für $it" }.orEmpty()} ($operation). ($code)"
            402 -> "Das NAS ist gerade überlastet. Bitte später erneut versuchen. (402)"
            408 -> when {
                isTarget -> "Der Zielordner $place wurde auf dem NAS nicht gefunden. Bitte den Zielordner überprüfen. (408)"
                place == null -> "Datei oder Ordner wurde auf dem NAS nicht gefunden ($operation). (408)"
                isFolder -> "Der Ordner $place wurde auf dem NAS nicht gefunden. (408)"
                else -> "$place wurde auf dem NAS nicht gefunden. (408)"
            }
            411 -> "${place ?: "Der Speicherort"} ist auf dem NAS schreibgeschützt. (411)"
            412, 413 -> "Ein Dateiname ist für das NAS zu lang${place?.let { ": $it" }.orEmpty()}. ($code)"
            414, 1805 -> "${place ?: "Die Datei"} ist auf dem NAS bereits vorhanden. ($code)"
            415 -> "Das Speicherlimit des NAS-Kontos ist erreicht. (415)"
            416 -> "Auf dem NAS ist kein Speicherplatz mehr frei. (416)"
            417 -> "Das NAS meldet einen Lese- oder Schreibfehler${place?.let { " bei $it" }.orEmpty()}. Bitte den Zustand der Laufwerke im NAS prüfen. (417)"
            418, 419, 420 -> "Das NAS akzeptiert diesen Namen nicht${place?.let { ": $it" }.orEmpty()}. ($code)"
            421 -> "${place ?: "Die Datei"} wird auf dem NAS gerade verwendet. Bitte später erneut versuchen. (421)"
            1800, 1801, 1803 -> "Die Übertragung zum NAS wurde unterbrochen ($operation). ($code)"
            else -> "$operation fehlgeschlagen. (NAS-Fehler $code)"
        }
    }
}
