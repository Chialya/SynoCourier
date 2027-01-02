package de.dasuku.synocourier.backup

import android.content.Context
import android.net.NetworkCapabilities
import android.net.NetworkRequest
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
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

/**
 * Täglicher Zeitplan. Zwei getrennte Aufträge:
 * - Termin: Wecker (Exaktzeit) oder verzögerter [BackupTriggerWorker] (Energiesparend). Nur er wird bei
 *   Einstellungsänderungen ersetzt.
 * - Lauf ([RUN_NAME]): das Backup selbst. Ein laufendes Backup wird von hier nie beendet.
 * Zum Termin wird zuerst der nächste geplant, dann der Lauf übergeben. Fehlt das Netz, wartet er bis zum nächsten Termin.
 */
object BackupScheduler {
    private val planNames = arrayOf("synocourier-backup-daily-0", "synocourier-backup-daily-1")
    const val MANUAL_NAME = "synocourier-backup-manual"
    private const val FOLLOW_UP_NAME = "synocourier-backup-follow-up"
    private const val FOLLOW_UP_RUN_NAME = "synocourier-backup-follow-up-run"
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
            ?: throw IllegalStateException(tr(R.string.nas_zugangsdaten_sind_nicht_gespeichert_bitte))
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
            Notifier.cancelWaiting(app)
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
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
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
    fun scheduleFollowUp(context: Context, modules: Collection<String>, wifiOnly: Boolean) {
        // Ohne Netz-Bedingung: Der Auslöser braucht kein Netz, erst der Nachlauf selbst.
        val request = OneTimeWorkRequest.Builder(FollowUpTriggerWorker::class.java)
            .setInitialDelay(FolderActivity.BUSY_WINDOW_MS, TimeUnit.MILLISECONDS)
            .setInputData(
                Data.Builder()
                    .putBoolean(BackupWorker.KEY_SCHEDULED, false)
                    .putBoolean(BackupWorker.KEY_WIFI_ONLY, wifiOnly)
                    .putStringArray(BackupWorker.KEY_FOLLOW_UP_MODULES, modules.toTypedArray())
                    .build()
            )
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(FOLLOW_UP_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    /** Wartezeit vorbei ([FollowUpTriggerWorker]): Nachlauf übergeben. Blockiert; nicht im Main-Thread aufrufen. */
    fun startFollowUp(context: Context, input: Data) =
        enqueueBackup(WorkManager.getInstance(context.applicationContext), FOLLOW_UP_RUN_NAME, input)

    /** Ein vollständiger Lauf hat den noch wartenden Nachlauf erledigt. */
    fun cancelFollowUp(context: Context) {
        val manager = WorkManager.getInstance(context.applicationContext)
        cancelUnlessRunning(manager, FOLLOW_UP_NAME)
        cancelUnlessRunning(manager, FOLLOW_UP_RUN_NAME)
    }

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
        val message = tr(R.string.der_naechste_termin_konnte_nicht_geplant)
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
            ?: throw IllegalStateException(tr(R.string.kein_freier_termin_auftrag))
        planNames.filter { it != name }.forEach { cancelUnlessRunning(manager, it) }
        val delayMillis = Duration.between(now, target).toMillis().coerceAtLeast(0L)
        // Bewusst ohne Netz-/Lade-Bedingung: Android würde sonst unbegrenzt darauf warten.
        val request = OneTimeWorkRequest.Builder(BackupTriggerWorker::class.java)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()
        manager.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request).result.get()
        if (!hasPlan(manager, app)) throw IllegalStateException(tr(R.string.workmanager_hat_keinen_termin_angelegt))
        BackupRuntimeSettings.setPlannedAt(app, targetMillis)
        val modeNote = if (exactMode) " (Exaktzeit gewählt, Freigabe fehlt → WorkManager)" else ""
        FlowLog.event(app, "ZEITPLAN", "Nächster Lauf geplant: $target$modeNote (Android startet frühestens dann, Wartezeit ${delayMillis / 60000} min)")
    }

    /**
     * Termin erreicht (Wecker oder [BackupTriggerWorker]): nächsten Termin planen, dann das Backup
     * starten (ohne Netz wartet es) oder bei fehlendem Ladekabel überspringen. Blockiert; nicht im Main-Thread aufrufen.
     */
    fun onPlannedTime(context: Context) {
        val app = context.applicationContext
        if (!BackupRuntimeSettings.isAutoEnabled(app)) return
        val plannedAt = BackupRuntimeSettings.plannedAt(app)
        FlowLog.event(app, "ZEITPLAN", "Termin erreicht")
        if (!planOrDisable(app)) return

        val schedule = AppSettings.schedule(app)
        if (schedule.requireCharging && !RunConditions.isPluggedIn(app)) {
            skipWithoutPower(app)
            return
        }

        val network = RunConditions.settledNetwork(app, schedule.wifiOnly)
        FlowLog.event(app, "NETZ", "Termin: ${RunConditions.describe(network, schedule.wifiOnly)}")
        Notifier.cancelWaiting(app)
        reportWaiting(app, RunConditions.waitingFor(network, schedule.wifiOnly, RunConditions.isInForeground()))
        enqueueRun(app, plannedAt)
    }

