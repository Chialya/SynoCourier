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
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Tägliche OneTimeWorkRequests mit neu berechnetem Folgetermin und Sommer-/Winterzeit-Behandlung. */
object BackupScheduler {
    private val dailyNames = arrayOf("synocourier-backup-daily-0", "synocourier-backup-daily-1")
    const val MANUAL_NAME = "synocourier-backup-manual"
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
        if (!hasActiveChain(manager)) {
            BackupRuntimeSettings.setAutoEnabled(app, false)
            throw IllegalStateException("WorkManager hat keinen täglichen Backup-Auftrag angelegt.")
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        BackupRuntimeSettings.setAutoEnabled(app, false)
        BackupRuntimeSettings.setAutoSuspended(app, false)
        FlowLog.event(app, "ZEITPLAN", "Zeitplan beendet")
        val manager = WorkManager.getInstance(app)
        dailyNames.forEach { manager.cancelUniqueWork(it) }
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
        if (!runCatching { hasActiveChain(manager) }.getOrDefault(true)) {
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

    private fun hasActiveChain(manager: WorkManager): Boolean =
        dailyNames.any { name ->
            manager.getWorkInfosForUniqueWork(name).get().any {
                it.state == WorkInfo.State.ENQUEUED ||
                    it.state == WorkInfo.State.RUNNING ||
                    it.state == WorkInfo.State.BLOCKED
            }
        }

    /** Plant den nächsten täglichen Termin, solange das automatische Backup eingeschaltet ist. */
    fun scheduleNext(context: Context, fromWorker: Boolean) {
        val app = context.applicationContext
        if (!BackupRuntimeSettings.isAutoEnabled(app)) return
        val config = CredentialVault.load(app)
            ?: throw IllegalStateException("Keine gespeicherten NAS-Zugangsdaten für den Backup-Zeitplan.")
        config.validate()

        val currentToggle = BackupRuntimeSettings.scheduleToggle(app)
        val nextIndex = if (fromWorker) 1 - currentToggle else currentToggle

        val now = ZonedDateTime.now()
        var target = now.with(LocalTime.of(config.backupHour, config.backupMinute))
        if (!target.isAfter(now.plusSeconds(20))) target = target.plusDays(1)
        val delayMillis = Duration.between(now, target).toMillis().coerceAtLeast(0L)

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresCharging(config.requireCharging)
            .build()

        val request = OneTimeWorkRequest.Builder(BackupWorker::class.java)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .setInputData(Data.Builder().putBoolean(BackupWorker.KEY_SCHEDULED, true).build())
            .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(app).enqueueUniqueWork(
            dailyNames[nextIndex],
            ExistingWorkPolicy.REPLACE,
            request
        ).result.get()
        BackupRuntimeSettings.setScheduleToggle(app, nextIndex)
        FlowLog.event(app, "ZEITPLAN", "Nächster Lauf geplant: $target")
    }
}
