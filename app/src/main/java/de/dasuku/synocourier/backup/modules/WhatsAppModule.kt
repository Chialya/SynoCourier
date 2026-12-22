package de.dasuku.synocourier.backup.modules

import android.content.Context
import de.dasuku.synocourier.backup.BackupScheduler
import de.dasuku.synocourier.backup.WhatsAppBackupSynchronizer
import de.dasuku.synocourier.backup.WhatsAppBusyException
import de.dasuku.synocourier.settings.AppSettings
import de.dasuku.synocourier.network.NasException

/** WhatsApp: Abgleich des SAF-Ordners WhatsAppBackups (Logik in [WhatsAppBackupSynchronizer]). */
object WhatsAppModule : BackupModule {
    override val label = "WhatsApp"
    override val requiredPermissions: List<String> = emptyList()

    /** Ein geplanter Nachlauf gilt so lange als offen (danach zählt „WhatsApp schreibt“ wieder als erster Versuch). */
    private const val RETRY_VALID_MS = 30 * 60_000L
    /** Vorher ist es noch derselbe Lauf (zweiter Versuch nach 5 s), nicht der Nachlauf. */
    private const val RETRY_MIN_AGE_MS = 4 * 60_000L

    override fun isEnabled(context: Context): Boolean = AppSettings.isWhatsAppEnabled(context)

    override fun backup(ctx: RunContext): ModuleResult {
        val app = ctx.app
        return try {
            val summary = WhatsAppBackupSynchronizer.sync(app, ctx.client, ctx.basePath, ctx::report)
            AppSettings.setWhatsAppRetryScheduledAt(app, 0L)
            ModuleResult(summary)
        } catch (e: WhatsAppBusyException) {
            // WhatsApp schreibt gerade: WhatsApp auslassen (übrige Module sind bereits gesichert),
            // genau ein Nachlauf nach 5 Minuten; schreibt WhatsApp dann noch immer, Fehlermeldung.
            val scheduledAt = AppSettings.whatsappRetryScheduledAt(app)
            val isRetry = scheduledAt > 0L && System.currentTimeMillis() - scheduledAt in RETRY_MIN_AGE_MS until RETRY_VALID_MS
            if (isRetry) {
                AppSettings.setWhatsAppRetryScheduledAt(app, 0L)
                throw NasException("WhatsApp schreibt auch nach 5 Minuten noch eine Sicherung. WhatsApp wurde nicht gesichert – bitte später „Jetzt sichern“.", false)
            }
            AppSettings.setWhatsAppRetryScheduledAt(app, System.currentTimeMillis())
            BackupScheduler.scheduleWhatsAppRetry(app, WhatsAppBackupSynchronizer.BUSY_WINDOW_MS)
            ModuleResult("WhatsApp: Sicherung läuft gerade in WhatsApp, wird in 5 Minuten nachgeholt")
        }
    }
}
