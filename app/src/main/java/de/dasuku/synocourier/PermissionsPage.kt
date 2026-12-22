package de.dasuku.synocourier

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.dasuku.synocourier.backup.FlowLog
import de.dasuku.synocourier.settings.AppSettings

/** Seite 2: Berechtigungen und Benachrichtigungen. */
@Composable
internal fun PermissionsPage(model: MainViewModel, hasRequestableRuntimePermissions: Boolean, onRequestPermissions: () -> Unit) {
    val context = LocalContext.current
    val switchColors = appSwitchColors()
    with(model) {
        PageTitle("App-Berechtigungen", 2)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Automatisch", style = MaterialTheme.typography.titleMedium)

                PermissionStatusRow("SMS", smsPermissionGranted, needed = smsModuleEnabled)
                PermissionStatusRow("Anrufliste", callLogPermissionGranted, needed = callLogModuleEnabled)
                PermissionStatusRow("Benachrichtigungen", notificationPermissionGranted, needed = true)
                PermissionStatusRow("Geräte in der Nähe", localNetworkGranted, needed = true)
                // Nichts mehr per Dialog anforderbar: ausgegraut dargestellt, öffnet aber App-Info.
                Button(
                    onClick = {
                        if (hasRequestableRuntimePermissions) onRequestPermissions()
                        else context.startActivity(
                            Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.fromParts("package", context.packageName, null)
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = if (hasRequestableRuntimePermissions) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                        contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                ) { Text(if (hasRequestableRuntimePermissions) "Berechtigungen anfordern" else "App-Info öffnen") }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Manuell", style = MaterialTheme.typography.titleMedium)
                Text(
                    buildAnnotatedString {
                        append("Diese Berechtigungen müssen aufgrund der Android-Sicherheitsbeschränkung ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("manuell") }
                        append(" in den App-Einstellungen freigegeben werden.")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BackgroundSettingsSection(
                    onRequirementsChanged = { backgroundRequirementsGranted = it },
                    additionalContent = {
                        PermissionLineRow(
                            "Wecker und Erinnerungen",
                            if (exactAlarmPermissionGranted) "Erteilt" else "Nicht erteilt",
                            permissionColor(exactAlarmPermissionGranted, backupExecutionMode == AppSettings.MODE_EXACT),
                            AppInfoKeys.ALARMS
                        )
                    }
                )
            }
        }


        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Wiederherstellung (Schreibrechte)", style = MaterialTheme.typography.titleMedium)
                // Abstände wie Block „Manuell“: Paare eng (0 dp), 8 dp zwischen den Einträgen.
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().alpha(
                        if (permissionDisplayDefaultSmsAppSelected) 1f else 0.45f
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        Text("Standard SMS-App", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (permissionDisplayDefaultSmsAppSelected) "Ausgewählt" else "Nicht ausgewählt",
                            color = if (permissionDisplayDefaultSmsAppSelected) Color(0xFFB3261E) else Color(0xFF2E7D32),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF303030))
                            .border(2.dp, Color(0xFF202020), CircleShape)
                            .clickable(enabled = permissionDisplayDefaultSmsAppSelected) {
                                // Rolle lässt sich nicht per Dialog abgeben: App-Info öffnen (dort „Standard-SMS-App“).
                                context.startActivity(
                                    Intent(
                                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        android.net.Uri.fromParts("package", context.packageName, null)
                                    )
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = "Standard-SMS-App auswählen",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().alpha(
                        if (permissionDisplayWriteCallLogGranted && !writeCallLogRevocationPending) 1f else 0.45f
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        Text("WRITE_CALL_LOG", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (permissionDisplayWriteCallLogGranted) "Erteilt" else "Nicht erteilt",
                            color = if (permissionDisplayWriteCallLogGranted) Color(0xFFB3261E) else Color(0xFF2E7D32),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF303030))
                            .border(2.dp, Color(0xFF202020), CircleShape)
                            .clickable(
                                enabled = permissionDisplayWriteCallLogGranted && !writeCallLogRevocationPending
                            ) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    context.revokeSelfPermissionOnKill(Manifest.permission.WRITE_CALL_LOG)
                                    writeCallLogRevocationPending = true
                                } else {
                                    context.startActivity(
                                        Intent(
                                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            android.net.Uri.fromParts("package", context.packageName, null)
                                        )
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "WRITE_CALL_LOG-Berechtigung entfernen",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                }
                if (writeCallLogRevocationPending) {
                    Text(
                        "Wird nach App-Neustart wirksam.",
                        color = Color(0xFFB3261E),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Benachrichtigungen", style = MaterialTheme.typography.titleMedium)
                    // Ohne Benachrichtigungsrecht nur ausgrauen, Schalterstellung bleibt.
                    @Composable
                    fun NotifyRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp)
                                .alpha(if (notificationPermissionGranted) 1f else 0.45f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Switch(
                                modifier = StandardSwitchModifier,
                                checked = checked,
                                enabled = notificationPermissionGranted,
                                onCheckedChange = {
                                    FlowLog.event(context, "EINSTELLUNG", "Benachrichtigung „$label“: ${if (it) "an" else "aus"}")
                                    onChange(it)
                                },
                                colors = switchColors
                            )
                        }
                    }
                    NotifyRow("Backup erfolgreich", notifySuccess) {
                        notifySuccess = it
                        AppSettings.setNotifySuccess(context, it)
                    }
                    NotifyRow("Backup fehlgeschlagen", notifyFailure) {
                        notifyFailure = it
                        AppSettings.setNotifyFailure(context, it)
                    }
                    NotifyRow("Erforderliche Rechte fehlen", notifyRights) {
                        notifyRights = it
                        AppSettings.setNotifyRights(context, it)
                    }
                    NotifyRow("3 Tage ohne Backup", notifyStale) {
                        notifyStale = it
                        AppSettings.setNotifyStale(context, it)
                    }
                }
            }
        }
    }
}
