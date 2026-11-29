package de.dasuku.synocourier

import android.app.ActivityManager
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.PackageManagerCompat
import androidx.core.content.UnusedAppRestrictionsConstants
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner

@Composable
internal fun BackgroundSettingsCard() {
    val context = LocalContext.current
    val activityManager = remember {
        context.getSystemService(ActivityManager::class.java)
    }
    val connectivityManager = remember {
        context.getSystemService(ConnectivityManager::class.java)
    }
    val lifecycleOwner = context as? LifecycleOwner

    var backgroundRestricted by remember { mutableStateOf<Boolean?>(null) }
    var unusedRestrictionsStatus by remember { mutableStateOf<Int?>(null) }
    var backgroundDataStatus by remember { mutableStateOf<Int?>(null) }

    fun refreshStatus() {
        backgroundRestricted = runCatching {
            activityManager?.isBackgroundRestricted()
        }.getOrNull()

        backgroundDataStatus = runCatching {
            connectivityManager?.restrictBackgroundStatus
        }.getOrNull()

        val future = PackageManagerCompat.getUnusedAppRestrictionsStatus(context)
        future.addListener(
            {
                unusedRestrictionsStatus = try {
                    future.get()
                } catch (_: Exception) {
                    UnusedAppRestrictionsConstants.ERROR
                }
            },
            ContextCompat.getMainExecutor(context)
        )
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

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        settingsLauncher.launch(intent)
    }

    val green = Color(0xFF2E7D32)
    val red = Color(0xFFB3261E)
    val amber = Color(0xFF8A5A00)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    val backgroundText = when (backgroundRestricted) {
        false -> "Erlaubt"
        true -> "Eingeschränkt – bitte freigeben"
        null -> "Wird geprüft"
    }
    val backgroundColor = when (backgroundRestricted) {
        false -> green
        true -> red
        null -> muted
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
        else -> muted
    }

    val backgroundDataText = when (backgroundDataStatus) {
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED ->
            "Erlaubt"
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED ->
            "Erlaubt (Datensparmodus-Ausnahme)"
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED ->
            "Eingeschränkt – Hintergrunddaten oder Datensparmodus"
        else -> "Status nicht ermittelbar"
    }
    val backgroundDataColor = when (backgroundDataStatus) {
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED,
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED -> green
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED -> red
        else -> amber
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("4. Android-Hintergrundbetrieb", style = MaterialTheme.typography.titleLarge)
            Text(
                "Diese drei Einstellungen sollten den täglichen Hintergrund-Backupbetrieb erlauben.",
                style = MaterialTheme.typography.bodySmall,
                color = muted
            )

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Hintergrundnutzung zulassen", style = MaterialTheme.typography.bodyLarge)
                Text(backgroundText, color = backgroundColor, style = MaterialTheme.typography.labelLarge)
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("App bei Nichtnutzung pausieren", style = MaterialTheme.typography.bodyLarge)
                Text(unusedText, color = unusedColor, style = MaterialTheme.typography.labelLarge)
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Mobile Daten & WLAN – Hintergrunddaten", style = MaterialTheme.typography.bodyLarge)
                Text(
                    backgroundDataText,
                    color = backgroundDataColor,
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Button(
                onClick = { openAppSettings() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("App-Einstellungen öffnen")
            }

            Text(
                "Der dritte Status zeigt, ob Android Hintergrunddaten auf getakteten Verbindungen einschränkt. Nach Änderungen werden alle drei Werte bei der Rückkehr erneut geprüft.",
                style = MaterialTheme.typography.bodySmall,
                color = muted
            )
        }
    }
}
