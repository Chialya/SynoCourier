package de.dasuku.synocourier

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.pm.PackageManager
import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.Menu
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Image
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import de.dasuku.synocourier.backup.BackupManager
import de.dasuku.synocourier.backup.BackupLog
import de.dasuku.synocourier.backup.FlowLog
import de.dasuku.synocourier.backup.modules.RestoreCatalog
import de.dasuku.synocourier.backup.modules.RestoreItem
import de.dasuku.synocourier.backup.modules.RestoreModule
import de.dasuku.synocourier.backup.modules.RestoreModules
import de.dasuku.synocourier.backup.BackupRuntimeSettings
import de.dasuku.synocourier.backup.BackupScheduler
import de.dasuku.synocourier.backup.BackupWorker
import de.dasuku.synocourier.backup.RunCoordinator
import androidx.work.WorkManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import de.dasuku.synocourier.backup.Notifier
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.permissions.PermissionStatusManager
import de.dasuku.synocourier.network.SynologyFileStationClient
import de.dasuku.synocourier.security.CredentialVault
import android.app.TimePickerDialog
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import de.dasuku.synocourier.settings.AppSettings
import de.dasuku.synocourier.permissions.PermissionState
import de.dasuku.synocourier.permissions.RequirementInput
import de.dasuku.synocourier.permissions.Requirements

// Aus MainActivity ausgelagert (Schritt 13); gleiches Package, Design unverändert.

@Composable
internal fun DashboardStatusCard(title: String, detail: String, ok: Boolean, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)), elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = if (ok) Color(0xFF2E7D32) else PermOrange)
            }
            Text("›", style = MaterialTheme.typography.headlineMedium)
        }
    }
}

/** Orange für „nicht benötigt“ (#B86E00, besser lesbar auf Block-Hintergrund). */
internal val PermOrange = Color(0xFFB86E00)

/**
 * Status eines Rechts: grün = benötigt und erteilt, rot = benötigt und fehlt,
 * orange = wird aktuell nicht benötigt (egal ob erteilt).
 */
internal fun permissionColor(granted: Boolean, needed: Boolean): Color = when {
    !needed -> PermOrange
    granted -> Color(0xFF2E7D32)
    else -> Color(0xFFB3261E)
}

/**
 * Material-Schalter (52 × 32 dp) auf Standard-Buttongröße 56 × 34 dp:
 * Layout-Fläche per Innenabstand, Darstellung per Skalierung angeglichen.
 */
internal val StandardSwitchModifier: Modifier = Modifier
    .padding(horizontal = 2.dp, vertical = 1.dp)
    .scale(34f / 32f)

@Composable
internal fun PermissionStatusRow(label: String, granted: Boolean, needed: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            if (granted) tr(R.string.erteilt) else tr(R.string.nicht_erteilt),
            color = permissionColor(granted, needed),
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        )
    }
}

/** Eintrag als enges Paar (Name, darunter Status linksbündig); Button rechts, vertikal mittig zum Paar. */
@Composable
internal fun PermissionLineRow(label: String, statusText: String, statusColor: Color, jumpKey: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                statusText,
                color = statusColor,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium)
            )
        }
        if (jumpKey != null) SettingsJumpButton(jumpKey)
    }
}

internal fun formatTimestamp(timestamp: Long): String =
    SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(timestamp))



@Composable
internal fun OperationProgressPanel(
    title: String,
    stage: String,
    counter: String,
    fraction: Float,
    // false: Ladekreis, Titel und Phase unsichtbar (Platz bleibt), Fortschrittsbalken bleibt sichtbar.
    headerVisible: Boolean = true
) {
    val headerAlpha = if (headerVisible) 1f else 0f
    CircularProgressIndicator(modifier = Modifier.size(58.dp).alpha(headerAlpha), strokeWidth = 5.dp, color = Color(0xFF2685B8))
    Text(title, modifier = Modifier.alpha(headerAlpha), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
    // Feste Höhe: immer genau 2 Zeilen, längere Pfade werden gekürzt, damit das Feld nicht springt.
    Text(stage, modifier = Modifier.fillMaxWidth().alpha(headerAlpha), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), textAlign = TextAlign.Center, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        // Einzeilig: ein langer Zähler darf nicht umbrechen, sonst springt die Blockhöhe.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr(R.string.fortschritt), style = MaterialTheme.typography.bodySmall, maxLines = 1)
            Text(
                counter,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(Modifier.fillMaxWidth().height(9.dp).clip(MaterialTheme.shapes.small).background(Color(0xFFD8E5D8))) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(9.dp).background(Color(0xFF35A853)))
        }
        Text("${(fraction.coerceIn(0f, 1f) * 100).toInt()} %", modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End)
    }
}

/**
 * Text mit Lichtstreifen, der alle 2,6 s von links nach rechts über das Wort läuft (wie „Aktivieren“ in Shade).
 * Ohne [active] normaler Text.
 */
@androidx.compose.runtime.Composable
internal fun ShimmerText(text: String, active: Boolean) {
    if (!active) {
        androidx.compose.material3.Text(text)
        return
    }
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "shimmer")
    val fraction by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(2600, easing = androidx.compose.animation.core.LinearEasing)
        ),
        label = "shimmerFraction"
    )
    var width by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val base = androidx.compose.material3.LocalContentColor.current
    // Erste 60 % der Zeit wandert das Licht, danach Pause außerhalb des Wortes.
    val x = if (fraction < 0.6f) -width / 2 + (fraction / 0.6f) * width * 1.5f else width
    androidx.compose.material3.Text(
        text,
        onTextLayout = { width = it.size.width.toFloat() },
        style = androidx.compose.material3.LocalTextStyle.current.copy(
            brush = androidx.compose.ui.graphics.Brush.linearGradient(
                colors = listOf(base, Color.White, base),
                start = androidx.compose.ui.geometry.Offset(x, 0f),
                end = androidx.compose.ui.geometry.Offset(x + width / 2, 0f)
            )
        )
    )
}

/** Hängt [text] an und setzt den Teil [emphasis] darin fett; die Wortstellung bestimmt die Sprachdatei. */
internal fun androidx.compose.ui.text.AnnotatedString.Builder.appendEmphasized(text: String, emphasis: String) {
    val start = text.indexOf(emphasis)
    append(text)
    if (start >= 0) {
        val offset = length - text.length
        addStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), offset + start, offset + start + emphasis.length)
    }
}
