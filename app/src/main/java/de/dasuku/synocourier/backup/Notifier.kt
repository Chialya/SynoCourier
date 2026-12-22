package de.dasuku.synocourier.backup

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import de.dasuku.synocourier.MainActivity
import de.dasuku.synocourier.permissions.Requirements
import de.dasuku.synocourier.settings.AppSettings

/** Alle Benachrichtigungen; welche gesendet werden, steuern die Schalter in [AppSettings]. */
object Notifier {
    private const val CHANNEL_OK = "backup_ok"
    private const val CHANNEL_ERROR = "backup_error"
    private const val CHANNEL_SMS_APP = "sms_app"
    private const val SMS_APP_SILENT_GROUP = "sms_app_silent"
    private const val NOTIFICATION_ID = 4101
    private const val STALE_NOTIFICATION_ID = 4102
    private const val RIGHTS_NOTIFICATION_ID = 4103
    private const val SMS_APP_NOTIFICATION_ID = 4104

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_OK, "Backup erfolgreich", NotificationManager.IMPORTANCE_LOW)
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ERROR, "Backup fehlgeschlagen", NotificationManager.IMPORTANCE_DEFAULT)
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_SMS_APP, "Standard-SMS-App zurückstellen", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    /** Ergebnis eines Backup-Laufs. */
    fun show(context: Context, ok: Boolean, message: String, partial: Boolean = false) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (ok) {
            manager.cancel(NOTIFICATION_ID)
            manager.cancel(STALE_NOTIFICATION_ID)
            if (AppSettings.notifySuccess(context)) {
                post(context, NOTIFICATION_ID, CHANNEL_OK, "SynoCourier: Backup erfolgreich", message)
            }
        } else if (AppSettings.notifyFailure(context)) {
            post(context, NOTIFICATION_ID, CHANNEL_ERROR, "SynoCourier: Backup " + if (partial) "unvollständig" else "fehlgeschlagen", message)
        }
    }

    /** Im Hintergrund festgestellt, dass erforderliche Rechte fehlen. */
    fun showRights(context: Context, message: String) {
        if (!AppSettings.notifyRights(context)) return
        post(context, RIGHTS_NOTIFICATION_ID, CHANNEL_ERROR, "SynoCourier: Erforderliche Rechte fehlen", message)
    }

    fun cancelRights(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(RIGHTS_NOTIFICATION_ID)
    }

    /** Warnung, wenn seit mehreren Tagen kein Backup mehr erfolgreich war. */
    fun showStale(context: Context, message: String) {
        if (!AppSettings.notifyStale(context)) return
        post(context, STALE_NOTIFICATION_ID, CHANNEL_ERROR, "SynoCourier: Kein aktuelles Backup", message)
    }

    /** Solange SynoCourier Standard-SMS-App ist ([SmsAppReminder]); Antippen öffnet die Android-Seite „Standard-Apps“. Kommt nach dem Wegwischen sofort lautlos wieder. */
    fun showResetSmsApp(context: Context, silent: Boolean = false) = post(
        context,
        SMS_APP_NOTIFICATION_ID,
        CHANNEL_SMS_APP,
        "SynoCourier: Standard-SMS-App zurückstellen",
        "SynoCourier ist noch die Standard-SMS-App. Hier tippen und wieder deine vorherige SMS-App auswählen. Bis dahin gehen eingehende MMS verloren.",
        Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
    ) {
        setOngoing(true)
        setAutoCancel(false)
        // Noch sichtbare Benachrichtigung nur aktualisieren, nicht erneut melden.
        setOnlyAlertOnce(true)
        setDeleteIntent(
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, SmsAppReminderDismissedReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        // Einzelne Benachrichtigung einer Gruppe, die nur über ihre (nicht vorhandene) Zusammenfassung meldet = lautlos.
        if (silent) setGroup(SMS_APP_SILENT_GROUP).setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY)
    }

    fun cancelResetSmsApp(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(SMS_APP_NOTIFICATION_ID)
    }

    private fun post(
        context: Context,
        id: Int,
        channel: String,
        title: String,
        message: String,
        target: Intent = Intent(context, MainActivity::class.java),
        customize: Notification.Builder.() -> Unit = {}
    ) {
        if (!Requirements.isGranted(context, Manifest.permission.POST_NOTIFICATIONS)) return

        ensureChannels(context)
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            target,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(context, channel)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(message))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .apply(customize)
            .build()

        context.getSystemService(NotificationManager::class.java).notify(id, notification)
    }
}
