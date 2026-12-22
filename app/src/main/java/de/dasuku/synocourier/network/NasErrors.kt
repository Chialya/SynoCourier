package de.dasuku.synocourier.network

import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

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

    fun loginMessage(code: Int): String = tr(R.string.anmeldung_am_nas_nicht_moeglich, loginReason(code))

    private fun loginReason(code: Int): String = when (code) {
        400 -> tr(R.string.benutzername_oder_passwort_falsch_nach)
        401 -> tr(R.string.das_nas_konto_ist_deaktiviert_401)
        402 -> tr(R.string.das_nas_konto_darf_sich_hier_nicht_anmelden)
        403, 404, 406 -> tr(R.string.das_nas_verlangt_eine_2_faktor_anmeldung, code)
        407 -> tr(R.string.das_nas_hat_diese_ip_adresse_nach_zu_vielen)
        408, 409, 410 -> tr(R.string.das_passwort_ist_abgelaufen_oder_muss, code)
        else -> tr(R.string.unbekannter_grund_nas_fehler, code)
    }

    /**
     * @param path betroffener Pfad, falls bekannt
     * @param isFolder true, wenn [path] sicher ein Ordner ist
     * @param isTarget true, wenn [path] der eingestellte Zielordner ist
     */
    fun fileMessage(code: Int, operation: String, path: String?, isFolder: Boolean, isTarget: Boolean): String {
        val place = path?.let { "„$it“" }
        return when (code) {
            in SESSION_LOST -> tr(R.string.die_anmeldung_am_nas_ist_abgelaufen_bitte, code)
            105, 407 -> if (place == null) tr(R.string.das_nas_konto_hat_keine_berechtigung, operation, code)
                else tr(R.string.das_nas_konto_hat_keine_berechtigung_fuer, place, operation, code)
            402 -> tr(R.string.das_nas_ist_gerade_ueberlastet_bitte_spaeter)
            408 -> when {
                isTarget -> tr(R.string.der_zielordner_wurde_auf_dem_nas_nicht, place)
                place == null -> tr(R.string.datei_oder_ordner_wurde_auf_dem_nas_nicht, operation)
                isFolder -> tr(R.string.der_ordner_wurde_auf_dem_nas_nicht_gefunden, place)
                else -> tr(R.string.wurde_auf_dem_nas_nicht_gefunden_408, place)
            }
            411 -> tr(R.string.ist_auf_dem_nas_schreibgeschuetzt_411, place ?: tr(R.string.der_speicherort))
            412, 413 -> if (place == null) tr(R.string.ein_dateiname_ist_fuer_das_nas_zu_lang, code)
                else tr(R.string.ein_dateiname_ist_fuer_das_nas_zu_lang_2, place, code)
            414, 1805 -> tr(R.string.ist_auf_dem_nas_bereits_vorhanden, place ?: tr(R.string.die_datei), code)
            415 -> tr(R.string.das_speicherlimit_des_nas_kontos_ist_erreicht)
            416 -> tr(R.string.auf_dem_nas_ist_kein_speicherplatz_mehr_frei)
            417 -> if (place == null) tr(R.string.das_nas_meldet_einen_lese_oder_schreibfehler)
                else tr(R.string.das_nas_meldet_einen_lese_oder_schreibfehler_2, place)
            418, 419, 420 -> if (place == null) tr(R.string.das_nas_akzeptiert_diesen_namen_nicht, code)
                else tr(R.string.das_nas_akzeptiert_diesen_namen_nicht_2, place, code)
            421 -> tr(R.string.wird_auf_dem_nas_gerade_verwendet_bitte, place ?: tr(R.string.die_datei))
            1800, 1801, 1803 -> tr(R.string.die_uebertragung_zum_nas_wurde_unterbrochen, operation, code)
            else -> tr(R.string.fehlgeschlagen_nas_fehler, operation, code)
        }
    }
}
