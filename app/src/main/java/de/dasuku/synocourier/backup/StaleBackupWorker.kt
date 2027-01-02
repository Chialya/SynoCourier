package de.dasuku.synocourier.backup

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import de.dasuku.synocourier.security.CredentialVault
import de.dasuku.synocourier.settings.AppSettings
import java.util.concurrent.TimeUnit
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

/**
 * Unabhängig vom Backup-Zeitplan: warnt, wenn bei eingeschaltetem automatischen Backup seit
 * [WARN_AFTER_DAYS] Tagen keines mehr erfolgreich war (auch wenn der Backup-Lauf gar nicht startet).
 */
class StaleBackupWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val app = applicationContext
        runCatching { RightsWatch.check(app) }
        runCatching { SmsAppReminder.check(app) }
        if (warnIfStale(app)) {
            runCatching { CredentialVault.load(app) }.getOrNull()?.let { LogUploader.upload(app, it, AppSettings.schedule(app).wifiOnly) }
        }
        return Result.success()
    }

    companion object {
        private const val WARN_AFTER_DAYS = 3L
        private const val NAME = "synocourier-stale-check"

        /**
         * Auch zu jedem Termin aufgerufen: Den 12-Stunden-Auftrag hält Android bei lange nicht geöffneter App zurück.
         * true = gerade gewarnt.
         */
        @Synchronized
        fun warnIfStale(app: Context): Boolean {
            val now = System.currentTimeMillis()
            if (!BackupRuntimeSettings.isAutoEnabled(app) || !BackupRuntimeSettings.hasEnabledBackupModules(app)) {
                BackupRuntimeSettings.setStaleWatchStart(app, 0L)
                return false
            }
            var watchStart = BackupRuntimeSettings.staleWatchStart(app)
            if (watchStart == 0L) {
                watchStart = now
                BackupRuntimeSettings.setStaleWatchStart(app, now)
            }
            val lastSuccess = BackupRuntimeSettings.lastSuccessAt(app)
            val days = TimeUnit.MILLISECONDS.toDays(now - maxOf(lastSuccess, watchStart))
            if (days < WARN_AFTER_DAYS) return false
            // Höchstens eine Warnung pro Tag.
            if (now - BackupRuntimeSettings.staleWarnedAt(app) < TimeUnit.HOURS.toMillis(23)) return false
            BackupRuntimeSettings.setStaleWarnedAt(app, now)
            FlowLog.event(app, "WARNUNG", "Seit $days Tagen kein erfolgreiches Backup. Benachrichtigung gesendet.")
            Notifier.showStale(app, tr(R.string.seit_tagen_kein_erfolgreiches_backup_bitte, days))
            return true
        }

        fun ensure(context: Context) {
            val request = PeriodicWorkRequest.Builder(StaleBackupWorker::class.java, 12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
