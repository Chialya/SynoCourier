package de.dasuku.nasbackuptest.model

import org.json.JSONObject

data class BackupConfig(
    val nasUrl: String,
    val username: String,
    val password: String,
    val targetPath: String,
    val backupHour: Int,
    val backupMinute: Int,
    val requireCharging: Boolean
) {
    fun validate() {
        require(nasUrl.startsWith("https://", ignoreCase = true)) {
            "Die NAS-Adresse muss mit https:// beginnen."
        }
        require(username.isNotBlank()) { "Der DSM-Benutzername fehlt." }
        require(password.isNotEmpty()) { "Das DSM-Passwort fehlt." }
        require(targetPath.startsWith("/")) {
            "Der NAS-Zielpfad muss mit / beginnen."
        }
        require(!targetPath.contains("..")) {
            "Der NAS-Zielpfad darf kein .. enthalten."
        }
        require(backupHour in 0..23) { "Die Stunde muss zwischen 0 und 23 liegen." }
        require(backupMinute in 0..59) { "Die Minute muss zwischen 0 und 59 liegen." }
    }

    fun toJson(): JSONObject = JSONObject()
        .put("nasUrl", nasUrl)
        .put("username", username)
        .put("password", password)
        .put("targetPath", targetPath)
        .put("backupHour", backupHour)
        .put("backupMinute", backupMinute)
        .put("requireCharging", requireCharging)

    companion object {
        fun fromJson(json: JSONObject): BackupConfig = BackupConfig(
            nasUrl = json.getString("nasUrl"),
            username = json.getString("username"),
            password = json.getString("password"),
            targetPath = json.optString("targetPath", "/Software/NASBackupTest"),
            backupHour = json.optInt("backupHour", 3),
            backupMinute = json.optInt("backupMinute", 0),
            requireCharging = json.optBoolean("requireCharging", false)
        )
    }
}
