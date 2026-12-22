package de.dasuku.synocourier.backup

import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Erinnert per Benachrichtigung, solange SynoCourier die Standard-SMS-App ist (MMS gehen sonst verloren).
 * Aufruf, sobald die App sichtbar wird oder im Hintergrund arbeitet (Backup, 12-h-Prüfung, Geräteneustart,
 * Wechsel der Standard-SMS-App) und nach dem Wegwischen der Benachrichtigung.
 */
object SmsAppReminder {
    fun isDefaultSmsApp(context: Context): Boolean =
        context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_SMS) == true

    fun check(context: Context, silent: Boolean = false) {
        val app = context.applicationContext
        if (isDefaultSmsApp(app)) Notifier.showResetSmsApp(app, silent) else Notifier.cancelResetSmsApp(app)
    }
}

/** Android erlaubt das Wegwischen auch bei dauerhaften Benachrichtigungen: dann sofort wieder anzeigen. */
class SmsAppReminderDismissedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = SmsAppReminder.check(context, silent = true)
}
