package de.dasuku.synocourier.backup

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.concurrent.Executors

/**
 * Täglicher Wecker über AlarmManager, auch im Doze-Modus. Exaktzeit braucht die Freigabe „Wecker und Erinnerungen“;
 * der ungenaue Wecker (Energiesparend) braucht keine, Android wählt den Zeitpunkt (meist bis 1 h später).
 */
object ExactAlarmScheduler {
    private const val REQUEST_CODE = 4711
    private const val ACTION_EXACT_BACKUP = "de.dasuku.synocourier.action.EXACT_BACKUP"
    private const val ACTION_INEXACT_BACKUP = "de.dasuku.synocourier.action.INEXACT_BACKUP"
    val ACTIONS = setOf(ACTION_EXACT_BACKUP, ACTION_INEXACT_BACKUP)

    fun canSchedule(context: Context): Boolean =
        context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

    /** Ersetzt einen vorhandenen Wecker beider Arten. */
    fun set(context: Context, triggerAtMillis: Long, exact: Boolean) {
        val manager = context.getSystemService(AlarmManager::class.java)
            ?: throw IllegalStateException("AlarmManager nicht verfügbar.")
        cancel(context)
        if (exact) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent(context, ACTION_EXACT_BACKUP, create = true)!!)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent(context, ACTION_INEXACT_BACKUP, create = true)!!)
        }
    }

    fun cancel(context: Context) {
        ACTIONS.forEach { action ->
            val pending = pendingIntent(context, action, create = false) ?: return@forEach
            context.getSystemService(AlarmManager::class.java)?.cancel(pending)
            pending.cancel()
        }
    }

    /** Ohne Freigabe zählt ein exakter Wecker nicht: Android löscht ihn beim Entzug, ohne die App zu informieren. */
    fun isSet(context: Context): Boolean =
        pendingIntent(context, ACTION_INEXACT_BACKUP, create = false) != null ||
            (canSchedule(context) && pendingIntent(context, ACTION_EXACT_BACKUP, create = false) != null)

    private fun pendingIntent(context: Context, action: String, create: Boolean): PendingIntent? {
        val intent = Intent(context.applicationContext, ExactAlarmReceiver::class.java)
            .setAction(action)
        val flags = PendingIntent.FLAG_IMMUTABLE or
            if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE
        return PendingIntent.getBroadcast(context.applicationContext, REQUEST_CODE, intent, flags)
    }
}

/** Empfängt den täglichen Wecker (beide Arten) und meldet den erreichten Termin an den [BackupScheduler]. */
class ExactAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ExactAlarmScheduler.ACTIONS) return
        val pending = goAsync()
        val app = context.applicationContext
        // Der PendingIntent ist nach dem Auslösen verbraucht; isSet() liefert danach false.
        ExactAlarmScheduler.cancel(app)
        SchedulerEventExecutor.execute {
            try {
                runCatching { BackupScheduler.onPlannedTime(app) }
                    .onFailure { FlowLog.event(app, "ZEITPLAN", "Start durch Wecker fehlgeschlagen: ${it.message}") }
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
