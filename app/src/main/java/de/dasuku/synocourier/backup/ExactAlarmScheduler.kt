package de.dasuku.synocourier.backup

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.concurrent.Executors

/** Exaktzeit-Modus: täglicher Wecker über AlarmManager, ausgelöst im Doze-Modus erlaubt. */
object ExactAlarmScheduler {
    private const val REQUEST_CODE = 4711
    const val ACTION_EXACT_BACKUP = "de.dasuku.synocourier.action.EXACT_BACKUP"

    /** Vor Android 12 (API 31) sind exakte Wecker ohne Freigabe erlaubt. */
    fun canSchedule(context: Context): Boolean =
        Build.VERSION.SDK_INT < 31 ||
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

    fun set(context: Context, triggerAtMillis: Long) {
        val manager = context.getSystemService(AlarmManager::class.java)
            ?: throw IllegalStateException("AlarmManager nicht verfügbar.")
        manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent(context, create = true)!!)
    }

    fun cancel(context: Context) {
        val pending = pendingIntent(context, create = false) ?: return
        context.getSystemService(AlarmManager::class.java)?.cancel(pending)
        pending.cancel()
    }

    fun isSet(context: Context): Boolean = pendingIntent(context, create = false) != null

    private fun pendingIntent(context: Context, create: Boolean): PendingIntent? {
        val intent = Intent(context.applicationContext, ExactAlarmReceiver::class.java)
            .setAction(ACTION_EXACT_BACKUP)
        val flags = PendingIntent.FLAG_IMMUTABLE or
            if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE
        return PendingIntent.getBroadcast(context.applicationContext, REQUEST_CODE, intent, flags)
    }
}

/** Empfängt den Exaktzeit-Wecker und meldet den erreichten Termin an den [BackupScheduler]. */
class ExactAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ExactAlarmScheduler.ACTION_EXACT_BACKUP) return
        val pending = goAsync()
        val app = context.applicationContext
        // Der PendingIntent ist nach dem Auslösen verbraucht; isSet() liefert danach false.
        ExactAlarmScheduler.cancel(app)
        SchedulerEventExecutor.execute {
            try {
                runCatching { BackupScheduler.onPlannedTime(app) }
                    .onFailure { FlowLog.event(app, "ZEITPLAN", "Exaktzeit-Start fehlgeschlagen: ${it.message}") }
            } finally {
                pending.finish()
            }
        }
    }
}

/** Neustart, Zeit-/Zeitzonenwechsel, App-Update, Exaktalarm-Freigabe geändert → Zeitplan neu berechnen. */
class ScheduleEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in HANDLED) return
        val pending = goAsync()
        val app = context.applicationContext
        SchedulerEventExecutor.execute {
            try {
                FlowLog.event(app, "ZEITPLAN", "Systemereignis: ${action.substringAfterLast('.')}")
                // Nach einem Geräteneustart sind alle Benachrichtigungen weg.
                runCatching { SmsAppReminder.check(app) }
                runCatching { BackupScheduler.reschedule(app) }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val HANDLED = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        )
    }
}

private val SchedulerEventExecutor = Executors.newSingleThreadExecutor()
