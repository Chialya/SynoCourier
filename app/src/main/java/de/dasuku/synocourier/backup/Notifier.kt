package de.dasuku.synocourier.backup

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import de.dasuku.synocourier.MainActivity

object Notifier {
    private const val CHANNEL_OK = "backup_ok"
    private const val CHANNEL_ERROR = "backup_error"
    private const val NOTIFICATION_ID = 4101

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_OK, "Backup erfolgreich", NotificationManager.IMPORTANCE_LOW)
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ERROR, "Backup fehlgeschlagen", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    fun show(context: Context, ok: Boolean, message: String) {
        // Erfolgreiche Routine-Backups werden nur in der App als letzter Status angezeigt.
        if (ok) return

        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        ensureChannels(context)
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val channel = if (ok) CHANNEL_OK else CHANNEL_ERROR
        val notification = Notification.Builder(context, channel)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(if (ok) "SynoCourier: Backup erfolgreich" else "SynoCourier: Backup fehlgeschlagen")
            .setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(message))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        context.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }
}
