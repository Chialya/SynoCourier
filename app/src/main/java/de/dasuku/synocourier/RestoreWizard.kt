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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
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
import de.dasuku.synocourier.backup.modules.RestoreItem
import de.dasuku.synocourier.backup.modules.RestoreModules
import de.dasuku.synocourier.backup.BackupRuntimeSettings
import de.dasuku.synocourier.backup.BackupScheduler
import de.dasuku.synocourier.backup.BackupWorker
import de.dasuku.synocourier.backup.RunCoordinator
import de.dasuku.synocourier.backup.SmsAppReminder
import androidx.work.WorkManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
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

internal fun hasWritableRestoreFolder(context: Context, module: String): Boolean {
    val rawUri = when (module) {
        "signal" -> AppSettings.signalFolderUri(context)
        "whatsapp" -> AppSettings.whatsappFolderUri(context)
        else -> return false
    } ?: return false
    val uri = runCatching { android.net.Uri.parse(rawUri) }.getOrNull() ?: return false
    val persistedWriteGrant = context.contentResolver.persistedUriPermissions.any {
        it.uri == uri && it.isWritePermission
    }
    if (!persistedWriteGrant) return false
    val folder = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull() ?: return false
    if (!folder.exists() || !folder.isDirectory || !folder.canWrite()) return false
    if (module == "signal" && folder.name != "SignalBackups") return false
    if (module == "whatsapp" && folder.name != "WhatsAppBackups") return false
    return true
}

/**
 * true beim ersten Aufbau einer Ansicht nach App-Start oder erneutem Öffnen; false, wenn Android
 * sie nur neu aufbaut (z. B. Drehen).
 */
@Composable
internal fun isFreshlyOpened(): Boolean {
    var processId by rememberSaveable { mutableStateOf(0) }
    return remember {
        val current = android.os.Process.myPid()
        (processId != current).also { processId = current }
    }
}

/** Gemerkter Stand der SMS-Wiederherstellung (Seite 4 oder 7). */
internal class SavedRestoreState(
    val step: Int,
    val backups: List<RestoreItem>,
    val success: Boolean,
    val resultText: String
) {
    fun toJson(): String = org.json.JSONObject()
        .put("step", step)
        .put("success", success)
        .put("text", resultText)
        .put("backups", org.json.JSONArray(backups.map { item ->
            org.json.JSONObject()
                .put("name", item.name)
                .put("path", item.path)
                .put("display", item.displayTimestamp)
                .put("year", item.year)
        }))
        .toString()
}

/** Ergebnis (Seite 7) immer, Seite 4 nur, wenn SynoCourier noch Standard-SMS-App ist. */
internal fun savedRestoreState(context: Context): SavedRestoreState? {
    val json = AppSettings.restoreState(context)
        ?.let { runCatching { org.json.JSONObject(it) }.getOrNull() } ?: return null
    val step = json.optInt("step")
    if (step != 3 && step != 6) return null
    if (step != 6 && !SmsAppReminder.isDefaultSmsApp(context)) return null
    val items = json.optJSONArray("backups") ?: return null
    val backups = List(items.length()) { index ->
        val item = items.getJSONObject(index)
        RestoreItem(
            name = item.getString("name"),
            path = item.getString("path"),
            displayTimestamp = item.getString("display"),
            detail = "",
            sortTimestamp = 0L,
            year = item.optInt("year").takeIf { it > 0 }
        )
    }
    return SavedRestoreState(step, backups, json.optBoolean("success"), json.optString("text"))
}

