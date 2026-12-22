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
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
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
import androidx.compose.foundation.layout.heightIn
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
import de.dasuku.synocourier.backup.modules.RestoreCatalog
import de.dasuku.synocourier.backup.modules.RestoreItem
import de.dasuku.synocourier.backup.modules.RestoreModule
import de.dasuku.synocourier.backup.modules.RestoreModules
import de.dasuku.synocourier.backup.BackupRuntimeSettings
import de.dasuku.synocourier.backup.BackupScheduler
import de.dasuku.synocourier.backup.BackupWorker
import de.dasuku.synocourier.backup.RunCoordinator
import de.dasuku.synocourier.backup.SmsAppReminder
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

private val appBarTitleFontSize = 24.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.rgb(177, 233, 252)
        window.navigationBarColor = android.graphics.Color.rgb(255, 248, 241)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        BackupScheduler.ensureScheduled(this)
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) SmsAppReminder.check(this)
        })
        setContent {
            val ink = Color(0xFF2B2418)
            val sand = Color(0xFFECE1CE)
            val page = Color(0xFFFFF8F1)
            val scheme = lightColorScheme(
                primary = ink,
                onPrimary = Color(0xFFFFE6A3),
                secondary = ink,
                onSecondary = Color.White,
                background = page,
                onBackground = ink,
                surface = Color.White,
                onSurface = ink,
                surfaceVariant = sand,
                onSurfaceVariant = ink,
                outline = ink
            )
            val baseTypography = Typography()
            val appTypography = baseTypography.copy(
                displayLarge = baseTypography.displayLarge.copy(fontSize = 22.sp),
                displayMedium = baseTypography.displayMedium.copy(fontSize = 22.sp),
                displaySmall = baseTypography.displaySmall.copy(fontSize = 22.sp),
                headlineLarge = baseTypography.headlineLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Normal),
                headlineMedium = baseTypography.headlineMedium.copy(fontSize = 22.sp),
                headlineSmall = baseTypography.headlineSmall.copy(fontSize = 22.sp),
                titleLarge = baseTypography.titleLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                titleMedium = baseTypography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                titleSmall = baseTypography.titleSmall.copy(fontSize = 15.sp),
                bodyLarge = baseTypography.bodyLarge.copy(fontSize = 15.sp),
                bodyMedium = baseTypography.bodyMedium.copy(fontSize = 15.sp),
                bodySmall = baseTypography.bodySmall.copy(fontSize = 12.sp),
                labelLarge = baseTypography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                labelMedium = baseTypography.labelMedium.copy(fontSize = 15.sp),
                labelSmall = baseTypography.labelSmall.copy(fontSize = 12.sp)
            )
            MaterialTheme(colorScheme = scheme, typography = appTypography) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    BackupScreen()
                }
            }
        }
    }
}

