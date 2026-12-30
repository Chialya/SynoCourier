package de.dasuku.synocourier.backup.modules

import android.content.Context
import de.dasuku.synocourier.backup.WhatsAppBackupSynchronizer
import de.dasuku.synocourier.backup.WhatsAppBusyException
import de.dasuku.synocourier.settings.AppSettings
import de.dasuku.synocourier.network.NasException
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

/** WhatsApp: Sicherung des kompletten WhatsApp-Ordners (Logik in [WhatsAppBackupSynchronizer]). */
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
            throw NasException(tr(R.string.schreibt_auch_nach_5_minuten_noch_eine, "WhatsApp"), false)
        }
        ModuleResult(tr(R.string.sicherung_laeuft_gerade_in_wird_in_5_minuten, "WhatsApp"), deferred = true)
    }
}