@Composable
internal fun RestoreWizard(config: BackupConfig?) {
    val context = LocalContext.current
    // Auswahl übersteht einen Neustart der Ansicht. Ein unterbrochener Lauf (5) startet nie von selbst, sondern zeigt wieder Seite 5 (4).
    var step by rememberSaveable(stateSaver = Saver<Int, Int>(save = { if (it == 5) 4 else it }, restore = { it })) {
        mutableStateOf(0)
    }
    var selectedModule by rememberSaveable { mutableStateOf("") }
    // Sperre schon bei der Modulauswahl prüfen: läuft ein Backup, gar nicht erst starten.
    var restoreBlockedMessage by remember { mutableStateOf("") }
    fun selectRestoreModule(module: String): Boolean {
        val running = RunCoordinator.running()
        return if (running != null) {
            selectedModule = ""
            restoreBlockedMessage = "$running läuft gerade. Die Wiederherstellung ist erst danach möglich."
            false
        } else {
            selectedModule = module
            restoreBlockedMessage = ""
            true
        }
    }
    var restoreBackups by rememberSaveable { mutableStateOf<List<RestoreItem>>(emptyList()) }
    // Bei SMS/Anrufliste sind mehrere Jahre wählbar, sonst genau ein Backup.
    var selectedBackupPaths by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var restoreLoading by remember { mutableStateOf(false) }
    var restoreError by remember { mutableStateOf("") }
    var restoreMode by rememberSaveable { mutableStateOf("merge") }
    var countdownDone by remember { mutableStateOf(false) }
    var countdownValue by remember { mutableStateOf(10) }
    var swipeProgress by remember { mutableStateOf(0f) }
    var restoreSuccess by rememberSaveable { mutableStateOf(true) }
    var restoreProgress by remember { mutableStateOf(0f) }
    var restoreStage by remember { mutableStateOf("Vorbereitung …") }
    var restoreCounter by remember { mutableStateOf("") }
    var restoreResultText by rememberSaveable { mutableStateOf("") }
    val freshlyOpened = isFreshlyOpened()
    remember {
        if (freshlyOpened) savedRestoreState(context)?.let { state ->
            selectedModule = "sms"
            restoreBackups = state.backups
            selectedBackupPaths = state.backups.map { it.path }
            restoreSuccess = state.success
            restoreResultText = state.resultText
            step = state.step
        }
        true
    }
    val restoreRoleManager = remember { context.getSystemService(RoleManager::class.java) }
    var restoreSmsRoleGranted by remember {
        mutableStateOf(restoreRoleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true)
    }
    var restoreCallWriteGranted by remember {
        mutableStateOf(Requirements.isGranted(context, Manifest.permission.WRITE_CALL_LOG))
    }
    var restoreCallReadGranted by remember {
        mutableStateOf(Requirements.isGranted(context, Manifest.permission.READ_CALL_LOG))
    }
    var restoreCallWriteDenied by remember { mutableStateOf(false) }
    var restoreSignalFolderValid by remember { mutableStateOf(hasWritableRestoreFolder(context, "signal")) }
    var restoreWhatsAppFolderValid by remember { mutableStateOf(hasWritableRestoreFolder(context, "whatsapp")) }
    val restoreLifecycleOwner = context as? LifecycleOwner
    fun refreshRestoreRequirement() {
        restoreSmsRoleGranted = restoreRoleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
        restoreCallWriteGranted = Requirements.isGranted(context, Manifest.permission.WRITE_CALL_LOG)
        restoreCallReadGranted = Requirements.isGranted(context, Manifest.permission.READ_CALL_LOG)
        restoreCallWriteDenied = !restoreCallWriteGranted || !restoreCallReadGranted
        restoreSignalFolderValid = hasWritableRestoreFolder(context, "signal")
        restoreWhatsAppFolderValid = hasWritableRestoreFolder(context, "whatsapp")
    }
    val restoreSmsRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refreshRestoreRequirement() }
    val restoreCallWriteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        restoreCallWriteGranted = granted[Manifest.permission.WRITE_CALL_LOG] == true
        restoreCallReadGranted = granted[Manifest.permission.READ_CALL_LOG] == true
        restoreCallWriteDenied = !restoreCallWriteGranted || !restoreCallReadGranted
    }
    DisposableEffect(restoreLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshRestoreRequirement()
        }
        restoreLifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { restoreLifecycleOwner?.lifecycle?.removeObserver(observer) }
    }
    fun requirementGranted(): Boolean = when (selectedModule) {
        "sms" -> restoreSmsRoleGranted
        "calls" -> restoreCallWriteGranted && restoreCallReadGranted
        "signal" -> restoreSignalFolderValid
        "whatsapp" -> restoreWhatsAppFolderValid
        else -> false
    }
    val restoreRequirementGranted = requirementGranted()

    /** Weiter zu „Wiederherstellung starten“; fehlt eine Voraussetzung, zuerst „Berechtigungen“. */
    fun proceedToStart() {
        refreshRestoreRequirement()
        if (requirementGranted()) {
            countdownDone = false
            countdownValue = 10
            swipeProgress = 0f
            step = 4
        } else {
            step = 3
        }
    }

    // SMS: Ab Seite 4 mit SynoCourier als Standard-SMS-App wird der Stand gemerkt. App-Start und Öffnen der
    // Wiederherstellung führen dann dorthin, auch nach „Zurück“ – bis die SMS-App zurückgestellt ist.
    val smsAppResetPending = selectedModule == "sms" && restoreSmsRoleGranted
    LaunchedEffect(step, smsAppResetPending, restoreSmsRoleGranted, selectedBackupPaths) {
        if (restoreSmsRoleGranted && !(smsAppResetPending && step >= 3)) return@LaunchedEffect
        val state = if (smsAppResetPending) {
            SavedRestoreState(
                step = if (step == 6) 6 else 3,
                backups = restoreBackups.filter { it.path in selectedBackupPaths },
                success = restoreSuccess,
                resultText = restoreResultText
            ).toJson()
        } else null
        withContext(Dispatchers.IO) { AppSettings.setRestoreState(context, state) }
    }

    val moduleLabel = when (selectedModule) {
        "sms" -> "SMS"
        "calls" -> "Anrufliste"
        "signal" -> "Signal"
        "whatsapp" -> "WhatsApp"
        else -> "Modul"
    }
    val restoreModule = RestoreModules.byId(selectedModule)
    val yearBased = restoreModule?.yearBased == true
    val selectedBackups = restoreBackups.filter { it.path in selectedBackupPaths }
    val selectedBackupLabel = if (selectedBackups.size > 1) "Backup-Jahre" else "Backup-Datum"
    val selectedBackupText = if (selectedBackups.size > 1) {
        selectedBackups.mapNotNull { it.year }.distinct().joinToString()
    } else {
        selectedBackups.firstOrNull()?.displayTimestamp.orEmpty()
    }
    val restoreMethodLabel = if (restoreMode == "replace") {
        "Vollständiger Ersatz"
    } else {
        "Nur fehlende Einträge"
    }
    val stepTitle = when (step) {
        0 -> "Modul auswählen"
        1 -> "Backup auswählen"
        2 -> "Wiederherstellungsmethode"
        3 -> "Berechtigungen"
        4 -> "Wiederherstellung starten"
        5 -> "Wiederherstellung läuft"
        else -> "Wiederherstellung"
    }

    LaunchedEffect(selectedModule) {
        if (yearBased) restoreMode = "merge"
    }

    LaunchedEffect(step, selectedModule, config) {
        if (step == 1) {
            restoreBackups = emptyList()
            selectedBackupPaths = emptyList()
            restoreError = ""
            if (config == null) {
                restoreError = "Bitte zuerst eine gespeicherte NAS-Verbindung erfolgreich testen."
                return@LaunchedEffect
            }
            restoreLoading = true
            try {
                val found = withContext(Dispatchers.IO) {
                    restoreModule?.listBackups(context.applicationContext, config).orEmpty()
                }
                restoreBackups = found
                selectedBackupPaths = found.take(1).map { it.path }
            } catch (e: Exception) {
                restoreError = e.message ?: "Die NAS-Backups konnten nicht gelesen werden."
            } finally {
                restoreLoading = false
            }
        }
    }

    LaunchedEffect(step) {
        if (step == 4 && !countdownDone) {
            countdownValue = 10
            repeat(10) {
                kotlinx.coroutines.delay(1000)
                countdownValue = (countdownValue - 1).coerceAtLeast(0)
            }
            countdownDone = true
        }
    }

    LaunchedEffect(step, selectedModule, selectedBackupPaths, restoreMode) {
        if (step != 5) return@LaunchedEffect
        restoreProgress = 0f
        restoreCounter = ""
        restoreResultText = ""
        val module = restoreModule ?: return@LaunchedEffect
        val replace = restoreMode == "replace"
        restoreStage = module.initialStage
        try {
            val restoreConfig = config
                ?: throw IllegalStateException("Die gespeicherte NAS-Verbindung fehlt.")
            val outcome = withContext(Dispatchers.IO) {
                module.restore(context.applicationContext, restoreConfig, selectedBackupPaths, replace) { progress ->
                    withContext(Dispatchers.Main) {
                        restoreCounter = progress.counter
                        restoreProgress = progress.fraction
                        restoreStage = progress.stage
                    }
                }
            }
            restoreResultText = outcome.summary
            restoreSuccess = true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            restoreResultText = module.failureText(e.message?.takeIf { it.isNotBlank() } ?: module.unknownError, replace)
            restoreSuccess = false
        }
        refreshRestoreRequirement()
        step = 6
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stepTitle, style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                repeat(7) { index ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(if (index <= step) Color(0xFF35A853) else Color(0xFFD8E5D8))
                    )
                }
            }

            when (step) {
                0 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RestoreModuleCard(
                            modifier = Modifier.weight(1f),
                            title = "SMS",
                            selected = selectedModule == "sms",
                            onClick = { selectRestoreModule("sms") }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_restore_sms),
                                contentDescription = "SMS",
                                tint = Color.Black,
                                modifier = Modifier.size(50.dp)
                            )
                        }
                        RestoreModuleCard(
                            modifier = Modifier.weight(1f),
                            title = "Anrufliste",
                            selected = selectedModule == "calls",
                            onClick = { selectRestoreModule("calls") }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_restore_calls),
                                contentDescription = "Anrufliste",
                                tint = Color.Black,
                                modifier = Modifier.size(46.dp)
                            )
                        }
                        RestoreModuleCard(
                            modifier = Modifier.weight(1f),
                            title = "Signal",
                            selected = selectedModule == "signal",
                            onClick = { selectRestoreModule("signal") }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_restore_signal),
                                contentDescription = "Signal",
                                tint = Color.Black,
                                modifier = Modifier.size(46.dp)
                            )
                        }
                        RestoreModuleCard(
                            modifier = Modifier.weight(1f),
                            title = "WhatsApp",
                            selected = selectedModule == "whatsapp",
                            onClick = { selectRestoreModule("whatsapp") }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_restore_whatsapp),
                                contentDescription = "WhatsApp",
                                tint = Color.Black,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                    if (restoreBlockedMessage.isNotBlank()) {
                        Text(
                            restoreBlockedMessage,
                            color = Color(0xFFB3261E),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Button(
                        onClick = { if (selectRestoreModule(selectedModule)) step = 1 },
                        enabled = selectedModule.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Weiter") }
                }
                1 -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${moduleLabel}-Backups auf dem NAS", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal))
                        if (!restoreLoading && restoreError.isBlank()) {
                            RestoreStatusChip(
                                "${restoreBackups.size} verfügbar",
                                Color(0xFFE4F3E6),
                                Color(0xFF236B35)
                            )
                        }
                    }
                    when {
                        restoreLoading -> {
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text("NAS-Backups werden ausgelesen …", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        restoreError.isNotBlank() -> {
                            Text(restoreError, color = Color(0xFFB3261E), style = MaterialTheme.typography.bodySmall)
                        }
                        restoreBackups.isEmpty() -> {
                            Text(
                                "Für dieses Modul wurden auf dem NAS keine Backups gefunden.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        else -> {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8F1)),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                                    restoreBackups.forEachIndexed { index, backup ->
                                        Row(
                                            Modifier.fillMaxWidth()
                                                .clickable {
                                                    selectedBackupPaths = when {
                                                        !yearBased -> listOf(backup.path)
                                                        backup.path in selectedBackupPaths -> selectedBackupPaths - backup.path
                                                        else -> selectedBackupPaths + backup.path
                                                    }
                                                }
                                                .padding(vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                                        ) {
                                            Icon(
                                                if (selectedModule == "signal" || selectedModule == "whatsapp") Icons.Filled.FolderOpen else if (selectedModule == "sms") Icons.Filled.Sms else Icons.Filled.Call,
                                                contentDescription = null,
                                                tint = Color(0xFF2B2418),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(backup.displayTimestamp, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            }
                                            if (backup.path in selectedBackupPaths) {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = "Ausgewählt", tint = Color(0xFF2E7D32), modifier = Modifier.size(19.dp))
                                            }
                                        }
                                        if (index < restoreBackups.lastIndex) {
                                            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFD8CCBA)))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Button(
                        // SMS/Anrufliste: nur eine Methode, daher keine Seite „Wiederherstellungsmethode“.
                        onClick = { if (yearBased) proceedToStart() else step = 2 },
                        enabled = !restoreLoading && restoreError.isBlank() && selectedBackups.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Weiter") }
                }
                2 -> {
                    RestoreModeCard(
                        selected = restoreMode == "merge",
                        title = "Nur fehlende Einträge",
                        description = if (selectedModule == "signal" || selectedModule == "whatsapp") {
                            "Fehlende Dateien ergänzen. Bereits vorhandene Dateien bleiben erhalten."
                        } else {
                            "Nur Einträge ergänzen, die auf dem Gerät noch fehlen. Vorhandene Einträge bleiben unverändert."
                        },
                        recommended = true,
                        symbol = Icons.Filled.FolderOpen,
                        onClick = { restoreMode = "merge" }
                    )
                    RestoreModeCard(
                        selected = restoreMode == "replace",
                        title = "Vollständiger Ersatz",
                        description = "Alle Dateien des ausgewählten Backups lokal überschreiben oder ergänzen. Zusätzliche lokale Dateien und andere Backup-Ordner bleiben erhalten.",
                        recommended = false,
                        symbol = Icons.Filled.Folder,
                        onClick = { restoreMode = "replace" }
                    )
                    Button(
                        onClick = { proceedToStart() },
                        enabled = selectedBackups.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Weiter") }
                }
                3 -> {
                    val requirementTitle = when (selectedModule) {
                        "sms" -> "Standard-SMS-App"
                        "calls" -> "Anruflisten-Zugriff"
                        "signal" -> "Signal-Ordnerzugriff"
                        else -> "WhatsApp-Ordnerzugriff"
                    }
                    val requirementGranted = restoreRequirementGranted
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            when (selectedModule) {
                                "sms" -> Icon(Icons.Filled.Sms, contentDescription = null, tint = Color(0xFF2B2418), modifier = Modifier.size(20.dp))
                                "calls" -> Icon(Icons.Filled.Call, contentDescription = null, tint = Color(0xFF2B2418), modifier = Modifier.size(20.dp))
                                else -> Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = Color(0xFF2B2418), modifier = Modifier.size(20.dp))
                            }
                            Text(requirementTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        RestoreStatusChip(
                            if (requirementGranted) "Erteilt" else "Erforderlich",
                            if (requirementGranted) Color(0xFFE4F3E6) else Color(0xFFFCE4E4),
                            if (requirementGranted) Color(0xFF236B35) else Color(0xFFB3261E)
                        )
                    }
                    val requirementDescription = when (selectedModule) {
                        "sms" -> "SynoCourier muss vorübergehend als Standard-SMS-App festgelegt werden, um SMS wiederherzustellen."
                        "calls" -> if (restoreCallWriteDenied) {
                            "Android hat READ_CALL_LOG oder WRITE_CALL_LOG nicht freigegeben. Prüfe unter App-Info → Berechtigungen, ob der Anruflistenzugriff zugelassen werden kann."
                        } else {
                            "Zum Wiederherstellen der Anrufliste benötigt SynoCourier Lese- und Schreibzugriff auf die Anrufliste (READ_CALL_LOG und WRITE_CALL_LOG)."
                        }
                        "signal" -> "Der unter Backup ausgewählte SignalBackups-Ordner muss vorhanden sein und ein gültiger Schreibzugriff bestehen. Prüfe den Ordner unter Backup → Einstellungen."
                        else -> "Der unter Backup ausgewählte WhatsAppBackups-Ordner muss vorhanden sein und ein gültiger Schreibzugriff bestehen. Prüfe den Ordner unter Backup → Einstellungen."
                    }
                    Text(
                        requirementDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    when (selectedModule) {
                        "sms" -> Button(
                            onClick = {
                                if (restoreRoleManager?.isRoleAvailable(RoleManager.ROLE_SMS) == true) {
                                    restoreSmsRoleLauncher.launch(
                                        restoreRoleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
                                    )
                                }
                            },
                            enabled = !requirementGranted && restoreRoleManager?.isRoleAvailable(RoleManager.ROLE_SMS) == true,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Als Standard-SMS-App festlegen") }
                        "calls" -> {
                            if (restoreCallWriteDenied) {
                                Button(
                                    onClick = {
                                        context.startActivity(
                                            Intent(
                                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                android.net.Uri.fromParts("package", context.packageName, null)
                                            )
                                        )
                                    },
                                    enabled = !requirementGranted,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("App-Info öffnen") }
                            } else {
                                Button(
                                    onClick = { restoreCallWriteLauncher.launch(arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG)) },
                                    enabled = !requirementGranted,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Berechtigung testen") }
                            }
                        }
                    }
                    if (selectedModule == "sms" && requirementGranted) {
                        ResetSmsAppWarning("SynoCourier ist jetzt die Standard-SMS-App. Nach der Wiederherstellung musst du wieder deine vorherige SMS-App einstellen. Bis dahin gehen eingehende MMS verloren.")
                    }
                    Button(
                        onClick = { proceedToStart() },
                        enabled = requirementGranted,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Weiter") }
                }
                4 -> {
                    val warningColor = if (restoreMode == "replace") {
                        Color(0xFFB3261E)
                    } else {
                        PermOrange
                    }
                    val warningText = if (selectedModule == "calls") {
                        buildAnnotatedString {
                            append("Bei der Anruflisten-Wiederherstellung werden ausschließlich fehlende Einträge ergänzt. Vorhandene lokale Anrufe bleiben unverändert. Möchtest du die Wiederherstellung wirklich starten?")
                        }
                    } else if (restoreMode == "replace") {
                        buildAnnotatedString {
                            append("Alle Dateien des ausgewählten NAS-Backups werden auf dem Handy ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append("vollständig ersetzt")
                            }
                            append(". Zusätzliche lokale Dateien und andere ${if (selectedModule == "whatsapp") "WhatsApp" else "Signal"}-Backup-Ordner bleiben erhalten. Möchtest du die Wiederherstellung wirklich starten?")
                        }
                    } else {
                        buildAnnotatedString {
                            append("Bei der Methode „Nur fehlende Einträge“ werden ausschließlich fehlende Einträge ergänzt. Vorhandene Daten bleiben unverändert. Möchtest du die Wiederherstellung wirklich starten?")
                        }
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8F1)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RestoreInfoRow("Modul", moduleLabel)
                                RestoreInfoRow(selectedBackupLabel, selectedBackupText)
                                RestoreInfoRow(
                                    "Methode",
                                    restoreMethodLabel
                                )
                            }
                        }
                        RestoreWarningIcon(
                            tint = warningColor,
                            modifier = Modifier.padding(bottom = 12.dp).size(84.dp)
                        )
                        Text(
                            warningText,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 21.dp),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                            color = warningColor,
                            textAlign = TextAlign.Center
                        )
                        RestoreSwipeControl(
                            enabled = countdownDone,
                            countdownValue = countdownValue,
                            progress = swipeProgress,
                            onProgressChange = { swipeProgress = it },
                            onComplete = {
                                restoreProgress = 0f
                                restoreStage = "Vorbereitung …"
                                step = 5
                            }
                        )
                    }
                }
                5 -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8F1)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                RestoreInfoRow("Modul", moduleLabel)
                                RestoreInfoRow(selectedBackupLabel, selectedBackupText)
                                RestoreInfoRow("Methode", restoreMethodLabel)
                            }
                        }
                        OperationProgressPanel(
                            title = "Wiederherstellung läuft",
                            stage = restoreStage,
                            counter = restoreCounter,
                            fraction = restoreProgress
                        )
                        Text(
                            restoreModule?.runningHint(restoreMode == "replace").orEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                6 -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8F1)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RestoreInfoRow("Modul", moduleLabel)
                                RestoreInfoRow(selectedBackupLabel, selectedBackupText)
                                RestoreInfoRow(
                                    "Methode",
                                    restoreMethodLabel
                                )
                            }
                        }
                        Icon(
                            imageVector = if (restoreSuccess) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                            contentDescription = if (restoreSuccess) "Erfolgreich" else "Fehlgeschlagen",
                            tint = if (restoreSuccess) Color(0xFF2E7D32) else Color(0xFFB3261E),
                            modifier = Modifier.padding(bottom = 12.dp).size(76.dp)
                        )
                        Text(
                            restoreResultText,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 21.dp),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                            color = if (restoreSuccess) MaterialTheme.colorScheme.onSurface else Color(0xFFB3261E),
                            textAlign = TextAlign.Center
                        )
                        // SMS: erst zurückstellen („App-Info“), dann ist „Abschließen“ bedienbar.
                        if (smsAppResetPending) {
                            ResetSmsAppWarning(
                                "Stelle jetzt wieder deine vorherige SMS-App ein!",
                                Modifier.padding(bottom = 21.dp),
                                TextAlign.Center
                            )
                        }
                        if (selectedModule == "sms") {
                            Button(
                                onClick = {
                                    context.startActivity(
                                        Intent(
                                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            android.net.Uri.fromParts("package", context.packageName, null)
                                        )
                                    )
                                },
                                enabled = smsAppResetPending,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            ) { Text("App-Info") }
                        }
                        Button(
                            onClick = {
                                step = 0
                                restoreProgress = 0f
                                restoreStage = "Vorbereitung …"
                                selectedModule = ""
                                restoreBackups = emptyList()
                                selectedBackupPaths = emptyList()
                                restoreMode = "merge"
                                countdownDone = false
                                countdownValue = 10
                                swipeProgress = 0f
                            },
                            enabled = !smsAppResetPending,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Abschließen") }
                    }
                }
            }

            Text(
                if (step >= 5) "zurück" else "Zurück",
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(end = 12.dp)
                    .alpha(if (step >= 5) 0.45f else if (step >= 1) 1f else 0.38f)
                    .then(if (step in 1..4) Modifier.clickable { step = if (step == 3 && yearBased) 1 else step - 1 } else Modifier),
                color = if (step >= 5) MaterialTheme.colorScheme.onSurfaceVariant else if (step >= 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

/** Gemeinsame Fortschrittsanzeige für Wiederherstellung und manuelles Backup (gleiches Design). */
@Composable
internal fun RestoreModuleCard(
    modifier: Modifier = Modifier,
    title: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Card(
        modifier = modifier.height(126.dp)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) Color(0xFFE4EAD9) else Color(0xFFECE1CE)
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) Color(0xFF35A853) else Color(0xFFD2C5B1)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            icon()
            Text(
                title,
                style = MaterialTheme.typography.bodySmall,
                color = Color.Black,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
internal fun SignalRestoreIcon(tint: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
        val unit = size.minDimension
        drawCircle(
            color = tint,
            radius = unit * 0.37f,
            center = center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = unit * 0.085f,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                    floatArrayOf(unit * 0.15f, unit * 0.09f)
                )
            )
        )
        drawCircle(color = tint, radius = unit * 0.265f, center = center)
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(unit * 0.31f, unit * 0.68f),
            end = androidx.compose.ui.geometry.Offset(unit * 0.19f, unit * 0.84f),
            strokeWidth = unit * 0.10f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(unit * 0.19f, unit * 0.84f),
            end = androidx.compose.ui.geometry.Offset(unit * 0.22f, unit * 0.65f),
            strokeWidth = unit * 0.10f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
    }
}

