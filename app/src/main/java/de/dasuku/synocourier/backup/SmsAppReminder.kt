package de.dasuku.synocourier.backup

import android.app.role.RoleManager
import android.content.Context
import de.dasuku.synocourier.savedRestoreState
import de.dasuku.synocourier.settings.AppSettings

/**
 * Erinnert per Benachrichtigung, solange SynoCourier die Standard-SMS-App ist (MMS gehen sonst verloren).
 * Aufruf, sobald die App sichtbar wird oder im Hintergrund arbeitet.
 */
object SmsAppReminder {
    fun isDefaultSmsApp(context: Context): Boolean =
        context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_SMS) == true

    fun check(context: Context) {
        val app = context.applicationContext
        if (isDefaultSmsApp(app)) {
            Notifier.showResetSmsApp(app)
        } else {
            Notifier.cancelResetSmsApp(app)
            // Zurückgestellt: begonnene Wiederherstellung vergessen, damit eine spätere Umstellung
            // außerhalb des Assistenten nicht dorthin führt. Seite 7 erscheint noch einmal.
            if (savedRestoreState(app) == null) AppSettings.setRestoreState(app, null)
        }
    }
}
