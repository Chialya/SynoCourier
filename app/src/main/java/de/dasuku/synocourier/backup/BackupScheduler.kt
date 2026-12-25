package de.dasuku.synocourier.backup

import android.content.Context
import android.os.Build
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

/**
 * Täglicher Zeitplan. Zwei getrennte Aufträge:
 * - Termin: Wecker (Exaktzeit) oder verzögerter [BackupTriggerWorker] (Energiesparend). Nur er wird bei
 *   Einstellungsänderungen ersetzt.
 * - Lauf ([RUN_NAME]): das Backup selbst. Ein laufendes Backup wird von hier nie beendet.
 * Zum Termin wird zuerst der nächste geplant, dann geprüft und gestartet – oder übersprungen.
 */
object BackupScheduler {
    /** Vor Android 12 (API 31) verlangt WorkManager dafür einen Vordergrunddienst; ohne ihn bricht der Auftrag ab. */
    private val EXPEDITED_SUPPORTED = Build.VERSION.SDK_INT >= 31

    private val planNames = arrayOf("synocourier-backup-daily-0", "synocourier-backup-daily-1")
    const val MANUAL_NAME = "synocourier-backup-manual"
    private const val FOLLOW_UP_NAME = "synocourier-backup-follow-up"
    private const val RUN_NAME = "synocourier-backup-exact"
    private const val LEGACY_PERIODIC_NAME = "nasbackup_daily_snapshot"
    private const val PLAN_RETRY_DELAY_MS = 5_000L
    private val executor = Executors.newSingleThreadExecutor()

    /** Alle Planungsschritte nacheinander: Bei schnellem Umschalten gilt immer die zuletzt gewählte Einstellung. */
    private val planLock = Any()

    /**
     * Schaltet das automatische Backup ein bzw. übernimmt geänderte Einstellungen.
     * false = Planung auch im zweiten Versuch gescheitert; das automatische Backup ist dann ausgeschaltet.
     */
    fun scheduleDaily(context: Context): Boolean {
        val app = context.applicationContext
        val config = CredentialVault.load(app)
            ?: throw IllegalStateException("NAS-Zugangsdaten sind nicht gespeichert. Bitte zuerst Speichern drücken.")
        config.validate()
        BackupRuntimeSettings.setAutoEnabled(app, true)
        updateSuspension(app)
        // Geplant wird auch bei fehlender Voraussetzung: Der Lauf prüft bei jedem Termin selbst
        // und setzt nach Behebung automatisch fort – ohne dass die App geöffnet wird.
        return planOrDisable(app)
    }

    /** Schaltet das automatische Backup aus. Ein bereits laufendes Backup wird zu Ende geführt. */
    fun cancel(context: Context) {
        val app = context.applicationContext
        BackupRuntimeSettings.setAutoEnabled(app, false)
        BackupRuntimeSettings.setAutoSuspended(app, false)
        FlowLog.event(app, "ZEITPLAN", "Zeitplan beendet")
        executor.execute { runCatching { clearIfDisabled(app) } }
    }

    private fun clearIfDisabled(app: Context) {
        synchronized(planLock) {
            // Inzwischen wieder eingeschaltet: neuen Termin nicht löschen.
            if (BackupRuntimeSettings.isAutoEnabled(app)) return
            ExactAlarmScheduler.cancel(app)
            val manager = WorkManager.getInstance(app)
            (planNames.toList() + RUN_NAME).forEach { cancelUnlessRunning(manager, it) }
            manager.cancelUniqueWork(LEGACY_PERIODIC_NAME)
        }
    }

    /**
     * Einzige Stelle, die den Zeitplan mit der fachlichen Freigabe abgleicht.
     * Aufruf bei App-Start und ON_RESUME/Einstellungsänderung (UI).
     * Blockiert (Hintergrundprüfung bis 5 s): nicht im Main-Thread aufrufen.
     */
    fun reconcile(context: Context) {
        val app = context.applicationContext
        if (!BackupRuntimeSettings.isAutoEnabled(app)) {
            BackupRuntimeSettings.setAutoSuspended(app, false)
            return
        }
        updateSuspension(app)
        ensurePlanned(app)
    }

