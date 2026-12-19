package de.dasuku.synocourier

import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.UnusedAppRestrictionsConstants
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import de.dasuku.synocourier.permissions.BackgroundState
import de.dasuku.synocourier.permissions.Requirements
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun BackgroundSettingsSection(
    onRequirementsChanged: (Boolean?) -> Unit = {},
    additionalContent: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = context as? LifecycleOwner
    val scope = rememberCoroutineScope()

    // Rohwerte ausschließlich über Requirements (gleiche Logik wie Freigabe/Worker).
    var backgroundState by remember { mutableStateOf(BackgroundState(null, null, null)) }
    val backgroundRestricted = backgroundState.backgroundRestricted
    val unusedRestrictionsStatus = backgroundState.unusedRestrictionsStatus
    val backgroundDataStatus = backgroundState.backgroundDataStatus

    fun refreshStatus() {
        scope.launch {
            backgroundState = withContext(Dispatchers.IO) { Requirements.readBackground(context) }
        }
    }

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshStatus()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshStatus()
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose {
            lifecycleOwner?.lifecycle?.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        refreshStatus()
    }

    LaunchedEffect(backgroundState) {
        onRequirementsChanged(backgroundState.granted)
    }

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        settingsLauncher.launch(intent)
    }

    val green = Color(0xFF2E7D32)
    val red = Color(0xFFB3261E)
    val amber = Color(0xFFB26A00)

    val backgroundText = when (backgroundRestricted) {
        false -> "Aktiviert"
        true -> "Deaktiviert"
        null -> "Wird geprüft"
    }
    val backgroundColor = when (backgroundRestricted) {
        false -> green
        true -> red
        null -> amber
    }

    val unusedText = when (unusedRestrictionsStatus) {
        UnusedAppRestrictionsConstants.DISABLED -> "Deaktiviert"
        UnusedAppRestrictionsConstants.FEATURE_NOT_AVAILABLE -> "Nicht verfügbar – keine Einschränkung"
        UnusedAppRestrictionsConstants.API_31 -> "Aktiv – bitte deaktivieren"
        UnusedAppRestrictionsConstants.API_30,
        UnusedAppRestrictionsConstants.API_30_BACKPORT -> "Berechtigungs-Reset aktiv"
        UnusedAppRestrictionsConstants.ERROR -> "Status nicht ermittelbar"
        else -> "Wird geprüft"
    }
    val unusedColor = when (unusedRestrictionsStatus) {
        UnusedAppRestrictionsConstants.DISABLED,
        UnusedAppRestrictionsConstants.FEATURE_NOT_AVAILABLE -> green
        UnusedAppRestrictionsConstants.API_31,
        UnusedAppRestrictionsConstants.API_30,
        UnusedAppRestrictionsConstants.API_30_BACKPORT -> red
        UnusedAppRestrictionsConstants.ERROR -> amber
        else -> amber
    }

    val backgroundDataText = when (backgroundDataStatus) {
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED ->
            "Aktiviert"
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED ->
            "Aktiviert"
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED ->
            "Deaktiviert"
        else -> "Status nicht ermittelbar"
    }
    val backgroundDataColor = when (backgroundDataStatus) {
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED,
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED -> green
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED -> red
        else -> amber
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Akkunutzung der App → Hintergrundnutzung", style = MaterialTheme.typography.bodyLarge)
                    PermissionStatusText(backgroundText, backgroundColor)
                }
                SettingsJumpButton(AppInfoKeys.BATTERY)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Mobile Datennutzung → Hintergrundnutzung", style = MaterialTheme.typography.bodyLarge)
                    PermissionStatusText(backgroundDataText, backgroundDataColor)
                }
                SettingsJumpButton(AppInfoKeys.DATA)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("App bei Nichtnutzung pausieren", style = MaterialTheme.typography.bodyLarge)
                    PermissionStatusText(unusedText, unusedColor)
                }
                SettingsJumpButton(AppInfoKeys.HIBERNATION)
            }

            additionalContent()

    }
}


@Composable
private fun PermissionStatusText(text: String, color: Color) {
    Text(
        text,
        color = color,
        style = MaterialTheme.typography.labelLarge.copy(
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    )
}
