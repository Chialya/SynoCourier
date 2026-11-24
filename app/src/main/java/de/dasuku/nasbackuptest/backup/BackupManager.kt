package de.dasuku.nasbackuptest.backup

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import de.dasuku.nasbackuptest.model.BackupConfig
import de.dasuku.nasbackuptest.network.SynologyFileStationClient
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object BackupManager {

    fun runBackup(context: Context, config: BackupConfig): List<String> {
        config.validate()
        checkPermission(context, Manifest.permission.READ_SMS, "SMS")
        checkPermission(context, Manifest.permission.READ_CALL_LOG, "Anrufliste")

        val now = System.currentTimeMillis()
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val backupDate = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))

        val smsSnapshot = LocalSnapshotReader.readSms(context, year, now)
        val callsSnapshot = LocalSnapshotReader.readCalls(context, year, now)

        val smsName = "sms_\${year}_\${backupDate}.json"
        val callsName = "calls_\${year}_\${backupDate}.json"
        val smsBytes = smsSnapshot.toString(2).toByteArray(Charsets.UTF_8)
        val callsBytes = callsSnapshot.toString(2).toByteArray(Charsets.UTF_8)

        val client = SynologyFileStationClient(config)
        try {
            client.login()
            client.upload(
                folder = config.targetPath.trimEnd('/') + "/SMS",
                fileName = smsName,
                content = smsBytes
            )
            client.upload(
                folder = config.targetPath.trimEnd('/') + "/Calls",
                fileName = callsName,
                content = callsBytes
            )
        } finally {
            client.logout()
        }

        return listOf(smsName, callsName)
    }

    private fun checkPermission(context: Context, permission: String, label: String) {
        check(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            "Die Berechtigung für $label fehlt. Bitte in Android freigeben."
        }
    }
}
