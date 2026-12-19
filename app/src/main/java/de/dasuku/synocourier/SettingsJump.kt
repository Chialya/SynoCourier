package de.dasuku.synocourier

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Schlüssel der Menüpunkte in der App-Info-Seite der Android-Einstellungen (AOSP installed_app_details.xml). */
internal object AppInfoKeys {
    const val PERMISSIONS = "permission_settings"
    const val BATTERY = "battery"
    const val DATA = "data_settings"
    const val HIBERNATION = "app_hibernation_info"
    const val ALARMS = "alarms_and_reminders"
    const val NOTIFICATIONS = "notifications"
}

private const val EXTRA_FRAGMENT_ARG_KEY = ":settings:fragment_args_key"
private const val EXTRA_SHOW_FRAGMENT_ARGS = ":settings:show_fragment_args"

/**
 * Öffnet direkt die passende Systemseite für [key]. Das Blinken per Extra wird auf manchen Geräten
 * ignoriert und ist daher nur Zusatz. Scheitert ein Direktsprung, öffnet sich die App-Info.
 */
internal fun openAppInfoHighlighted(context: Context, key: String) {
    val pkg = Uri.fromParts("package", context.packageName, null)
    val direct: Intent? = when (key) {
        AppInfoKeys.NOTIFICATIONS ->
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        AppInfoKeys.BATTERY -> Intent("android.settings.VIEW_ADVANCED_POWER_USAGE_DETAIL", pkg)
        AppInfoKeys.ALARMS -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
        AppInfoKeys.DATA -> Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS, pkg)
        AppInfoKeys.HIBERNATION ->
            androidx.core.content.IntentCompat.createManageUnusedAppRestrictionsIntent(context, context.packageName)
        AppInfoKeys.PERMISSIONS ->
            Intent("android.intent.action.MANAGE_APP_PERMISSIONS")
                .putExtra(Intent.EXTRA_PACKAGE_NAME, context.packageName)
        else -> null
    }
    if (direct != null && runCatching { context.startActivity(direct) }.isSuccess) return
    val args = Bundle().apply { putString(EXTRA_FRAGMENT_ARG_KEY, key) }
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
            .putExtra(EXTRA_FRAGMENT_ARG_KEY, key)
            .putExtra(EXTRA_SHOW_FRAGMENT_ARGS, args)
    )
}

/** Runder Button (wie in „Wiederherstellung“) mit Sync-Symbol, führt zum Menüpunkt [key]. */
@Composable
internal fun SettingsJumpButton(key: String, enabled: Boolean = true) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .width(56.dp)
            .height(34.dp)
            .clip(CircleShape)
            .alpha(if (enabled) 1f else 0.35f)
            .background(Color(0xFF303030))
            .border(2.dp, Color(0xFF202020), CircleShape)
            .clickable(enabled = enabled) { openAppInfoHighlighted(context, key) },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.Sync,
            contentDescription = "Zur Einstellung springen",
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}
