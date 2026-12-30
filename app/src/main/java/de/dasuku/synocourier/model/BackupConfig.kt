package de.dasuku.synocourier.model

import org.json.JSONObject
import java.net.URI
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

data class BackupConfig(
    val nasUrl: String,
    val username: String,
    val password: String,
    val targetPath: String,
    val certPin: String = "",
    val acceptSelfSignedCertificates: Boolean = false
) {
    fun validate() {
        val uri = runCatching { URI(nasUrl.trim()) }.getOrNull()
        require(uri != null && uri.scheme?.equals("https", ignoreCase = true) == true && !uri.host.isNullOrBlank()) {
            tr(R.string.die_nas_adresse_muss_eine_gueltige_https)
        }
        require(uri.userInfo == null && uri.query == null && uri.fragment == null) {
            tr(R.string.die_nas_adresse_darf_keine_zugangsdaten_query)
        }
        require(uri.port == -1 || uri.port in 1..65535) { tr(R.string.der_https_port_ist_ungueltig) }
        require(uri.path.isNullOrEmpty() || uri.path == "/") {
            tr(R.string.bitte_nur_die_nas_adresse_mit_port_eintragen)
        }
        require(username.isNotBlank()) { tr(R.string.der_dsm_benutzername_fehlt) }
        require(targetPath.startsWith("/")) { tr(R.string.der_nas_zielpfad_muss_mit_beginnen) }
        require(targetPath.drop(1).any { !it.isWhitespace() && it != '/' }) {
            tr(R.string.der_nas_zielpfad_muss_mindestens_einen)
        }
        require(!Regex("(^|/)\\.\\.(/|$)").containsMatchIn(targetPath)) {
            tr(R.string.der_nas_zielpfad_darf_keine_uebergeordneten)
        }

        val pin = certPin.replace(":", "").replace(" ", "").trim()
        require(pin.isEmpty() || (pin.length == 64 && pin.all { it.digitToIntOrNull(16) != null })) {
            tr(R.string.der_nas_zertifikat_fingerprint_muss_aus_64)
        }
        require(!acceptSelfSignedCertificates || pin.isNotEmpty()) {
            tr(R.string.fuer_selbstsignierte_zertifikate_muss_ein_sha)
        }
    }

    fun toJson(): JSONObject = JSONObject()
        .put("nasUrl", nasUrl)
        .put("username", username)
        .put("password", password)
        .put("targetPath", targetPath)
        .put("certPin", certPin)
        .put("acceptSelfSignedCertificates", acceptSelfSignedCertificates)

    companion object {
        fun fromJson(json: JSONObject): BackupConfig = BackupConfig(
            nasUrl = json.getString("nasUrl"),
            username = json.getString("username"),
            password = json.getString("password"),
            targetPath = json.optString("targetPath", ""),
            certPin = json.optString("certPin", ""),
            acceptSelfSignedCertificates = json.optBoolean("acceptSelfSignedCertificates", false)
        )
    }
}
