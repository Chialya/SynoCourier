package de.dasuku.synocourier.backup.modules

import android.content.Context
import de.dasuku.synocourier.backup.WhatsAppBackupSynchronizer
import de.dasuku.synocourier.backup.WhatsAppBusyException
import de.dasuku.synocourier.settings.AppSettings
import de.dasuku.synocourier.network.NasException

/** WhatsApp: Abgleich des SAF-Ordners WhatsAppBackups (Logik in [WhatsAppBackupSynchronizer]). */
object WhatsAppModule : BackupModule {
    override val label = "WhatsApp"
    override val requiredPermissions: List<String> = emptyList()

    override fun isEnabled(context: Context): Boolean = AppSettings.isWhatsAppEnabled(context)

    override fun backup(ctx: RunContext): ModuleResult = try {
        ModuleResult(WhatsAppBackupSynchronizer.sync(ctx.app, ctx.client, ctx.basePath, ctx.isFollowUp, ctx::report))
    } catch (e: WhatsAppBusyException) {
        // WhatsApp schreibt gerade: auslassen, genau ein Nachlauf nach 5 Minuten (plant der BackupWorker);
        // schreibt WhatsApp dann noch immer, Fehlermeldung.
        if (ctx.isFollowUp) {
            throw NasException("WhatsApp schreibt auch nach 5 Minuten noch eine Sicherung. Bitte später „Jetzt sichern“.", false)
        }
        ModuleResult("WhatsApp: Sicherung läuft gerade in WhatsApp, wird in 5 Minuten nachgeholt", deferred = true)
    }
}