    /** Plant nur, wenn kein Termin vorhanden ist. */
    fun ensurePlanned(context: Context) {
        val app = context.applicationContext
        if (!BackupRuntimeSettings.isAutoEnabled(app)) return
        if (!runCatching { hasPlan(WorkManager.getInstance(app), app) }.getOrDefault(true)) planOrDisable(app)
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
            .apply { if (EXPEDITED_SUPPORTED) setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST) }
            .setInputData(Data.Builder().putBoolean(BackupWorker.KEY_SCHEDULED, false).build())
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(MANUAL_NAME, ExistingWorkPolicy.KEEP, request)
            .result.get()
    }

    /**
     * Einmaliger Nachlauf nach 5 Minuten nur für [modules], die beim Backup gerade geschrieben haben.
     * Ein gemeinsamer Auftrag: Zwei gleichzeitige Nachläufe würden sich gegenseitig sperren.
     */
    fun scheduleFollowUp(context: Context, modules: Collection<String>) {
        val request = OneTimeWorkRequest.Builder(BackupWorker::class.java)
            .setInitialDelay(SignalBackupSynchronizer.BUSY_WINDOW_MS, TimeUnit.MILLISECONDS)
            .setInputData(
                Data.Builder()
                    .putBoolean(BackupWorker.KEY_SCHEDULED, false)
                    .putStringArray(BackupWorker.KEY_FOLLOW_UP_MODULES, modules.toTypedArray())
                    .build()
            )
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(FOLLOW_UP_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    /** Ein vollständiger Lauf hat den noch wartenden Nachlauf erledigt. */
    fun cancelFollowUp(context: Context) =
        cancelUnlessRunning(WorkManager.getInstance(context.applicationContext), FOLLOW_UP_NAME)

    private fun workInfos(manager: WorkManager, name: String): List<WorkInfo> =
        manager.getWorkInfosForUniqueWork(name).get()

    private fun isRunning(manager: WorkManager, name: String): Boolean =
        workInfos(manager, name).any { it.state == WorkInfo.State.RUNNING }

    private fun cancelUnlessRunning(manager: WorkManager, name: String) {
        if (!isRunning(manager, name)) manager.cancelUniqueWork(name).result.get()
    }

    /** Steht ein künftiger Termin fest? Ein gerade laufender Auftrag zählt nicht. */
    private fun hasPlan(manager: WorkManager, context: Context): Boolean =
        (ExactAlarmScheduler.canSchedule(context) && ExactAlarmScheduler.isSet(context)) ||
            planNames.any { name ->
                workInfos(manager, name).any {
                    it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED
                }
            }

    /**
     * Plant den nächsten Termin neu. Scheitert das, nach 5 s ein zweiter Versuch; scheitert auch der,
     * wird das automatische Backup ausgeschaltet und der Benutzer informiert.
     */
    private fun planOrDisable(app: Context): Boolean {
        repeat(2) { attempt ->
            if (attempt > 0) Thread.sleep(PLAN_RETRY_DELAY_MS)
            try {
                planNext(app)
                return true
            } catch (e: Exception) {
                FlowLog.event(app, "ZEITPLAN", "Planung fehlgeschlagen (Versuch ${attempt + 1} von 2): ${e.message ?: e.javaClass.simpleName}")
            }
        }
        cancel(app)
        val message = "Der nächste Termin konnte nicht geplant werden. Das automatische Backup wurde ausgeschaltet. " +
            "Bitte in der App wieder einschalten."
        BackupRuntimeSettings.recordNotice(app, message)
        Notifier.show(app, false, message)
        return false
    }

    /**
     * Ersetzt den geplanten Termin, solange das automatische Backup eingeschaltet ist.
     * Exaktzeit (mit Freigabe „Wecker und Erinnerungen“): AlarmManager → [ExactAlarmReceiver].
     * Sonst: WorkManager mit Verzögerung → [BackupTriggerWorker].
     */
    private fun planNext(app: Context): Unit = synchronized(planLock) {
        if (!BackupRuntimeSettings.isAutoEnabled(app)) return@synchronized
        runCatching { CredentialVault.load(app) } // stößt ggf. die einmalige Zeitplan-Migration an
        val schedule = AppSettings.schedule(app)
        val exactMode = AppSettings.isExactMode(app)
        val manager = WorkManager.getInstance(app)

        val now = ZonedDateTime.now()
        var target = now.with(LocalTime.of(schedule.hour, schedule.minute))
        if (!target.isAfter(now.plusSeconds(20))) target = target.plusDays(1)
        val targetMillis = target.toInstant().toEpochMilli()

        if (exactMode && ExactAlarmScheduler.canSchedule(app)) {
            ExactAlarmScheduler.set(app, targetMillis)
            planNames.forEach { cancelUnlessRunning(manager, it) }
            BackupRuntimeSettings.setPlannedAt(app, targetMillis)
            FlowLog.event(app, "ZEITPLAN", "Nächster Lauf geplant (Exaktzeit/AlarmManager): $target")
            return@synchronized
        }

        ExactAlarmScheduler.cancel(app)
        // Der auslösende Auftrag läuft beim Planen noch: dann den anderen Namen verwenden.
        val name = planNames.firstOrNull { !isRunning(manager, it) }
            ?: throw IllegalStateException("Kein freier Termin-Auftrag.")
        planNames.filter { it != name }.forEach { cancelUnlessRunning(manager, it) }
        val delayMillis = Duration.between(now, target).toMillis().coerceAtLeast(0L)
        // Bewusst ohne Netz-/Lade-Bedingung: Android würde sonst unbegrenzt darauf warten.
        val request = OneTimeWorkRequest.Builder(BackupTriggerWorker::class.java)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()
        manager.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request).result.get()
        if (!hasPlan(manager, app)) throw IllegalStateException("WorkManager hat keinen Termin angelegt.")
        BackupRuntimeSettings.setPlannedAt(app, targetMillis)
        val modeNote = if (exactMode) " (Exaktzeit gewählt, Freigabe fehlt → WorkManager)" else ""
        FlowLog.event(app, "ZEITPLAN", "Nächster Lauf geplant: $target$modeNote (Android startet frühestens dann, Wartezeit ${delayMillis / 60000} min)")
    }

    /**
     * Termin erreicht (Wecker oder [BackupTriggerWorker]): nächsten Termin planen, dann das Backup
     * starten oder bei fehlendem Internet/Ladekabel überspringen. Blockiert; nicht im Main-Thread aufrufen.
     */
    fun onPlannedTime(context: Context) {
        val app = context.applicationContext
        if (!BackupRuntimeSettings.isAutoEnabled(app)) return
        val plannedAt = BackupRuntimeSettings.plannedAt(app)
        FlowLog.event(app, "ZEITPLAN", "Termin erreicht")
        if (!planOrDisable(app)) return

        RunConditions.missing(app, AppSettings.schedule(app).requireCharging)?.let { reason ->
            val message = "Backup nicht ausgeführt: $reason Nächster Versuch zum nächsten geplanten Termin."
            FlowLog.event(app, "ZEITPLAN", message)
            BackupRuntimeSettings.recordRun(app, false, message)
            Notifier.show(app, false, message)
            return
        }

        val manager = WorkManager.getInstance(app)
        // Die Netz-Bedingung ist hier schon erfüllt. Sie bleibt, weil Android nur damit im Doze-Modus Netzzugriff gewährt.
        val builder = OneTimeWorkRequest.Builder(BackupWorker::class.java)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(
                Data.Builder()
                    .putBoolean(BackupWorker.KEY_SCHEDULED, true)
                    .putLong(BackupWorker.KEY_PLANNED_AT, plannedAt)
                    .build()
            )
        if (EXPEDITED_SUPPORTED && AppSettings.isExactMode(app)) builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        val policy = if (isRunning(manager, RUN_NAME)) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE
        manager.enqueueUniqueWork(RUN_NAME, policy, builder.build()).result.get()
    }

    /** Plant nach Moduswechsel, Neustart, App-Update oder Zeit-/Zeitzonenänderung neu. */
    fun reschedule(context: Context): Boolean {
        val app = context.applicationContext
        if (!BackupRuntimeSettings.isAutoEnabled(app)) return true
        runCatching { updateSuspension(app) }
        return planOrDisable(app)
    }
}