@Composable
private fun BackupScreen() {
    val context = LocalContext.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val landscapeNavigationInset = WindowInsets.navigationBars.asPaddingValues().calculateEndPadding(LayoutDirection.Ltr)
    val pageHorizontalPadding = if (isLandscape) {
        PaddingValues(start = landscapeNavigationInset, end = 0.dp)
    } else {
        PaddingValues(horizontal = 18.dp)
    }
    // Übersteht einen Neubau der Ansicht; eine gemerkte SMS-Wiederherstellung öffnet beim App-Start Seite 5.
    var currentPage by rememberSaveable { mutableStateOf(1) }
    val freshlyOpened = isFreshlyOpened()
    remember {
        if (freshlyOpened && savedRestoreState(context) != null) currentPage = 5
        true
    }
    // Reihenfolge wie im Menü; gilt auch für das Blättern per Wischgeste.
    val menuPages = listOf(
        "Startseite" to 1,
        "Berechtigungen" to 2,
        "Verbindung" to 3,
        "Backup" to 4,
        "Wiederherstellung" to 5,
        "Log" to 7,
        "Über" to 6
    )
    var swipeDistance by remember { mutableStateOf(0f) }
    val swipeThresholdPx = with(LocalDensity.current) { 60.dp.toPx() }
    var menuExpanded by remember { mutableStateOf(false) }
    BackHandler(enabled = currentPage != 1) { currentPage = 1 }
    val scope = rememberCoroutineScope()
    var logText by remember { mutableStateOf(BackupLog.read(context)) }
    var logStartedAt by remember { mutableStateOf(BackupLog.startedAt(context)) }
    var flowLogText by remember { mutableStateOf(FlowLog.read(context)) }
    val logExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write("=== Ablaufprotokoll ===\n" + FlowLog.read(context) + "\n=== Backup-Protokoll ===\n" + BackupLog.read(context))
                } ?: throw java.io.IOException("Logdatei konnte nicht geschrieben werden.")
            }.onSuccess {
                logText = BackupLog.read(context)
                logStartedAt = BackupLog.startedAt(context)
                android.widget.Toast.makeText(context, "Logdatei gespeichert.", android.widget.Toast.LENGTH_SHORT).show()
            }.onFailure { error ->
                android.widget.Toast.makeText(context, "Logdatei konnte nicht gespeichert werden: " + error.message, android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    val focusManager = LocalFocusManager.current
    val switchColors = SwitchDefaults.colors(
        uncheckedThumbColor = Color(0xFF2B2418),
        uncheckedTrackColor = Color(0xFFE2D4B5),
        uncheckedBorderColor = Color(0xFF2B2418),
        disabledUncheckedThumbColor = Color(0xFF2B2418),
        disabledUncheckedTrackColor = Color(0xFFE2D4B5),
        disabledUncheckedBorderColor = Color(0xFF2B2418),
        disabledCheckedTrackColor = Color(0xFFE2D4B5),
        disabledCheckedBorderColor = Color(0xFF2B2418)
    )
    val roleManager = remember { context.getSystemService(RoleManager::class.java) }
    val runtimePermissions = remember {
        buildList {
            add(Manifest.permission.READ_SMS)
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT >= 37) add("android.permission.ACCESS_LOCAL_NETWORK")
        }.toTypedArray()
    }
    var requestedRuntimePermissions by remember {
        mutableStateOf(
            AppSettings.requestedRuntimePermissions(context)
        )
    }

    val initialConfig = remember {
        runCatching { CredentialVault.load(context) }.getOrNull()
    }
    var savedConfig by remember { mutableStateOf(initialConfig) }

    val initialUri = remember { runCatching { URI(initialConfig?.nasUrl.orEmpty()) }.getOrNull() }
    var nasHost by remember { mutableStateOf(initialUri?.host ?: "") }
    var nasPort by remember { mutableStateOf((initialUri?.port?.takeIf { it > 0 } ?: 5001).toString()) }
    var username by remember { mutableStateOf(initialConfig?.username ?: "") }
    var storedPassword by remember { mutableStateOf(initialConfig?.password.orEmpty()) }
    var passwordDraft by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordFocused by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }
    var showDeletePasswordDialog by remember { mutableStateOf(false) }
    var showDeleteFingerprintDialog by remember { mutableStateOf(false) }
    var showResetNasDialog by remember { mutableStateOf(false) }
    var callLogModuleEnabled by remember { mutableStateOf(AppSettings.isCallLogEnabled(context)) }
    var smsModuleEnabled by remember { mutableStateOf(AppSettings.isSmsEnabled(context)) }
    var signalModuleEnabled by remember { mutableStateOf(AppSettings.isSignalEnabled(context)) }
    var whatsappModuleEnabled by remember { mutableStateOf(AppSettings.isWhatsAppEnabled(context)) }
    var notifySuccess by remember { mutableStateOf(AppSettings.notifySuccess(context)) }
    var notifyFailure by remember { mutableStateOf(AppSettings.notifyFailure(context)) }
    var notifyRights by remember { mutableStateOf(AppSettings.notifyRights(context)) }
    var notifyStale by remember { mutableStateOf(AppSettings.notifyStale(context)) }
    var signalFolderDisplay by remember {
        mutableStateOf(AppSettings.signalFolderDisplay(context) ?: "Nicht ausgewählt")
    }
    val signalFolderValid = signalFolderDisplay.trimEnd('/').substringAfterLast('/') == "SignalBackups"
    val signalFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                val documentId = DocumentsContract.getTreeDocumentId(uri)
                val relativePath = documentId.substringAfter(':', documentId).trim('/')
                val selectedFolderDisplay = if (relativePath.isBlank()) "/" else "/$relativePath"
                signalFolderDisplay = selectedFolderDisplay
                val selectedFolderValid = selectedFolderDisplay.trimEnd('/').substringAfterLast('/') == "SignalBackups"
                if (!selectedFolderValid && signalModuleEnabled) {
                    signalModuleEnabled = false
                    AppSettings.setSignalEnabled(context, false)
                }
                FlowLog.event(context, "EINSTELLUNG", "Signal-Ordner gewählt: $selectedFolderDisplay (${if (selectedFolderValid) "gültig" else "ungültig"})")
                AppSettings.setSignalFolder(context, uri.toString(), selectedFolderDisplay)
            }
        }
    }
    var whatsappFolderDisplay by remember {
        mutableStateOf(AppSettings.whatsappFolderDisplay(context) ?: "Nicht ausgewählt")
    }
    val whatsappFolderValid = whatsappFolderDisplay.trimEnd('/').substringAfterLast('/') == "WhatsAppBackups"
    val whatsappFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                val documentId = DocumentsContract.getTreeDocumentId(uri)
                val relativePath = documentId.substringAfter(':', documentId).trim('/')
                val selectedFolderDisplay = if (relativePath.isBlank()) "/" else "/$relativePath"
                whatsappFolderDisplay = selectedFolderDisplay
                val selectedFolderValid = selectedFolderDisplay.trimEnd('/').substringAfterLast('/') == "WhatsAppBackups"
                if (!selectedFolderValid && whatsappModuleEnabled) {
                    whatsappModuleEnabled = false
                    AppSettings.setWhatsAppEnabled(context, false)
                }
                FlowLog.event(context, "EINSTELLUNG", "WhatsApp-Ordner gewählt: $selectedFolderDisplay (${if (selectedFolderValid) "gültig" else "ungültig"})")
                AppSettings.setWhatsAppFolder(context, uri.toString(), selectedFolderDisplay)
            }
        }
    }
    var targetPath by remember {
        mutableStateOf(initialConfig?.targetPath?.takeIf { it.isNotBlank() } ?: "/home")
    }
    var showNasFolderPicker by remember { mutableStateOf(false) }
    var nasTargetState by remember {
        mutableStateOf(
            AppSettings.nasTargetState(
                context,
                if (initialConfig != null) AppSettings.NasTargetState.CONFIRMED else AppSettings.NasTargetState.NONE
            )
        )
    }
    val nasTargetConfirmed = nasTargetState == AppSettings.NasTargetState.CONFIRMED
    var certPin by remember { mutableStateOf(initialConfig?.certPin ?: "") }
    var acceptSelfSignedCertificates by remember { mutableStateOf(initialConfig?.acceptSelfSignedCertificates ?: false) }
    val initialSchedule = remember { AppSettings.schedule(context) }
    var hourText by remember { mutableStateOf(initialSchedule.hour.toString()) }
    var minuteText by remember {
        mutableStateOf(initialSchedule.minute.toString().padStart(2, '0'))
    }
    var requireCharging by remember { mutableStateOf(initialSchedule.requireCharging) }
    var deviceIsCharging by remember {
        mutableStateOf(
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                ?.let { it == BatteryManager.BATTERY_STATUS_CHARGING || it == BatteryManager.BATTERY_STATUS_FULL }
                ?: false
        )
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: android.content.Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_POWER_CONNECTED -> deviceIsCharging = true
                    Intent.ACTION_POWER_DISCONNECTED -> deviceIsCharging = false
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                        deviceIsCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                            status == BatteryManager.BATTERY_STATUS_FULL
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        context.registerReceiver(receiver, filter, android.content.Context.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    var securityText by remember {
        mutableStateOf(
            runCatching { CredentialVault.securityLevel() }
                .getOrDefault("Noch kein Android-Keystore-Schlüssel angelegt")
        )
    }
    // Alle Berechtigungs-Rohwerte kommen ausschließlich aus Requirements.readPermissions.
    var permissionState by remember { mutableStateOf(Requirements.readPermissions(context)) }
    val smsPermissionGranted = permissionState.sms
    val callLogPermissionGranted = permissionState.callLog
    val exactAlarmPermissionGranted = permissionState.exactAlarm
    val notificationPermissionGranted = permissionState.notifications
    val localNetworkGranted = permissionState.localNetwork
    // Rein informative Statuswerte für den Berechtigungsbildschirm (Block „Wiederherstellung“).
    // Sie werden nicht für Freigabe- oder Pflichtprüfungen verwendet.
    val permissionDisplayDefaultSmsAppSelected = permissionState.defaultSmsApp
    val permissionDisplayWriteCallLogGranted = permissionState.writeCallLog
    var dailyEnabled by remember { mutableStateOf(BackupRuntimeSettings.isAutoEnabled(context)) }
    var backupExecutionMode by remember { mutableStateOf(AppSettings.executionMode(context)) }
    var busy by remember { mutableStateOf(false) }
    // Fortschritt des manuellen Backups (vom BackupWorker gemeldet).
    var backupProgressFraction by remember { mutableStateOf(0f) }
    var backupProgressPhase by remember { mutableStateOf("") }
    var backupProgressDetail by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var nasFeedback by remember { mutableStateOf("") }
    var connectionTestSuccessful by remember {
        mutableStateOf(initialConfig != null && CredentialVault.hasSuccessfulConnectionTest(context))
    }
    var connectionTestAt by remember { mutableStateOf(CredentialVault.connectionTestAt(context)) }
    var nasContactAt by remember { mutableStateOf(CredentialVault.lastNasContactAt(context)) }
    var nasContactOk by remember { mutableStateOf(CredentialVault.lastNasContactOk(context)) }
    var nasValidationMessage by remember { mutableStateOf("") }
    var scheduleBusy by remember { mutableStateOf(false) }
    var backgroundRequirementsGranted by remember { mutableStateOf<Boolean?>(null) }
    var backgroundRequirementsInitialized by remember { mutableStateOf(false) }
    var writeCallLogRevocationPending by remember { mutableStateOf(false) }
    // Pflicht-/Optional-Regel und Freigabe ausschließlich über PermissionStatusManager.
    val requirementInput = RequirementInput(
        smsModuleEnabled = smsModuleEnabled,
        callLogModuleEnabled = callLogModuleEnabled,
        exactModeSelected = backupExecutionMode == AppSettings.MODE_EXACT,
        permissions = permissionState,
        backgroundGranted = backgroundRequirementsGranted
    )
    val dashboardPermissionStatus = PermissionStatusManager.evaluate(requirementInput)
    val requiredBackupPermissionsGranted = PermissionStatusManager.requiredGranted(requirementInput)
    val autoBackupAvailability = BackupRuntimeSettings.evaluateAutoBackupAvailability(
        hasEnabledModules = callLogModuleEnabled || smsModuleEnabled || signalModuleEnabled || whatsappModuleEnabled,
        requiredPermissionsGranted = requiredBackupPermissionsGranted,
        nasConfirmed = connectionTestSuccessful && nasTargetConfirmed
    )
    // Anzeige „Zeitplan aktiv“ aus UI-Zustand (kein blockierender Android-Aufruf im Main-Thread).
    val scheduleActive = dailyEnabled && if (backgroundRequirementsInitialized) {
        autoBackupAvailability.isAvailable
    } else {
        !BackupRuntimeSettings.isAutoSuspended(context)
    }
    val lifecycleOwner = context as? LifecycleOwner
    val hasRequestableRuntimePermissions = runtimePermissions.any { permission ->
        !Requirements.isGranted(context, permission) &&
            (permission !in requestedRuntimePermissions ||
                (context as? Activity)?.shouldShowRequestPermissionRationale(permission) == true)
    }

    var lastPermissionLine by remember { mutableStateOf("") }
    fun refreshPermissionStatus(): PermissionState {
        val current = Requirements.readPermissions(context)
        permissionState = current
        val permissionLine = "SMS=${current.sms}, Anrufliste=${current.callLog}, " +
            "Benachrichtigungen=${current.notifications}, Lokales Netzwerk=${current.localNetwork}, " +
            "Exaktalarm=${current.exactAlarm}"
        if (permissionLine != lastPermissionLine) {
            FlowLog.event(context, "BERECHTIGUNG", "Status: $permissionLine")
            lastPermissionLine = permissionLine
        }
        return current
    }

    suspend fun refreshBackgroundRequirements() {
        backgroundRequirementsGranted = withContext(Dispatchers.IO) {
            BackupRuntimeSettings.areBackgroundRequirementsGranted(context)
        }
        backgroundRequirementsInitialized = true
    }

    LaunchedEffect(Unit) {
        FlowLog.event(context, "APP", "App gestartet")
        FlowLog.event(context, "SYSTEM", de.dasuku.synocourier.backup.SystemDiagnostics.describe(context))
        scope.launch(Dispatchers.IO) {
            runCatching { de.dasuku.synocourier.backup.SystemDiagnostics.recheckBlockedDataStatus(context, "App-Start") }
        }
        refreshPermissionStatus()
        refreshBackgroundRequirements()
    }

    LaunchedEffect(
        autoBackupAvailability.isAvailable,
        dailyEnabled,
        backgroundRequirementsInitialized
    ) {
        if (!backgroundRequirementsInitialized) return@LaunchedEffect
        // Abgleich Zeitplan ↔ Freigabe ausschließlich im Scheduler (läuft auch ohne geöffnete App im Worker).
        scheduleBusy = true
        try {
            withContext(Dispatchers.IO) { BackupScheduler.reconcile(context) }
        } catch (_: Exception) {
            // Die Nutzereinstellung bleibt unverändert; der Worker prüft beim nächsten Termin erneut.
        } finally {
            scheduleBusy = false
        }
    }

    val appVersion = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "unbekannt"
    }

    // Restsekunden bis zum nächsten erlaubten Verbindungstest (Schutz vor Sperre durch das NAS).
    var testLockSeconds by remember { mutableStateOf(0) }
    LaunchedEffect(testLockSeconds) {
        if (testLockSeconds > 0) {
            kotlinx.coroutines.delay(1000)
            testLockSeconds--
        }
    }

    LaunchedEffect(saving) {
        if (saving) {
            kotlinx.coroutines.delay(1400)
            saving = false
        }
    }
    var status by remember {
        mutableStateOf(
            BackupRuntimeSettings.lastRunMessage(context).ifBlank {
                "Noch kein Backup ausgeführt."
            }
        )
    }
    var lastRunAt by remember { mutableStateOf(BackupRuntimeSettings.lastRunAt(context)) }
    var noticeText by remember { mutableStateOf(BackupRuntimeSettings.noticeText(context)) }
    var noticeAt by remember { mutableStateOf(BackupRuntimeSettings.noticeAt(context)) }
    var lastRunOk by remember { mutableStateOf(BackupRuntimeSettings.lastRunOk(context)) }
    var lastRunCancelled by remember { mutableStateOf(BackupRuntimeSettings.lastRunCancelled(context)) }
    val lastRunPartial = remember(lastRunAt) { BackupRuntimeSettings.lastRunPartial(context) }
    var backupCancelRequested by remember { mutableStateOf(false) }


    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
            refreshPermissionStatus()
            backgroundRequirementsInitialized = false
            scope.launch { refreshBackgroundRequirements() }
            connectionTestSuccessful = CredentialVault.hasSuccessfulConnectionTest(context)
            connectionTestAt = CredentialVault.connectionTestAt(context)
            nasContactAt = CredentialVault.lastNasContactAt(context)
            nasContactOk = CredentialVault.lastNasContactOk(context)
            dailyEnabled = BackupRuntimeSettings.isAutoEnabled(context)
            lastRunAt = BackupRuntimeSettings.lastRunAt(context)
            noticeText = BackupRuntimeSettings.noticeText(context)
            noticeAt = BackupRuntimeSettings.noticeAt(context)
            lastRunOk = BackupRuntimeSettings.lastRunOk(context)
            lastRunCancelled = BackupRuntimeSettings.lastRunCancelled(context)
            status = BackupRuntimeSettings.lastRunMessage(context).ifBlank { "Noch kein Backup ausgeführt." }
            logText = BackupLog.read(context)
        }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }
    // Ergebnisse von Worker-Läufen (geplant/Exaktzeit) sofort übernehmen, ohne App-Neustart.
    var externalBackupRunning by remember { mutableStateOf(RunCoordinator.running() == RunCoordinator.BACKUP) }
    DisposableEffect(Unit) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            nasContactAt = CredentialVault.lastNasContactAt(context)
            nasContactOk = CredentialVault.lastNasContactOk(context)
            lastRunAt = BackupRuntimeSettings.lastRunAt(context)
            lastRunOk = BackupRuntimeSettings.lastRunOk(context)
            lastRunCancelled = BackupRuntimeSettings.lastRunCancelled(context)
            noticeText = BackupRuntimeSettings.noticeText(context)
            noticeAt = BackupRuntimeSettings.noticeAt(context)
            dailyEnabled = BackupRuntimeSettings.isAutoEnabled(context)
            if (!busy) status = BackupRuntimeSettings.lastRunMessage(context).ifBlank { "Noch kein Backup ausgeführt." }
            logText = BackupLog.read(context)
        }
        BackupRuntimeSettings.registerChangeListener(context, listener)
        onDispose { BackupRuntimeSettings.unregisterChangeListener(context, listener) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            externalBackupRunning = RunCoordinator.running() == RunCoordinator.BACKUP
            kotlinx.coroutines.delay(1000)
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val current = refreshPermissionStatus()
        status = when {
            !current.callLog -> "Die Anruflistenberechtigung wurde nicht erteilt."
            !current.localNetwork -> "Zugriff auf Geräte in der Nähe wurde nicht freigegeben."
            !current.notifications -> "Benachrichtigungen sind noch nicht erlaubt."
            else -> "Alle anforderbaren Berechtigungen wurden erteilt."
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val current = refreshPermissionStatus()
        status = if (result.resultCode == Activity.RESULT_OK && current.defaultSmsApp) {
            "SynoCourier ist jetzt als Standard-SMS-App ausgewählt."
        } else {
            "Die Auswahl als Standard-SMS-App wurde nicht abgeschlossen."
        }
    }

    fun currentConfig(): BackupConfig = BackupConfig(
        nasUrl = "https://" + nasHost.trim().removePrefix("https://").removeSuffix("/") + ":" + (nasPort.toIntOrNull() ?: 5001),
        username = username.trim(),
        password = passwordDraft.ifEmpty { storedPassword },
        targetPath = targetPath.trim(),
        certPin = certPin.trim(),
        acceptSelfSignedCertificates = acceptSelfSignedCertificates
    )

    fun validatedConfig(): BackupConfig {
        require(nasHost.isNotBlank()) { "Die NAS-Domain fehlt." }
        val port = nasPort.toIntOrNull()
        require(port != null && port in 1..65535) { "Der NAS-Port fehlt oder ist ungültig." }
        require(username.isNotBlank()) { "Der DSM-Benutzername fehlt." }
        val config = currentConfig()
        require(config.password.isNotBlank()) { "Das NAS-Passwort fehlt." }
        return config.also { it.validate() }
    }

    fun nasValidationError(): String? = runCatching {
        require(nasHost.isNotBlank()) { "Die NAS-Domain fehlt." }
        val port = nasPort.toIntOrNull()
        require(port != null && port in 1..65535) { "Der NAS-Port fehlt oder ist ungültig." }
        require(username.isNotBlank()) { "Der DSM-Benutzername fehlt." }
        require((passwordDraft.isNotBlank() || storedPassword.isNotBlank())) { "Das NAS-Passwort fehlt." }
        currentConfig().validate()
    }.exceptionOrNull()?.message

    fun hasRequiredNasFields(): Boolean = nasValidationError() == null

    fun updateNasValidationMessage() {
        nasValidationMessage = nasValidationError().orEmpty()
    }

    fun clearTransientNasFeedback() {
        if (nasFeedback.contains("gespeichert", ignoreCase = true) ||
            nasFeedback.contains("gelöscht", ignoreCase = true) ||
            nasFeedback.contains("zurückgesetzt", ignoreCase = true) ||
            nasFeedback.contains("entfernt", ignoreCase = true)) nasFeedback = ""
    }

    fun onNasFieldFocusLost() {
        clearTransientNasFeedback()
        updateNasValidationMessage()
    }

    fun resetNasConfig() {
        FlowLog.event(context, "EINSTELLUNG", "NAS-Konfiguration zurückgesetzt")
        CredentialVault.clearAll(context)
        AppSettings.clearSchedule(context)
        BackupScheduler.cancel(context)
        nasHost = ""
        nasPort = "5001"
        username = ""
        storedPassword = ""
        passwordDraft = ""
        passwordInput = ""
        passwordFocused = false
        passwordVisible = false
        targetPath = "/home"
        nasTargetState = AppSettings.NasTargetState.NONE
        AppSettings.setNasTargetState(context, AppSettings.NasTargetState.NONE)
                certPin = ""
        acceptSelfSignedCertificates = false
        hourText = "3"
        minuteText = "00"
        requireCharging = false
        dailyEnabled = false
        savedConfig = null
        securityText = "Noch nicht initialisiert"
        connectionTestSuccessful = false
        connectionTestAt = 0L
        focusManager.clearFocus()
        nasFeedback = "Alle gespeicherten Einstellungen und Session-Cookies wurden gelöscht."
        nasValidationMessage = "Die NAS-Domain fehlt."
        showResetNasDialog = false
        showDeletePasswordDialog = false
        showDeleteFingerprintDialog = false
    }

    val nasInputValid = hasRequiredNasFields()
    val nasConfigValid = connectionTestSuccessful

    fun hasUnsavedNasChanges(): Boolean =
        savedConfig == null || currentConfig() != savedConfig
    // Gespeichert, aber seit dem Speichern noch nie getestet → Hinweis rot + „Testen“ schimmert.
    val connectionTestPending = savedConfig != null && !hasUnsavedNasChanges() && connectionTestAt == 0L

    fun saveConfig(): BackupConfig {
        val config = validatedConfig()
        // Alle alten Sitzungen verwerfen, damit ein früherer Benutzer nicht ohne Passwort weiterläuft.
        CredentialVault.clearAllSessions(context)
        securityText = CredentialVault.save(context, config, invalidateConnectionTest = true)
        FlowLog.event(context, "EINSTELLUNG", "NAS-Einstellungen gespeichert (${config.nasUrl}), Verbindungstest zurückgesetzt")
        storedPassword = config.password
        passwordDraft = ""
        passwordInput = ""
        passwordVisible = false
        passwordFocused = false
        savedConfig = config
        connectionTestSuccessful = false
        connectionTestAt = 0L
        // Zielordner muss nach neuen Zugangsdaten erneut bestätigt werden (nie gewählt bleibt nie gewählt).
        if (nasTargetState == AppSettings.NasTargetState.CONFIRMED) nasTargetState = AppSettings.NasTargetState.NEEDS_CONFIRM
        AppSettings.setNasTargetState(context, nasTargetState)
        // Automatisches Backup bleibt eingeschaltet, ist aber über die zentrale Freigabe gesperrt
        // (NAS_NOT_CONFIRMED), bis Test + Zielordner-Bestätigung erfolgt sind.
        nasFeedback = "Einstellungen gespeichert. Bitte Verbindung testen."
        return config
    }

    /** Zeitplan liegt in AppSettings (nicht mehr im Vault); NAS-Zugang wird nur gespeichert, falls noch keiner existiert. */
    /** Uhrzeit/Laden nur lokal merken (auch ohne gültige NAS-Verbindung). */
    fun saveScheduleOnly() {
        val schedule = AppSettings.Schedule(
            hour = hourText.toIntOrNull() ?: -1,
            minute = minuteText.toIntOrNull() ?: -1,
            requireCharging = requireCharging
        )
        if (AppSettings.schedule(context) != schedule) {
            AppSettings.setSchedule(context, schedule)
            FlowLog.event(context, "EINSTELLUNG", "Zeitplan gespeichert: ${schedule.hour}:${schedule.minute.toString().padStart(2, '0')} Uhr, nur beim Laden=${schedule.requireCharging}")
        }
    }

    fun showPlanningFailed() {
        android.widget.Toast.makeText(
            context,
            "Termin konnte nicht geplant werden. Automatisches Backup wurde ausgeschaltet.",
            android.widget.Toast.LENGTH_LONG
        ).show()
    }

    /** Geänderte Zeitplan-Einstellung übernehmen; betrifft nur geplante, nie laufende Backups. */
    fun replanBackup() {
        scope.launch {
            scheduleBusy = true
            try {
                val planned = withContext(Dispatchers.IO) { BackupScheduler.reschedule(context) }
                dailyEnabled = BackupRuntimeSettings.isAutoEnabled(context)
                if (!planned) showPlanningFailed()
            } finally {
                scheduleBusy = false
            }
        }
    }

    fun saveScheduleConfig(): BackupConfig {
        val config = savedConfig ?: validatedConfig().also {
            securityText = CredentialVault.save(context, it)
            savedConfig = it
        }
        val schedule = AppSettings.Schedule(
            hour = hourText.toIntOrNull() ?: -1,
            minute = minuteText.toIntOrNull() ?: -1,
            requireCharging = requireCharging
        )
        val previous = AppSettings.schedule(context)
        AppSettings.setSchedule(context, schedule)
        if (previous != schedule) {
            FlowLog.event(context, "EINSTELLUNG", "Zeitplan gespeichert: ${schedule.hour}:${schedule.minute.toString().padStart(2, '0')} Uhr, nur beim Laden=${schedule.requireCharging}")
        }
        return config
    }

    fun requestRuntimePermissions() {
        val updatedRequestedPermissions = (requestedRuntimePermissions + runtimePermissions.toSet()).toMutableSet()
        AppSettings.setRequestedRuntimePermissions(context, updatedRequestedPermissions)
        requestedRuntimePermissions = updatedRequestedPermissions
        FlowLog.event(context, "BERECHTIGUNG", "Anforderung gestartet: ${runtimePermissions.joinToString { it.substringAfterLast('.') }}")
        permissionLauncher.launch(runtimePermissions)
    }

    fun testConnection() {
        if (busy || testLockSeconds > 0) return
        FlowLog.event(context, "AKTION", "Verbindungstest gestartet")
        focusManager.clearFocus()
        if (hasUnsavedNasChanges()) {
            nasFeedback = "Bitte zuerst die geänderten NAS-Einstellungen speichern."
            return
        }
        if (Build.VERSION.SDK_INT >= 37 && !localNetworkGranted) {
            nasFeedback = "Berechtigung für lokale Netzwerkgeräte fehlt. Bitte auf der Seite „Berechtigungen“ den Zugriff freigeben."
            return
        }
        val config = try {
            currentConfig().also { it.validate() }
        } catch (e: Exception) {
            connectionTestSuccessful = false
            CredentialVault.setSuccessfulConnectionTest(context, false)
            connectionTestAt = 0L
            nasFeedback = "Fehler: " + (e.message ?: "Bitte prüfe die NAS-Einstellungen.")
            return
        }

        scope.launch {
            busy = true
            nasFeedback = "Verbindungstest läuft ..."
            try {
                val result = kotlinx.coroutines.withTimeout(15_000) {
                    withContext(Dispatchers.IO) {
                        BackupManager.testConnection(context, config)
                    }
                }
                connectionTestSuccessful = true
                FlowLog.event(context, "AKTION", "Verbindungstest erfolgreich")
                CredentialVault.recordConnectionTest(context, true)
                connectionTestAt = CredentialVault.connectionTestAt(context)
                nasContactAt = connectionTestAt
                nasContactOk = true
                nasFeedback = result.message
            } catch (e: Exception) {
                connectionTestSuccessful = false
                FlowLog.event(context, "AKTION", "Verbindungstest fehlgeschlagen: ${e.message.orEmpty().take(200)}")
                CredentialVault.recordConnectionTest(context, false)
                connectionTestAt = CredentialVault.connectionTestAt(context)
                nasContactAt = connectionTestAt
                nasContactOk = false
                nasFeedback = if (e is kotlinx.coroutines.TimeoutCancellationException) {
                    "Fehler: Zeitüberschreitung – die NAS hat innerhalb von 15 Sekunden nicht geantwortet."
                } else {
                    "Fehler: " + (e.message ?: "Verbindungstest fehlgeschlagen.")
                }
            } finally {
                testLockSeconds = 5
                busy = false
            }
        }
    }

    fun runBackupNow() {
        backupProgressFraction = 0f
        backupProgressPhase = ""
        backupProgressDetail = "Backup wird vorbereitet ..."
        FlowLog.event(context, "AKTION", "Manuelles Backup angefordert (Module: " +
            listOfNotNull(
                "Anrufe".takeIf { callLogModuleEnabled }, "SMS".takeIf { smsModuleEnabled }, "Signal".takeIf { signalModuleEnabled }, "WhatsApp".takeIf { whatsappModuleEnabled }
            ).ifEmpty { listOf("keine") }.joinToString() + ")")
        if (!callLogModuleEnabled && !smsModuleEnabled && !signalModuleEnabled && !whatsappModuleEnabled) {
            status = "Kein Backup-Modul aktiviert. Es wurde nichts gesichert."
            return
        }
        if (Build.VERSION.SDK_INT >= 37 && !localNetworkGranted) {
            status = "Für den Zugriff auf die NAS im WLAN wird „Geräte in der Nähe“ benötigt. Bitte auf der Seite „Berechtigungen“ den Zugriff freigeben."
            return
        }
        if (callLogModuleEnabled && !callLogPermissionGranted) {
            status = "Die Anruflistenberechtigung fehlt. Bitte auf der Seite „Berechtigungen“ den Zugriff freigeben."
            return
        }
        if (smsModuleEnabled && !smsPermissionGranted) {
            status = "Die SMS-Berechtigung muss manuell in den Android-App-Einstellungen freigegeben werden."
            return
        }

        try {
            saveScheduleConfig()
        } catch (e: Exception) {
            status = e.message ?: "Einstellungen konnten nicht gespeichert werden."
            return
        }

        scope.launch {
            busy = true
            status = "Backup wird vorbereitet und zur NAS übertragen ..."
            try {
                // Ausführung im BackupWorker (gleicher Weg wie automatisch); Ergebnis, Log und
                // Benachrichtigung schreibt ausschließlich der Worker.
                withContext(Dispatchers.IO) { BackupScheduler.runNow(context) }
                val finished = WorkManager.getInstance(context)
                    .getWorkInfosForUniqueWorkFlow(BackupScheduler.MANUAL_NAME)
                    .onEach { infos ->
                        val progress = infos.lastOrNull()?.progress ?: return@onEach
                        val fraction = progress.getFloat(BackupWorker.KEY_PROGRESS_FRACTION, -1f)
                        if (fraction >= 0f) backupProgressFraction = fraction
                        progress.getString(BackupWorker.KEY_PROGRESS_PHASE)?.let { backupProgressPhase = it }
                        progress.getString(BackupWorker.KEY_PROGRESS_DETAIL)?.let { backupProgressDetail = it }
                    }
                    .first { infos -> infos.isNotEmpty() && infos.all { it.state.isFinished } }
                val output = finished.lastOrNull()?.outputData
                val skipped = output?.getBoolean(BackupWorker.KEY_SKIPPED, false) == true
                status = if (skipped) {
                    output?.getString(BackupWorker.KEY_MESSAGE).orEmpty()
                } else {
                    BackupRuntimeSettings.lastRunMessage(context)
                }
                lastRunAt = BackupRuntimeSettings.lastRunAt(context)
                lastRunOk = BackupRuntimeSettings.lastRunOk(context)
                lastRunCancelled = BackupRuntimeSettings.lastRunCancelled(context)
                nasContactAt = CredentialVault.lastNasContactAt(context)
                nasContactOk = CredentialVault.lastNasContactOk(context)
                FlowLog.event(context, "AKTION", "Manuelles Backup beendet: ${if (skipped) "übersprungen" else if (lastRunOk) "erfolgreich" else "fehlgeschlagen"}")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                status = e.message ?: "Backup konnte nicht gestartet werden."
            } finally {
                logText = BackupLog.read(context)
                logStartedAt = BackupLog.startedAt(context)
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxSize().navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Surface(
            color = Color(0xFFB1E9FC),
            modifier = Modifier.fillMaxWidth()
                .background(Color(0xFFB1E9FC))
                .statusBarsPadding()
        ) {
            Row(Modifier.fillMaxWidth().padding(pageHorizontalPadding).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painter = painterResource(id = R.drawable.ic_synocourier_logo), contentDescription = "SynoCourier", modifier = Modifier.size(48.dp))
                Box(
                    modifier = Modifier.weight(1f).height(48.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        // Zweiteiliger Schriftzug im Stil des Synology-Logos.
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = Color(0xFF5C666D), fontWeight = FontWeight.Black)) { append("Syno") }
                            withStyle(SpanStyle(color = Color(0xFF111111), fontWeight = FontWeight.Medium)) { append("Courier") }
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = appBarTitleFontSize),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Filled.Menu, contentDescription = "Menü", tint = Color(0xFF173344)) }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        menuPages.forEach { (label, page) ->
                            DropdownMenuItem(text = { Text(label) }, leadingIcon = { Icon(menuIconFor(page), contentDescription = null, tint = Color(0xFF2B2418)) }, onClick = { currentPage = page; menuExpanded = false; focusManager.clearFocus() })
                        }
                    }
                }
            }
        }
        AnimatedContent(
            targetState = currentPage,
            modifier = Modifier.weight(1f).fillMaxWidth().background(Color(0xFFFFF8F1)),
            transitionSpec = {
                // Richtung nach Menü-Reihenfolge: vorwärts von rechts herein, rückwärts von links.
                val forward = menuPages.indexOfFirst { it.second == targetState } >
                    menuPages.indexOfFirst { it.second == initialState }
                val spec = tween<IntOffset>(durationMillis = 400)
                (slideInHorizontally(spec) { width -> if (forward) width else -width })
                    .togetherWith(slideOutHorizontally(spec) { width -> if (forward) -width else width })
            },
            label = "Seitenwechsel"
        ) { page ->
        Column(
            Modifier.fillMaxSize()
                .background(Color(0xFFFFF8F1))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { focusManager.clearFocus() }
                .draggable(
                    state = rememberDraggableState { delta -> swipeDistance += delta },
                    orientation = Orientation.Horizontal,
                    onDragStarted = { swipeDistance = 0f },
                    onDragStopped = {
                        val index = menuPages.indexOfFirst { it.second == currentPage }
                        val target = when {
                            swipeDistance <= -swipeThresholdPx -> index + 1
                            swipeDistance >= swipeThresholdPx -> index - 1
                            else -> index
                        }
                        if (target != index && target in menuPages.indices) {
                            focusManager.clearFocus()
                            currentPage = menuPages[target].second
                        }
                        swipeDistance = 0f
                    }
                )
                .verticalScroll(rememberScrollState())
                .padding(pageHorizontalPadding).padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (page == 1) {
                Text(
                    "Android Backup-App",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    "Anrufliste und Messenger-Backup automatisch auf ein Synology NAS sichern.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PageTitle("Übersicht", 1)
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
                        val dashboardError = Color(0xFFB3261E)
                        Text(
                            "App-Berechtigungen",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        val permissionStatusColor = when (dashboardPermissionStatus) {
                            PermissionStatusManager.Status.REQUIRED_MISSING -> dashboardError
                            PermissionStatusManager.Status.ALL_GRANTED -> Color(0xFF2E7D32)
                            PermissionStatusManager.Status.OPTIONAL_MISSING -> PermOrange
                        }
                        Text(
                            when (dashboardPermissionStatus) {
                                PermissionStatusManager.Status.REQUIRED_MISSING -> "Berechtigungen fehlen"
                                PermissionStatusManager.Status.ALL_GRANTED -> "Alle Berechtigungen vorhanden"
                                PermissionStatusManager.Status.OPTIONAL_MISSING -> "Notwendige Berechtigungen vorhanden"
                            },
                            color = permissionStatusColor,
                            style = MaterialTheme.typography.bodyMedium
                        )

                        Spacer(Modifier.height(8.dp))
                        Text("Synology NAS", style = MaterialTheme.typography.titleMedium)
                        // Ohne gültigen Test immer rot; sonst letzter NAS-Kontakt (Test, Backup, Ordnerauswahl).
                        val nasOk = connectionTestSuccessful && (nasContactAt == 0L || nasContactOk)
                        val nasAt = if (connectionTestSuccessful) maxOf(nasContactAt, connectionTestAt) else 0L
                        DashboardResultLine(
                            "Verbindungstest: ",
                            nasOk,
                            if (nasAt > 0L) formatTimestamp(nasAt) else "nicht getestet"
                        )

                        Spacer(Modifier.height(8.dp))
                        Text("Backup-Module", style = MaterialTheme.typography.titleMedium)
                        listOf(
                            "Anrufliste" to callLogModuleEnabled,
                            "SMS" to smsModuleEnabled,
                            "Signal" to signalModuleEnabled,
                            "WhatsApp" to whatsappModuleEnabled
                        ).forEach { (label, enabled) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    if (enabled) "✓" else "✕",
                                    color = if (enabled) Color(0xFF2E7D32) else dashboardError,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Text("Backup-Zeitplan", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (scheduleActive) "Aktiviert (täglich ${hourText.padStart(2, '0')}:${minuteText.padStart(2, '0')} Uhr)"
                            else "Deaktiviert",
                            color = if (scheduleActive) Color(0xFF2E7D32) else dashboardError,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (scheduleActive && requireCharging) {
                            Text(
                                "Wird nur während des Ladens ausgeführt!",
                                color = dashboardError,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (lastRunAt > 0L) {
                            DashboardResultLine(
                                "Zuletzt: ",
                                lastRunOk,
                                formatTimestamp(lastRunAt) + if (lastRunCancelled) " (abgebrochen)" else if (lastRunPartial) " (unvollständig)" else ""
                            )
                        } else {
                            Text("Zuletzt: Noch kein Backup durchgeführt", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (noticeText.isNotBlank()) {
                            Text(
                                "Hinweis (${formatTimestamp(noticeAt)}): $noticeText",
                                color = dashboardError,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            TextButton(onClick = {
                                BackupRuntimeSettings.clearNotice(context)
                                noticeText = ""
                                noticeAt = 0L
                            }) { Text("Hinweis ausblenden") }
                        }
                    }
                }
            }

        if (page == 3) {
        PageTitle("Verbindungen", 3)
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
                Text("Synology DS file", style = MaterialTheme.typography.titleLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("https://", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                    OutlinedTextField(
                        value = nasHost,
                        onValueChange = { nasHost = it.trim().removePrefix("https://").substringBefore("/") },
                        label = { Text("NAS-Adresse") },
                        placeholder = { Text("nas.example.de") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        modifier = Modifier.weight(1f).onFocusChanged { focusState ->
                        if (!focusState.isFocused) onNasFieldFocusLost()
                    }
                    )
                    Text(":", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                    OutlinedTextField(
                        value = nasPort,
                        onValueChange = { nasPort = it.filter(Char::isDigit).take(5) },
                        label = { Text("Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        modifier = Modifier.width(84.dp).onFocusChanged { focusState ->
                            if (!focusState.isFocused) {
                                if (nasPort.isBlank()) nasPort = "5001"
                                onNasFieldFocusLost()
                            }
                        }
                    )
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        // Anderer Benutzer: gespeichertes Passwort gilt nicht mehr, muss neu eingegeben werden.
                        if (it.trim() != savedConfig?.username) storedPassword = ""
                    },
                    label = { Text("DSM-Benutzername") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { focusState ->
                        if (!focusState.isFocused) onNasFieldFocusLost()
                    }
                )
                OutlinedTextField(
                    value = if (passwordFocused) passwordInput else if (storedPassword.isNotEmpty() || passwordDraft.isNotEmpty()) "·····" else "",
                    onValueChange = {
                        passwordInput = it
                        passwordDraft = it
                        passwordVisible = false
                    },
                    label = { Text("Passwort") },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    visualTransformation = if (passwordFocused && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        autoCorrect = false
                    ),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    singleLine = true,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { passwordVisible = !passwordVisible }, enabled = passwordFocused && passwordInput.isNotEmpty()) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (passwordVisible) "Passwort verbergen" else "Passwort anzeigen"
                                )
                            }
                            if (storedPassword.isNotEmpty() || passwordDraft.isNotEmpty()) {
                                IconButton(onClick = { showDeletePasswordDialog = true }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Gespeichertes Passwort löschen")
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().onFocusChanged { focusState ->
                        passwordFocused = focusState.isFocused
                        if (focusState.isFocused) {
                            passwordInput = ""
                            passwordVisible = false
                        } else {
                            passwordVisible = false
                            onNasFieldFocusLost()
                        }
                    }
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Selbstsignierte Zertifikate akzeptieren", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = acceptSelfSignedCertificates,
                            onCheckedChange = {
                                acceptSelfSignedCertificates = it
                                FlowLog.event(context, "EINSTELLUNG", "Selbstsignierte Zertifikate akzeptieren: ${if (it) "an" else "aus"}")
                                clearTransientNasFeedback()
                                updateNasValidationMessage()
                            },
                            colors = switchColors
                        )
                    }
                    OutlinedTextField(
                        value = certPin,
                        onValueChange = { certPin = it },
                        label = {
                            Text(if (acceptSelfSignedCertificates) {
                                "Zertifikat-Fingerprint (erforderlich)"
                            } else {
                                "Zertifikat-Fingerprint (optional)"
                            })
                        },
                        placeholder = { Text("SHA-256 / 64 Hex-Zeichen") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        trailingIcon = {
                            if (certPin.isNotBlank()) {
                                IconButton(onClick = { showDeleteFingerprintDialog = true }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Fingerprint löschen")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { focusState ->
                        if (!focusState.isFocused) onNasFieldFocusLost()
                    }
                    )
                }
                Text(
                    if (acceptSelfSignedCertificates) {
                        "Selbstsignierte Zertifikate werden nur mit passendem SHA-256-Fingerprint akzeptiert."
                    } else {
                        "Reguläre Zertifikate werden durch Android geprüft; der Fingerprint kann zusätzlich verwendet werden."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            try {
                                saveConfig()
                                nasFeedback = "Einstellungen gespeichert. Bitte Verbindung testen."
                                saving = true
                            } catch (e: Exception) {
                                nasFeedback = "Fehler: " + (e.message ?: e.javaClass.simpleName)
                            }
                        },
                        enabled = !busy && !saving && nasInputValid && hasUnsavedNasChanges(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (saving) Color(0xFF16834A) else MaterialTheme.colorScheme.primary
                        )
                    ) { Text(if (saving) "Gespeichert ✓" else "Speichern") }
                    Button(
                        onClick = { testConnection() },
                        enabled = !busy && testLockSeconds == 0 && nasInputValid && !hasUnsavedNasChanges(),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (busy) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                                Text("Prüfe ...")
                            }
                        } else if (testLockSeconds > 0) {
                            Text("Testen ($testLockSeconds)")
                        } else ShimmerText("Testen", active = connectionTestPending)
                    }
                }
                Text("Zugangsdaten sind verschlüsselt gespeichert.", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Schlüsselschutz: AES-256-GCM, ${securityText.substringBefore('(').trim()}",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(
                        onClick = { showResetNasDialog = true }
                    ) {
                        Text("Alles zurücksetzen", color = MaterialTheme.colorScheme.error)
                    }
                }
                if (nasValidationMessage.isNotBlank()) {
                    Text(
                        nasValidationMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val testHint = "Bitte Verbindung testen"
                if (nasFeedback.isNotBlank() || connectionTestSuccessful || connectionTestPending) {
                    val feedback = nasFeedback.ifBlank {
                        if (connectionTestPending) "$testHint." else "NAS-Verbindung zuletzt erfolgreich getestet."
                    }
                    Text(
                        buildAnnotatedString {
                            val i = feedback.indexOf(testHint)
                            if (i < 0) append(feedback) else {
                                append(feedback.substring(0, i))
                                withStyle(SpanStyle(color = Color(0xFFB3261E))) { append(testHint) }
                                append(feedback.substring(i + testHint.length))
                            }
                        },
                        color = when {
                            feedback.startsWith("Fehler:") -> MaterialTheme.colorScheme.error
                            connectionTestSuccessful && feedback.contains("erfolgreich", ignoreCase = true) -> Color(0xFF2E7D32)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                            }
        }


        }
        if (page == 4) {
        PageTitle("Backup", 4)
        Card(
            modifier = Modifier.fillMaxWidth().alpha(if (nasConfigValid) 1f else 0.45f),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Einstellungen", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                Text(
                    "Für SMS und Anrufliste wird jeweils eine Jahresdatei pro Kalenderjahr geführt. Automatische Backups ergänzen nur neue Einträge, „Jetzt sichern“ gleicht alle Jahre vollständig ab.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                // Während eines Backups nur Klicks sperren, Aussehen und Layout bleiben gleich.
                val folderPickerEnabled = nasConfigValid && !hasUnsavedNasChanges()
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text("Zielordner innerhalb der NAS-Freigabe:", style = MaterialTheme.typography.bodyMedium)
                        if (nasTargetState == AppSettings.NasTargetState.NONE) {
                            Text(
                                "Wähle den Zielordner auf dem NAS aus.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFB3261E)
                            )
                        } else {
                            Text(
                                targetPath.ifBlank { "/home" },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (nasTargetState == AppSettings.NasTargetState.NEEDS_CONFIRM) {
                                Text(
                                    "Zielordner bitte bestätigen.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFB3261E)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(34.dp)
                            .alpha(if (folderPickerEnabled) 1f else 0.35f)
                            .clip(CircleShape)
                            .background(Color(0xFF303030))
                            .border(2.dp, Color(0xFF202020), CircleShape)
                            .clickable(enabled = folderPickerEnabled && !busy) { showNasFolderPicker = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Zielordner ändern", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).alpha(
                        if (!autoBackupAvailability.isAvailable) 0.45f else 1f
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Automatisches Backup", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        modifier = StandardSwitchModifier,
                        checked = dailyEnabled,
                        enabled = autoBackupAvailability.isAvailable,
                        colors = switchColors,
                        onCheckedChange = { enabled ->
                            if (busy || scheduleBusy) return@Switch
                            FlowLog.event(context, "AKTION", "Schalter Automatisches Backup: ${if (enabled) "an" else "aus"}")
                            scope.launch {
                                scheduleBusy = true
                                try {
                                    if (enabled) {
                                        saveScheduleConfig()
                                        dailyEnabled = withContext(Dispatchers.IO) { BackupScheduler.scheduleDaily(context) }
                                        if (!dailyEnabled) showPlanningFailed()
                                    } else {
                                        withContext(Dispatchers.IO) { BackupScheduler.cancel(context) }
                                        dailyEnabled = false
                                    }
                                } catch (e: Exception) {
                                    dailyEnabled = BackupRuntimeSettings.isAutoEnabled(context)
                                } finally {
                                    scheduleBusy = false
                                }
                            }
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Täglich um " + hourText.padStart(2, '0') + ":" + minuteText.padStart(2, '0') + " Uhr",
                        style = MaterialTheme.typography.bodyMedium)
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF303030))
                            .border(2.dp, Color(0xFF202020), CircleShape)
                            .clickable {
                                val hour = hourText.toIntOrNull()?.coerceIn(0, 23) ?: 3
                                val minute = minuteText.toIntOrNull()?.coerceIn(0, 59) ?: 0
                                TimePickerDialog(
                                    context,
                                    { _, selectedHour, selectedMinute ->
                                        hourText = selectedHour.toString()
                                        minuteText = selectedMinute.toString().padStart(2, '0')
                                        saveScheduleOnly()
                                        if (dailyEnabled) replanBackup()
                                    },
                                    hour,
                                    minute,
                                    true
                                ).show()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Uhrzeit ändern", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Nur während des Ladens")
                    Switch(
                        modifier = StandardSwitchModifier,
                        checked = requireCharging,
                        colors = switchColors,
                        onCheckedChange = {
                            requireCharging = it
                            FlowLog.event(context, "EINSTELLUNG", "Nur beim Laden ausführen: ${if (it) "an" else "aus"}")
                            saveScheduleOnly()
                            if (dailyEnabled) replanBackup()
                        }
                    )
                }
                Text("Ausführungsmodus", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f).clickable {
                            backupExecutionMode = AppSettings.MODE_WORK
                            FlowLog.event(context, "EINSTELLUNG", "Ausführungsmodus: Energiesparend (WorkManager)")
                            AppSettings.setExecutionMode(context, AppSettings.MODE_WORK)
                            // Zeitplan sofort auf den gewählten Mechanismus umstellen (WorkManager ↔ AlarmManager).
                            replanBackup()
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (backupExecutionMode == AppSettings.MODE_WORK) Color(0xFFE4EAD9) else Color(0xFFECE1CE)
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            width = if (backupExecutionMode == AppSettings.MODE_WORK) 2.dp else 1.dp,
                            color = if (backupExecutionMode == AppSettings.MODE_WORK) Color(0xFF35A853) else Color(0xFFD2C5B1)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text("Energiesparend", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold))
                            Text("WorkManager", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Card(
                        modifier = Modifier.weight(1f).clickable {
                            backupExecutionMode = AppSettings.MODE_EXACT
                            FlowLog.event(context, "EINSTELLUNG", "Ausführungsmodus: Exaktzeit")
                            AppSettings.setExecutionMode(context, AppSettings.MODE_EXACT)
                            // Zeitplan sofort auf den gewählten Mechanismus umstellen (WorkManager ↔ AlarmManager).
                            replanBackup()
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (backupExecutionMode == AppSettings.MODE_EXACT && !exactAlarmPermissionGranted) Color(0xFFFCE4E4) else if (backupExecutionMode == AppSettings.MODE_EXACT) Color(0xFFE4EAD9) else Color(0xFFECE1CE)
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            width = if (backupExecutionMode == AppSettings.MODE_EXACT) 2.dp else 1.dp,
                            color = if (backupExecutionMode == AppSettings.MODE_EXACT && !exactAlarmPermissionGranted) Color(0xFFB3261E) else if (backupExecutionMode == AppSettings.MODE_EXACT) Color(0xFF35A853) else Color(0xFFD2C5B1)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text("Exaktzeit", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold))
                            Text("AlarmManager", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                val executionDescription = if (backupExecutionMode == AppSettings.MODE_WORK) {
                    "Android verwaltet den Backup-Zeitpunkt automatisch und berücksichtigt dabei Energiesparmechanismen und Gerätezustand. Dadurch kann das Backup auch deutlich später als zur eingestellten Uhrzeit starten."
                } else {
                    "Das Backup wird möglichst genau zur eingestellten Uhrzeit gestartet. Die Berechtigung für Wecker und Erinnerungen ist erforderlich."
                }
                val showRequiredPermissionsMissingChip = !requiredBackupPermissionsGranted
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        executionDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (backupExecutionMode == AppSettings.MODE_WORK) {
                        Surface(
                            color = Color(0xFFE4F3E6),
                            contentColor = Color(0xFF236B35),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF35A853))
                        ) {
                            Text(
                                "Empfohlen",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    if (showRequiredPermissionsMissingChip) {
                        Surface(
                            color = Color(0xFFFCE4E4),
                            contentColor = Color(0xFFB3261E),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB3261E))
                        ) {
                            Text(
                                "Berechtigungen fehlen",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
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
                    Text("Module", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Anrufliste", style = MaterialTheme.typography.bodyLarge)
                        Switch(modifier = StandardSwitchModifier, checked = callLogModuleEnabled, onCheckedChange = {
                            callLogModuleEnabled = it
                            FlowLog.event(context, "EINSTELLUNG", "Modul Anrufliste: ${if (it) "an" else "aus"}")
                            AppSettings.setCallLogEnabled(context, it)
                        }, colors = switchColors)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("SMS", style = MaterialTheme.typography.bodyLarge)
                        Switch(modifier = StandardSwitchModifier, checked = smsModuleEnabled, onCheckedChange = {
                            smsModuleEnabled = it
                            FlowLog.event(context, "EINSTELLUNG", "Modul SMS: ${if (it) "an" else "aus"}")
                            AppSettings.setSmsEnabled(context, it)
                        }, colors = switchColors)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Signal", style = MaterialTheme.typography.bodyLarge)
                        Switch(modifier = StandardSwitchModifier, checked = signalModuleEnabled, onCheckedChange = { enabled ->
                            FlowLog.event(context, "EINSTELLUNG", "Modul Signal: ${if (enabled && signalFolderValid) "an" else if (enabled) "abgelehnt (Ordner ungültig)" else "aus"}")
                            if (enabled && !signalFolderValid) {
                                signalModuleEnabled = false
                                AppSettings.setSignalEnabled(context, false)
                            } else {
                                signalModuleEnabled = enabled
                                AppSettings.setSignalEnabled(context, enabled)
                            }
                        }, colors = switchColors)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text("Quellordner für SignalBackups:", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                signalFolderDisplay,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF303030))
                                .border(2.dp, Color(0xFF202020), CircleShape)
                                .clickable { signalFolderPicker.launch(null) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Ordner ändern", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    // Rot nur, wenn noch kein oder ein falscher Ordner gewählt ist.
                    if (!signalFolderValid) {
                        Text(
                            "Gib den Pfad für den Ordner SignalBackups an.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB3261E)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("WhatsApp", style = MaterialTheme.typography.bodyLarge)
                        Switch(modifier = StandardSwitchModifier, checked = whatsappModuleEnabled, onCheckedChange = { enabled ->
                            FlowLog.event(context, "EINSTELLUNG", "Modul WhatsApp: ${if (enabled && whatsappFolderValid) "an" else if (enabled) "abgelehnt (Ordner ungültig)" else "aus"}")
                            if (enabled && !whatsappFolderValid) {
                                whatsappModuleEnabled = false
                                AppSettings.setWhatsAppEnabled(context, false)
                            } else {
                                whatsappModuleEnabled = enabled
                                AppSettings.setWhatsAppEnabled(context, enabled)
                            }
                        }, colors = switchColors)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text("Quellordner für WhatsAppBackups:", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                whatsappFolderDisplay,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF303030))
                                .border(2.dp, Color(0xFF202020), CircleShape)
                                .clickable { whatsappFolderPicker.launch(null) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Ordner ändern", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (!whatsappFolderValid) {
                        Text(
                            "Gib den Pfad für den Ordner WhatsAppBackups an.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB3261E)
                        )
                    }
                }
            }
        }


        }
        if (page == 2) {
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
                        if (hasRequestableRuntimePermissions) requestRuntimePermissions()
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
        if (page == 4) {
        Card(
            modifier = Modifier.fillMaxWidth().alpha(if (nasConfigValid) 1f else 0.45f),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Status", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                val backupRunning = busy || externalBackupRunning
                // Feste Höhe: Fortschrittsfeld bleibt immer eingeplant (unsichtbar im Leerlauf).
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Fortschrittsbalken dauerhaft sichtbar (im Leerlauf leer, 0 %).
                        OperationProgressPanel(
                            title = "Backup läuft",
                            stage = if (backupRunning) backupProgressDetail else "",
                            counter = if (backupRunning) backupProgressPhase else "",
                            fraction = if (backupRunning) backupProgressFraction else 0f,
                            headerVisible = backupRunning
                        )
                    }
                    if (!backupRunning) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (lastRunAt > 0L) {
                            Text(
                                buildAnnotatedString {
                                    append("Zuletzt: ${formatTimestamp(lastRunAt)} – ")
                                    withStyle(SpanStyle(color = if (lastRunOk) Color(0xFF2E7D32) else Color(0xFFB3261E))) {
                                        append(if (lastRunOk) "erfolgreich" else if (lastRunCancelled) "abgebrochen" else if (lastRunPartial) "unvollständig" else "fehlgeschlagen")
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            Text("Zuletzt: Noch kein Backup durchgeführt", style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            status.ifBlank { "Noch kein Backup ausgeführt." },
                            // Begrenzt, damit der Text nicht in den dauerhaft sichtbaren Fortschrittsbalken ragt.
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (lastRunAt > 0L && !lastRunOk) Color(0xFFB3261E)
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                // Während des Backups: ausgegraut dargestellt, aber bedienbar zum Abbrechen.
                LaunchedEffect(backupRunning) { if (!backupRunning) backupCancelRequested = false }
                val disabledLook = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                    contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
                Button(
                    onClick = {
                        if (backupRunning) {
                            if (RunCoordinator.requestBackupCancel()) {
                                backupCancelRequested = true
                                FlowLog.event(context, "AKTION", "Backup-Abbruch angefordert")
                            }
                        } else runBackupNow()
                    },
                    enabled = if (backupRunning) !backupCancelRequested else nasConfigValid && nasTargetConfirmed,
                    colors = if (backupRunning) disabledLook else ButtonDefaults.buttonColors(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        when {
                            !backupRunning -> "Jetzt sichern"
                            backupCancelRequested -> "Wird abgebrochen ..."
                            else -> "Abbrechen"
                        }
                    )
                }
            }
        }


        }
        if (page == 5) {
            PageTitle("Wiederherstellung", 5)
            RestoreWizard(config = savedConfig?.takeIf { connectionTestSuccessful })
        }

        if (page == 7) {
            logText = BackupLog.read(context)
            logStartedAt = BackupLog.startedAt(context)
            flowLogText = FlowLog.read(context)
            val logBoxHeight = (LocalConfiguration.current.screenHeightDp * 0.5f).dp
            PageTitle("Log", 7)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    logText = BackupLog.read(context)
                    logStartedAt = BackupLog.startedAt(context)
                    flowLogText = FlowLog.read(context)
                }, modifier = Modifier.weight(1f)) {
                    Text("Aktualisieren")
                }
                Button(
                    onClick = { logExportLauncher.launch("SynoCourier-Backup-Log.txt") },
                    modifier = Modifier.weight(1f),
                    enabled = logText.isNotBlank() || flowLogText.isNotBlank()
                ) { Text("Als TXT speichern") }
            }
            Text("Ablaufprotokoll (Worker, Zeitplan, Einstellungen)", style = MaterialTheme.typography.bodyMedium)
            Card(
                modifier = Modifier.fillMaxWidth().height(logBoxHeight),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                SelectionContainer(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = flowLogText.ifBlank { "Noch kein Ablaufprotokoll vorhanden." },
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF2B2418)
                    )
                }
            }
            Text(
                "Backup-Protokoll" + if (logStartedAt > 0L) " (Vorgang: ${formatTimestamp(logStartedAt)})" else "",
                style = MaterialTheme.typography.bodyMedium
            )
            Card(
                modifier = Modifier.fillMaxWidth().height(logBoxHeight),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                SelectionContainer(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = logText.ifBlank { "Noch kein Vorgangsprotokoll vorhanden." },
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF2B2418)
                    )
                }
            }
        }

        if (page == 6) {
            PageTitle("Über", 6)
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)), elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SynoCourier", style = MaterialTheme.typography.titleLarge)
                    Text("Version: $appVersion", style = MaterialTheme.typography.bodyMedium)
                    Text("© Chialya 2026", style = MaterialTheme.typography.bodyMedium)
                    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                    Text(
                        "GitHub: Chialya/SynoCourier",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.primary,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                        ),
                        modifier = Modifier.clickable { uriHandler.openUri("https://github.com/Chialya/SynoCourier") }
                    )
                    Text("Zweck", style = MaterialTheme.typography.titleMedium)
                    Text("SynoCourier dient dazu Anruflisten, SMS und Messenger-Backup auf ein eigenes Synology NAS zu sichern.")
                    Text("Entwicklung", style = MaterialTheme.typography.titleMedium)
                    Text("SynoCourier ist ein eigenständiges und privat entwickeltes Projekt.")
                    Text("Datenschutz und Sicherheit", style = MaterialTheme.typography.titleMedium)
                    Text("Die Zugangsdaten werden verschlüsselt auf dem Android-Gerät gespeichert. Die Sicherungsdaten werden an das konfigurierte NAS per HTTPS übertragen.")
                    Text("Die App verzichtet auf Werbung, Tracker und externe Inhalte. Sie verbindet sich nur mit dem eigenen NAS und verwendet ausschließlich Open-Source-Bibliotheken.")
                    Text("Hinweis", style = MaterialTheme.typography.titleMedium)
                    Text("Die App wird ohne Gewähr bereitgestellt. Prüfe regelmäßig, ob Sicherungen erfolgreich erstellt wurden, und bewahre zusätzliche Sicherungskopien auf.")
                }
            }
        }
    }
    }
    }

    if (showNasFolderPicker) {
        val pickerConfig = savedConfig
        if (pickerConfig == null) {
            showNasFolderPicker = false
        } else {
            NasFolderPickerDialog(
                config = pickerConfig,
                initialPath = targetPath,
                onSelect = { path ->
                    showNasFolderPicker = false
                    // Ordner stammt aus der NAS-Liste und ist damit geprüft: speichern, Verbindungstest bleibt gültig.
                    val updated = pickerConfig.copy(targetPath = path)
                    try {
                        securityText = CredentialVault.save(context, updated)
                        savedConfig = updated
                        targetPath = path
                        nasTargetState = AppSettings.NasTargetState.CONFIRMED
                        AppSettings.setNasTargetState(context, AppSettings.NasTargetState.CONFIRMED)
                        FlowLog.event(context, "EINSTELLUNG", "NAS-Zielordner gewählt: $path")
                    } catch (e: Exception) {
                        nasFeedback = "Fehler: " + (e.message ?: "Zielordner konnte nicht gespeichert werden.")
                    }
                },
                onDismiss = { showNasFolderPicker = false }
            )
        }
    }

    if (showResetNasDialog) {
        AlertDialog(
            onDismissRequest = { showResetNasDialog = false },
            title = { Text("NAS-Verbindung zurücksetzen?") },
            text = { Text("Alle gespeicherten NAS-Zugangsdaten, Zertifikat-Einstellungen, Session-Cookies und Backup-Zeitplaneinstellungen werden gelöscht.") },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        resetNasConfig()
                    } catch (e: Exception) {
                        showResetNasDialog = false
                        nasFeedback = "Fehler: " + (e.message ?: "NAS-Einstellungen konnten nicht zurückgesetzt werden.")
                    }
                }) { Text("Zurücksetzen") }
            },
            dismissButton = {
                TextButton(onClick = { showResetNasDialog = false }) { Text("Abbrechen") }
            }
        )
    }

    if (showDeleteFingerprintDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteFingerprintDialog = false },
            title = { Text("Fingerprint löschen?") },
            text = { Text("Der eingetragene Zertifikat-Fingerprint wird aus dem Feld entfernt.") },
            confirmButton = {
                TextButton(onClick = {
                    certPin = ""
                    showDeleteFingerprintDialog = false
                    updateNasValidationMessage()
                }) { Text("Löschen") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteFingerprintDialog = false }) { Text("Abbrechen") }
            }
        )
    }

    if (showDeletePasswordDialog) {
        AlertDialog(
            onDismissRequest = { showDeletePasswordDialog = false },
            title = { Text("Passwort löschen?") },
            text = { Text("Das gespeicherte NAS-Passwort wird dauerhaft aus den App-Einstellungen entfernt.") },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        val configWithoutPassword = currentConfig().copy(password = "")
                        securityText = CredentialVault.saveAfterPasswordDeletion(context, configWithoutPassword)
                        connectionTestSuccessful = false
                        storedPassword = ""
                        passwordDraft = ""
                        passwordInput = ""
                        passwordVisible = false
                        savedConfig = configWithoutPassword
                        focusManager.clearFocus()
                        showDeletePasswordDialog = false
                        nasFeedback = "Gespeichertes Passwort gelöscht. Bitte NAS-Verbindung erneut einrichten und testen."
                        updateNasValidationMessage()
                    } catch (e: Exception) {
                        showDeletePasswordDialog = false
                        nasFeedback = "Fehler: " + (e.message ?: "Passwort konnte nicht gelöscht werden.")
                    }
                }) { Text("Löschen") }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePasswordDialog = false }) { Text("Abbrechen") }
            }
        )
    }
}

/** Icon je Seite – gleich im Menü und in der Seitenüberschrift. */
internal fun menuIconFor(page: Int): androidx.compose.ui.graphics.vector.ImageVector = when (page) {
    1 -> Icons.Outlined.Home
    2 -> Icons.Outlined.VerifiedUser
    3 -> Icons.Outlined.Lan
    4 -> Icons.Outlined.Backup
    5 -> Icons.Outlined.Restore
    7 -> Icons.AutoMirrored.Outlined.Article
    else -> Icons.Outlined.Info
}

/** Seitenüberschrift mit Icon links (Schriftgröße 1, fett). */
@Composable
internal fun PageTitle(text: String, page: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(menuIconFor(page), contentDescription = null, tint = Color(0xFF2B2418), modifier = Modifier.size(22.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
    }
}

/** Startseite: „Bezeichnung: ✓/✕ Datum Uhrzeit“, Zeichen und Datum grün bzw. rot. */
@Composable
internal fun DashboardResultLine(label: String, ok: Boolean, text: String) {
    val color = if (ok) Color(0xFF2E7D32) else Color(0xFFB3261E)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(if (ok) "✓ " else "✕ ", color = color, style = MaterialTheme.typography.titleMedium)
        Text(text, color = color, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
