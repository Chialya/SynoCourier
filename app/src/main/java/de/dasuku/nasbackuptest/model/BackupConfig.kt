package de.dasuku.synocourier.model

import org.json.JSONObject
import java.net.URI

data class BackupConfig(
    val nasUrl: String,
    val username: String,
    val password: String,
    val targetPath: String,
    val backupHour: Int,
    val backupMinute: Int,
    val requireCharging: Boolean,
    val certPin: String = "",
    val acceptSelfSignedCertificates: Boolean = false
) {
    fun validate() {
        val uri = runCatching { URI(nasUrl.trim()) }.getOrNull()
        require(uri != null && uri.scheme?.equals("https", ignoreCase = true) == true && !uri.host.isNullOrBlank()) {
            "Die NAS-Adresse muss eine gültige HTTPS-Adresse mit Hostname sein."
        }
        require(uri.userInfo == null && uri.query == null && uri.fragment == null) {
            "Die NAS-Adresse darf keine Zugangsdaten, Query oder Fragment enthalten."
        }
        require(uri.port == -1 || uri.port in 1..65535) { "Der HTTPS-Port ist ungültig." }
        require(uri.path.isNullOrEmpty() || uri.path == "/") {
            "Bitte nur die NAS-Adresse mit Port eintragen, ohne zusätzlichen Pfad."
        }
        require(username.isNotBlank()) { "Der DSM-Benutzername fehlt." }
        require(targetPath.startsWith("/")) { "Der NAS-Zielpfad muss mit / beginnen." }
        require(targetPath.drop(1).any { !it.isWhitespace() && it != '/' }) {
            "Der NAS-Zielpfad muss mindestens einen Ordnernamen enthalten."
        }
        require(!Regex("(^|/)\\.\\.(/|$)").containsMatchIn(targetPath)) {
            "Der NAS-Zielpfad darf keine übergeordneten Verzeichnisse enthalten."
        }
        require(backupHour in 0..23) { "Die Stunde muss zwischen 0 und 23 liegen." }
        require(backupMinute in 0..59) { "Die Minute muss zwischen 0 und 59 liegen." }

        val pin = certPin.replace(":", "").replace(" ", "").trim()
        require(pin.isEmpty() || (pin.length == 64 && pin.all { it.digitToIntOrNull(16) != null })) {
            "Der NAS-Zertifikat-Fingerprint muss aus 64 SHA-256-Hex-Zeichen bestehen."
        }
        require(!acceptSelfSignedCertificates || pin.isNotEmpty()) {
            "Für selbstsignierte Zertifikate muss ein SHA-256-Fingerabdruck hinterlegt sein."
        }
    }

    fun toJson(): JSONObject = JSONObject()
        .put("nasUrl", nasUrl)
        .put("username", username)
        .put("password", password)
        .put("targetPath", targetPath)
        .put("backupHour", backupHour)
        .put("backupMinute", backupMinute)
        .put("requireCharging", requireCharging)
        .put("certPin", certPin)
        .put("acceptSelfSignedCertificates", acceptSelfSignedCertificates)

    companion object {
        fun fromJson(json: JSONObject): BackupConfig = BackupConfig(
            nasUrl = json.getString("nasUrl"),
            username = json.getString("username"),
            password = json.getString("password"),
            targetPath = json.optString("targetPath", ""),
            backupHour = json.optInt("backupHour", 3),
            backupMinute = json.optInt("backupMinute", 0),
            requireCharging = json.optBoolean("requireCharging", false),
            certPin = json.optString("certPin", ""),
            acceptSelfSignedCertificates = json.optBoolean("acceptSelfSignedCertificates", false)
        )
    }
}