@Composable
internal fun WhatsAppRestoreIcon(tint: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val unit = size.minDimension
        val stroke = unit * 0.075f
        val bubble = androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width * 0.20f, size.height * 0.18f)
            quadraticTo(size.width * 0.12f, size.height * 0.18f, size.width * 0.12f, size.height * 0.28f)
            lineTo(size.width * 0.12f, size.height * 0.68f)
            quadraticTo(size.width * 0.12f, size.height * 0.78f, size.width * 0.23f, size.height * 0.78f)
            lineTo(size.width * 0.30f, size.height * 0.78f)
            lineTo(size.width * 0.24f, size.height * 0.91f)
            lineTo(size.width * 0.43f, size.height * 0.78f)
            lineTo(size.width * 0.76f, size.height * 0.78f)
            quadraticTo(size.width * 0.87f, size.height * 0.78f, size.width * 0.87f, size.height * 0.67f)
            lineTo(size.width * 0.87f, size.height * 0.29f)
            quadraticTo(size.width * 0.87f, size.height * 0.18f, size.width * 0.76f, size.height * 0.18f)
            close()
        }
        drawPath(
            path = bubble,
            color = tint,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke)
        )
        val handset = androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width * 0.37f, size.height * 0.34f)
            quadraticTo(size.width * 0.31f, size.height * 0.39f, size.width * 0.38f, size.height * 0.50f)
            quadraticTo(size.width * 0.48f, size.height * 0.66f, size.width * 0.62f, size.height * 0.64f)
            lineTo(size.width * 0.69f, size.height * 0.56f)
            lineTo(size.width * 0.57f, size.height * 0.49f)
            lineTo(size.width * 0.51f, size.height * 0.55f)
            quadraticTo(size.width * 0.43f, size.height * 0.50f, size.width * 0.42f, size.height * 0.43f)
            lineTo(size.width * 0.47f, size.height * 0.37f)
            close()
        }
        drawPath(
            path = handset,
            color = tint,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        )
    }
}

