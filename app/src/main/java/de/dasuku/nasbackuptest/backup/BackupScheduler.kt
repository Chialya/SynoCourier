package de.dasuku.synocourier.backup

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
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
        if (!BackupRuntimeSettings.hasEnabledBackupModules(app)) {
            BackupRuntimeSettings.setAutoSuspended(app, true)
            return
        }
        if (!BackupRuntimeSettings.areRequiredPermissionsGranted(app)) {
            BackupRuntimeSettings.setAutoSuspended(app, true)
            return
        }
        BackupRuntimeSettings.setAutoSuspended(app, false)
        scheduleNext(app, fromWorker = false)
        val scheduled = dailyNames.any { name ->
            runCatching {
                manager.getWorkInfosForUniqueWork(name).get().any {
                    it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING
                }
            }.getOrDefault(false)
        }
        if (!scheduled) {
            BackupRuntimeSettings.setAutoEnabled(app, false)
            throw IllegalStateException("WorkManager hat keinen täglichen Backup-Auftrag angelegt.")
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        BackupRuntimeSettings.setAutoEnabled(app, false)
        BackupRuntimeSettings.setAutoSuspended(app, false)
        val manager = WorkManager.getInstance(app)
        dailyNames.forEach { manager.cancelUniqueWork(it) }
        manager.cancelUniqueWork(LEGACY_PERIODIC_NAME)
    }

    fun suspendForMissingRequirements(context: Context) {
        val app = context.applicationContext
        BackupRuntimeSettings.setAutoSuspended(app, true)
        val manager = WorkManager.getInstance(app)
        dailyNames.forEach { manager.cancelUniqueWork(it).result.get() }
        manager.cancelUniqueWork(LEGACY_PERIODIC_NAME).result.get()
    }

    fun resumeAfterRequirementsMet(context: Context) {
        val app = context.applicationContext
        if (!BackupRuntimeSettings.isAutoEnabled(app)) {
            BackupRuntimeSettings.setAutoSuspended(app, false)
            return
        }
        if (!BackupRuntimeSettings.hasEnabledBackupModules(app) ||
            !BackupRuntimeSettings.areRequiredPermissionsGranted(app)
        ) {
            BackupRuntimeSettings.setAutoSuspended(app, true)
            return
        }
        BackupRuntimeSettings.setAutoSuspended(app, false)
        try {
            scheduleNext(app, fromWorker = false)
        } catch (error: Exception) {
            BackupRuntimeSettings.setAutoSuspended(app, true)
            throw error
        }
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

            if (!BackupRuntimeSettings.isAutoRunnable(app)) return@execute
            val config = runCatching { CredentialVault.load(app) }.getOrNull() ?: return@execute
            if (runCatching { config.validate() }.isFailure) return@execute

            try {
                for (name in dailyNames) {
                    val infos = manager.getWorkInfosForUniqueWork(name).get()
                    val active = infos.any {
                        it.state == WorkInfo.State.ENQUEUED ||
                            it.state == WorkInfo.State.RUNNING ||
                            it.state == WorkInfo.State.BLOCKED
                    }
                    if (active) return@execute
                }
            } catch (_: Exception) {
                return@execute
            }
            scheduleNext(app, fromWorker = false)
        }
    }

    fun scheduleNext(context: Context, fromWorker: Boolean) {
        val app = context.applicationContext
        if (!BackupRuntimeSettings.isAutoRunnable(app)) return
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
    }
}
