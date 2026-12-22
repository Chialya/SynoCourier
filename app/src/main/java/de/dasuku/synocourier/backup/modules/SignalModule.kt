package de.dasuku.synocourier.backup.modules

import android.content.Context
import de.dasuku.synocourier.backup.BackupScheduler
import de.dasuku.synocourier.backup.SignalBackupSynchronizer
import de.dasuku.synocourier.backup.SignalBusyException
import de.dasuku.synocourier.settings.AppSettings
import de.dasuku.synocourier.network.NasException

/** Signal: Abgleich des SAF-Ordners SignalBackups (Logik in [SignalBackupSynchronizer]). */
object SignalModule : BackupModule {
    override val label = "Signal"
    override val requiredPermissions: List<String> = emptyList()

    /** Ein geplanter Nachlauf gilt so lange als offen (danach zählt „Signal schreibt“ wieder als erster Versuch). */
    private const val RETRY_VALID_MS = 30 * 60_000L
    /** Vorher ist es noch derselbe Lauf (zweiter Versuch nach 5 s), nicht der Nachlauf. */
    private const val RETRY_MIN_AGE_MS = 4 * 60_000L

    override fun isEnabled(context: Context): Boolean = AppSettings.isSignalEnabled(context)

    override fun backup(ctx: RunContext): ModuleResult {
        val app = ctx.app
        return try {
            val summary = SignalBackupSynchronizer.sync(app, ctx.client, ctx.basePath, ctx::report)
            AppSettings.setSignalRetryScheduledAt(app, 0L)
            ModuleResult(summary)
        } catch (e: SignalBusyException) {
            // Signal schreibt gerade: Signal auslassen (übrige Module sind bereits gesichert),
            // genau ein Nachlauf nach 5 Minuten; schreibt Signal dann noch immer, Fehlermeldung.
            val scheduledAt = AppSettings.signalRetryScheduledAt(app)
            val isRetry = scheduledAt > 0L && System.currentTimeMillis() - scheduledAt in RETRY_MIN_AGE_MS until RETRY_VALID_MS
            if (isRetry) {
                AppSettings.setSignalRetryScheduledAt(app, 0L)
                throw NasException("Signal schreibt auch nach 5 Minuten noch eine Sicherung. Signal wurde nicht gesichert – bitte später „Jetzt sichern“.", false)
            }
            AppSettings.setSignalRetryScheduledAt(app, System.currentTimeMillis())
            BackupScheduler.scheduleSignalRetry(app, SignalBackupSynchronizer.BUSY_WINDOW_MS)
            ModuleResult("Signal: Sicherung läuft gerade in Signal, wird in 5 Minuten nachgeholt")
        }
    }
}