@Composable
internal fun RestoreStatusChip(
    text: String,
    backgroundColor: Color,
    contentColor: Color
) {
    Surface(
        color = backgroundColor,
        contentColor = contentColor,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, contentColor)
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium
        )
    }
}

/** Roter Hinweis (Seiten 4 und 7): Standard-SMS-App muss zurückgestellt werden. */
@Composable
internal fun ResetSmsAppWarning(text: String, modifier: Modifier = Modifier, textAlign: TextAlign = TextAlign.Start) {
    Text(
        text,
        modifier = modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = Color(0xFFB3261E),
        textAlign = textAlign
    )
}

@Composable
internal fun RestoreInfoRow(label: String, value: String) {
    Text(
        "$label: $value",
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodySmall,
        color = Color(0xFF2B2418)
    )
}

@Composable
internal fun RestoreWarningIcon(tint: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val unit = size.minDimension
        val outline = androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width * 0.50f, size.height * 0.12f)
            quadraticTo(size.width * 0.54f, size.height * 0.12f, size.width * 0.56f, size.height * 0.16f)
            lineTo(size.width * 0.88f, size.height * 0.78f)
            quadraticTo(size.width * 0.92f, size.height * 0.86f, size.width * 0.83f, size.height * 0.86f)
            lineTo(size.width * 0.17f, size.height * 0.86f)
            quadraticTo(size.width * 0.08f, size.height * 0.86f, size.width * 0.12f, size.height * 0.78f)
            lineTo(size.width * 0.44f, size.height * 0.16f)
            quadraticTo(size.width * 0.46f, size.height * 0.12f, size.width * 0.50f, size.height * 0.12f)
            close()
        }
        drawPath(
            path = outline,
            color = tint,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = unit * 0.065f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round
            )
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(size.width * 0.50f, size.height * 0.36f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.50f, size.height * 0.60f),
            strokeWidth = unit * 0.075f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawCircle(
            color = tint,
            radius = unit * 0.045f,
            center = androidx.compose.ui.geometry.Offset(size.width * 0.50f, size.height * 0.73f)
        )
    }
}