    /** „Nur während des Ladens“ ohne Ladekabel: Lauf entfällt, nächster Versuch zum nächsten Termin. */
    fun skipWithoutPower(app: Context) {
        val message = tr(R.string.backup_nicht_ausgefuehrt_naechster_versuch, tr(R.string.das_ladekabel_ist_nicht_angeschlossen))
        FlowLog.event(app, "ZEITPLAN", message)
        BackupRuntimeSettings.recordRun(app, false, message)
        Notifier.show(app, false, message)
    }

    /** Protokolliert, worauf der Lauf wartet. Fehlendes WLAN ist bei „Nur über WLAN“ gewollt und wird nicht gemeldet. */
    fun reportWaiting(app: Context, waiting: RunConditions.Waiting?) {
        when (waiting) {
            null -> Unit
            RunConditions.Waiting.WIFI ->
                FlowLog.event(app, "ZEITPLAN", "Backup wartet auf WLAN (längstens bis zum nächsten Termin)")
            RunConditions.Waiting.INTERNET -> {
                FlowLog.event(app, "ZEITPLAN", "Backup wartet auf eine Internetverbindung (längstens bis zum nächsten Termin)")
                Notifier.showWaiting(app, tr(R.string.keine_internetverbindung_backup_wartet))
            }
            RunConditions.Waiting.MOBILE_BLOCKED -> {
                FlowLog.event(app, "ZEITPLAN", "Backup wartet: Android sperrt mobile Daten, kein WLAN (längstens bis zum nächsten Termin)")
                Notifier.showWaiting(app, tr(R.string.android_sperrt_mobile_daten_backup_wartet))
            }
        }
    }

    /** Übergibt den Lauf an Android; er startet, sobald das passende Netz da ist. Ein noch wartender Lauf wird ersetzt. */
    private fun enqueueRun(app: Context, plannedAt: Long) {
        val input = Data.Builder()
            .putBoolean(BackupWorker.KEY_SCHEDULED, true)
            .putBoolean(BackupWorker.KEY_WIFI_ONLY, AppSettings.schedule(app).wifiOnly)
            .putLong(BackupWorker.KEY_PLANNED_AT, plannedAt)
            .build()
        enqueueBackup(WorkManager.getInstance(app), RUN_NAME, input)
    }

    /**
     * Immer als dringender Auftrag (expedited): WorkManager startet den Lauf sofort in der App, Android sperrt ihr aber
     * 5 s nach dem Ende des Auslösers das Netz, wenn der Auftrag bis dahin nicht auch bei Android läuft. Normale
     * Aufträge hält Android mit Akku-Optimierung teils lange zurück, dringende nicht. Kontingent verbraucht = normal.
     */
    private fun enqueueBackup(manager: WorkManager, name: String, input: Data) {
        val request = OneTimeWorkRequest.Builder(BackupWorker::class.java)
            .setConstraints(networkConstraint(input.getBoolean(BackupWorker.KEY_WIFI_ONLY, false)))
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(input)
            .build()
        val policy = if (isRunning(manager, name)) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE
        manager.enqueueUniqueWork(name, policy, request).result.get()
    }

    /**
     * Netz-Bedingung: Nur damit gewährt Android im Doze-Modus Netzzugriff. Bei „Nur über WLAN“ zählt die Art des
     * Netzes statt „nicht getaktet“, damit auch ein als getaktet markiertes WLAN genügt.
     */
    private fun networkConstraint(wifiOnly: Boolean): Constraints {
        if (!wifiOnly) return Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val wifi = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            // Ein VPN über WLAN ist erlaubt.
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        return Constraints.Builder().setRequiredNetworkRequest(wifi, NetworkType.UNMETERED).build()
    }

    /** „Nur über WLAN“ umgeschaltet: gilt auch für einen bereits wartenden Lauf. */
    private fun refreshWaitingRun(app: Context) {
        Notifier.cancelWaiting(app)
        val waiting = workInfos(WorkManager.getInstance(app), RUN_NAME).any { it.state == WorkInfo.State.ENQUEUED }
        if (waiting) enqueueRun(app, 0L)
    }

    /** Plant nach Moduswechsel, Neustart, App-Update oder Zeit-/Zeitzonenänderung neu. */
    fun reschedule(context: Context, networkChanged: Boolean = false): Boolean {
        val app = context.applicationContext
        if (!BackupRuntimeSettings.isAutoEnabled(app)) return true
        if (networkChanged) runCatching { refreshWaitingRun(app) }
        runCatching { updateSuspension(app) }
        return planOrDisable(app)
    }
}
