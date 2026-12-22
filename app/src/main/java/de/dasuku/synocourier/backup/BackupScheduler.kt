package de.dasuku.synocourier.backup

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import de.dasuku.synocourier.security.CredentialVault
import de.dasuku.synocourier.settings.AppSettings
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Täglicher Zeitplan (WorkManager oder Exaktzeit/AlarmManager) mit neu berechnetem Folgetermin. */
object BackupScheduler {
    private val dailyNames = arrayOf("synocourier-backup-daily-0", "synocourier-backup-daily-1")
    const val MANUAL_NAME = "synocourier-backup-manual"
    private const val SIGNAL_RETRY_NAME = "synocourier-backup-signal-retry"
    private const val WHATSAPP_RETRY_NAME = "synocourier-backup-whatsapp-retry"
    private const val EXACT_NAME = "synocourier-backup-exact"
    private const val LEGACY_PERIODIC_NAME = "nasbackup_daily_snapshot"
    private val executor = Executors.newSingleThreadExecutor()

    fun scheduleDaily(context: Context) {
        val app = context.applicationContext
        val config = CredentialVault.load(app)
            ?: throw IllegalStateException("NAS-Zugangsdaten sind nicht gespeichert. Bitte zuerst Speichern drücken.")
        config.validate()
        val manager = WorkManager.getInstance(app)
        dailyNames.forEach { manager.cancelUniqueWork(it).result.get() }
        manager.cancelUniqueWork(LEGACY_PERIODIC_NAME).result.get()
        BackupRuntimeSettings.setAutoEnabled(app, true)
        updateSuspension(app)
        // Die Kette läuft auch bei fehlender Voraussetzung weiter: Der Worker prüft bei jedem
        // Termin selbst und setzt nach Behebung automatisch fort – ohne dass die App geöffnet wird.
        scheduleNext(app, fromWorker = false)
        if (!hasActiveChain(manager, app)) {
            BackupRuntimeSettings.setAutoEnabled(app, false)
            throw IllegalStateException("WorkManager hat keinen täglichen Backup-Auftrag angelegt.")
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        BackupRuntimeSettings.setAutoEnabled(app, false)
        BackupRuntimeSettings.setAutoSuspended(app, false)
        FlowLog.event(app, "ZEITPLAN", "Zeitplan beendet")
        ExactAlarmScheduler.cancel(app)
        val manager = WorkManager.getInstance(app)
        dailyNames.forEach { manager.cancelUniqueWork(it) }
        manager.cancelUniqueWork(EXACT_NAME)
        manager.cancelUniqueWork(LEGACY_PERIODIC_NAME)
    }

    /**
     * Einzige Stelle, die den Zeitplan mit der fachlichen Freigabe abgleicht.
     * Aufruf bei App-Start, ON_RESUME/Einstellungsänderung (UI) und – indirekt – im Worker.
     * Blockiert (Hintergrundprüfung bis 5 s): nicht im Main-Thread aufrufen.
     */
    fun reconcile(context: Context) {
        val app = context.applicationContext
        if (!BackupRuntimeSettings.isAutoEnabled(app)) {
            BackupRuntimeSettings.setAutoSuspended(app, false)
            return
        }
        updateSuspension(app)
        val config = runCatching { CredentialVault.load(app) }.getOrNull() ?: return
        if (runCatching { config.validate() }.isFailure) return
        val manager = WorkManager.getInstance(app)
        if (!runCatching { hasActiveChain(manager, app) }.getOrDefault(true)) {
            scheduleNext(app, fromWorker = false)
        }
    }

    /** Setzt den Merker „ausgesetzt“ aus der zentralen Freigabe. Gibt true zurück, wenn freigegeben. */
    fun updateSuspension(context: Context): Boolean {
        val available = BackupRuntimeSettings.getAutoBackupAvailability(context).isAvailable
        BackupRuntimeSettings.setAutoSuspended(context, !available)
        return available
    }

    fun ensureScheduled(context: Context) {
        runCatching { StaleBackupWorker.ensure(context) }
        val app = context.applicationContext
        executor.execute {
            val manager = WorkManager.getInstance(app)
            try {
                val legacyInfos = manager.getWorkInfosForUniqueWork(LEGACY_PERIODIC_NAME).get()
                val legacyWasActive = legacyInfos.any {
                    it.state == WorkInfo.State.ENQUEUED ||
                        it.state == WorkInfo.State.RUNNING ||
                        it.state == WorkInfo.State.BLOCKED
                }
                if (legacyWasActive) {
                    BackupRuntimeSettings.setAutoEnabled(app, true)
                    manager.cancelUniqueWork(LEGACY_PERIODIC_NAME)
                }
            } catch (_: Exception) {
                return@execute
            }
            runCatching { reconcile(app) }
        }
    }

    /**
     * Manuelles Backup über denselben Worker (läuft weiter, auch wenn die App geschlossen wird).
     * Ein bereits laufendes manuelles Backup wird nicht doppelt gestartet.
     */
    fun runNow(context: Context) {
        val request = OneTimeWorkRequest.Builder(BackupWorker::class.java)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(Data.Builder().putBoolean(BackupWorker.KEY_SCHEDULED, false).build())
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(MANUAL_NAME, ExistingWorkPolicy.KEEP, request)
            .result.get()
    }

    /** Einmaliger Nachlauf, wenn Signal beim Backup gerade schrieb (läuft wie „Jetzt sichern“). */
    fun scheduleSignalRetry(context: Context, delayMillis: Long) {
        val request = OneTimeWorkRequest.Builder(BackupWorker::class.java)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putBoolean(BackupWorker.KEY_SCHEDULED, false).build())
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(SIGNAL_RETRY_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    /** Einmaliger Nachlauf, wenn WhatsApp beim Backup gerade schrieb (läuft wie „Jetzt sichern“). */
    fun scheduleWhatsAppRetry(context: Context, delayMillis: Long) {
        val request = OneTimeWorkRequest.Builder(BackupWorker::class.java)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putBoolean(BackupWorker.KEY_SCHEDULED, false).build())
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(WHATSAPP_RETRY_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    private fun hasActiveChain(manager: WorkManager, context: Context): Boolean =
        ExactAlarmScheduler.isSet(context) || (dailyNames.toList() + EXACT_NAME).any { name ->
            manager.getWorkInfosForUniqueWork(name).get().any {
                it.state == WorkInfo.State.ENQUEUED ||
                    it.state == WorkInfo.State.RUNNING ||
                    it.state == WorkInfo.State.BLOCKED
            }
        }

    /**
     * Plant den nächsten täglichen Termin, solange das automatische Backup eingeschaltet ist.
     * Modus Exaktzeit (mit Freigabe „Wecker und Erinnerungen“): AlarmManager → [ExactAlarmReceiver] → Worker.
     * Sonst (oder ohne Exaktalarm-Freigabe, damit die Kette weiterläuft): WorkManager mit Verzögerung.
     */
    fun scheduleNext(context: Context, fromWorker: Boolean) {
        val app = context.applicationContext
        if (!BackupRuntimeSettings.isAutoEnabled(app)) return
        val config = CredentialVault.load(app)
            ?: throw IllegalStateException("Keine gespeicherten NAS-Zugangsdaten für den Backup-Zeitplan.")
        config.validate()
        val schedule = AppSettings.schedule(app)

        val now = ZonedDateTime.now()
        var target = now.with(LocalTime.of(schedule.hour, schedule.minute))
        if (!target.isAfter(now.plusSeconds(20))) target = target.plusDays(1)

        if (AppSettings.isExactMode(app) && ExactAlarmScheduler.canSchedule(app)) {
            ExactAlarmScheduler.set(app, target.toInstant().toEpochMilli())
            if (!fromWorker) {
                val manager = WorkManager.getInstance(app)
                dailyNames.forEach { manager.cancelUniqueWork(it) }
            }
            BackupRuntimeSettings.setPlannedAt(app, target.toInstant().toEpochMilli())
            FlowLog.event(app, "ZEITPLAN", "Nächster Lauf geplant (Exaktzeit/AlarmManager): $target")
            return
        }
        ExactAlarmScheduler.cancel(app)

        val currentToggle = BackupRuntimeSettings.scheduleToggle(app)
        val nextIndex = if (fromWorker) 1 - currentToggle else currentToggle
        val delayMillis = Duration.between(now, target).toMillis().coerceAtLeast(0L)
        WorkManager.getInstance(app).enqueueUniqueWork(
            dailyNames[nextIndex],
            ExistingWorkPolicy.REPLACE,
            scheduledRequest(schedule.requireCharging, delayMillis, expedited = false)
        ).result.get()
        BackupRuntimeSettings.setScheduleToggle(app, nextIndex)
        val modeNote = if (AppSettings.isExactMode(app)) " (Exaktzeit gewählt, Freigabe fehlt → WorkManager)" else ""
        BackupRuntimeSettings.setPlannedAt(app, target.toInstant().toEpochMilli())
        FlowLog.event(app, "ZEITPLAN", "Nächster Lauf geplant: $target$modeNote (Android startet frühestens dann, Wartezeit ${delayMillis / 60000} min)")
    }

    /** Vom [ExactAlarmReceiver]: geplanten Lauf sofort über den Worker starten. */
    fun runExactAlarmNow(context: Context) {
        val app = context.applicationContext
        runCatching { CredentialVault.load(app) } // stößt ggf. die einmalige Zeitplan-Migration an
        val requireCharging = AppSettings.schedule(app).requireCharging
        FlowLog.event(app, "ZEITPLAN", "Exaktzeit-Alarm ausgelöst")
        WorkManager.getInstance(app).enqueueUniqueWork(
            EXACT_NAME,
            ExistingWorkPolicy.KEEP,
            // Beschleunigte Ausführung erlaubt keine Lade-Bedingung; dann normal ohne Verzögerung.
            scheduledRequest(requireCharging, 0L, expedited = !requireCharging)
        ).result.get()
    }

    /**
     * Plant nach Moduswechsel, Neustart oder Zeit-/Zeitzonenänderung neu.
     * Ein gerade laufender Backup-Auftrag wird nicht unterbrochen (er plant selbst weiter).
     */
    fun reschedule(context: Context) {
        val app = context.applicationContext
        val manager = WorkManager.getInstance(app)
        val running = (dailyNames.toList() + EXACT_NAME).any { name ->
            runCatching {
                manager.getWorkInfosForUniqueWork(name).get().any { it.state == WorkInfo.State.RUNNING }
            }.getOrDefault(false)
        }
        if (running) return
        ExactAlarmScheduler.cancel(app)
        dailyNames.forEach { manager.cancelUniqueWork(it).result.get() }
        if (!BackupRuntimeSettings.isAutoEnabled(app)) return
        updateSuspension(app)
        runCatching { scheduleNext(app, fromWorker = false) }
            .onFailure { FlowLog.event(app, "ZEITPLAN", "Neuplanung fehlgeschlagen: ${it.message}") }
    }

    private fun scheduledRequest(requireCharging: Boolean, delayMillis: Long, expedited: Boolean): OneTimeWorkRequest {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresCharging(requireCharging)
            .build()
        val builder = OneTimeWorkRequest.Builder(BackupWorker::class.java)
            .setConstraints(constraints)
            .setInputData(Data.Builder().putBoolean(BackupWorker.KEY_SCHEDULED, true).build())
            .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.MINUTES)
        if (delayMillis > 0L) builder.setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
        if (expedited) builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        return builder.build()
    }
}