@Composable
internal fun RestoreSwipeControl(
    enabled: Boolean,
    countdownValue: Int,
    progress: Float,
    onProgressChange: (Float) -> Unit,
    onComplete: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Color(0xFF2B2418)),
        contentAlignment = Alignment.Center
    ) {
        val thumbSize = 54.dp
        val travel = maxWidth - thumbSize - 8.dp
        val travelPx = with(LocalDensity.current) { travel.toPx() }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                if (enabled) "Zum Starten wischen" else countdownValue.toString(),
                color = Color.White,
                style = if (enabled) {
                    MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp)
                } else {
                    MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 4.dp)
                .size(thumbSize)
                .graphicsLayer { translationX = travelPx * progress }
                .clip(CircleShape)
                .background(Color(0xFFFFE6A3))
                .draggable(
                    state = rememberDraggableState { delta ->
                        if (enabled && travelPx > 0f) {
                            onProgressChange((progress + delta / travelPx).coerceIn(0f, 1f))
                        }
                    },
                    orientation = Orientation.Horizontal,
                    enabled = enabled,
                    onDragStopped = {
                        if (progress >= 0.95f) {
                            onProgressChange(1f)
                            onComplete()
                        } else {
                            onProgressChange(0f)
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.ArrowForward,
                contentDescription = "Nach rechts wischen",
                tint = Color(0xFF2B2418),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
internal fun RestoreModeCard(
    selected: Boolean,
    title: String,
    description: String,
    recommended: Boolean,
    symbol: ImageVector,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFFE4EAD9) else Color(0xFFECE1CE)),
        border = androidx.compose.foundation.BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) Color(0xFF35A853) else Color(0xFFD2C5B1)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(symbol, contentDescription = null, tint = Color(0xFF2B2418), modifier = Modifier.size(22.dp))
                Text("  $title", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (recommended) {
                    Surface(
                        color = Color(0xFFE4F3E6),
                        contentColor = Color(0xFF236B35),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF35A853))
                    ) {
                        Text(
                            "Empfohlen",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Box(
                    modifier = Modifier.size(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) Icon(Icons.Filled.CheckCircle, contentDescription = "Ausgewählt", tint = Color(0xFF2E7D32), modifier = Modifier.size(18.dp))
                }
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun RestoreResultRow(label: String, result: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF2E7D32), modifier = Modifier.size(16.dp))
            Text(result, color = Color(0xFF2E7D32), style = MaterialTheme.typography.labelSmall)
        }
    }
}
