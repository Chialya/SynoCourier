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
import de.dasuku.synocourier.backup.SignalBackupRestorer
import de.dasuku.synocourier.backup.BackupRuntimeSettings
import de.dasuku.synocourier.backup.BackupScheduler
import de.dasuku.synocourier.backup.Notifier
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.backup.CallLogBackupRestorer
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
    var currentPage by remember { mutableStateOf(1) }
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
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT >= 37) add("android.permission.ACCESS_LOCAL_NETWORK")
        }.toTypedArray()
    }
    val permissionPreferences = remember {
        context.getSharedPreferences("permission_state", Context.MODE_PRIVATE)
    }
    var requestedRuntimePermissions by remember {
        mutableStateOf(
            permissionPreferences.getStringSet("requested_runtime_permissions", mutableSetOf()).orEmpty()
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
    val modulePreferences = remember { context.getSharedPreferences("module_settings", android.content.Context.MODE_PRIVATE) }
    var callLogModuleEnabled by remember { mutableStateOf(modulePreferences.getBoolean("call_log_enabled", false)) }
    var smsModuleEnabled by remember { mutableStateOf(modulePreferences.getBoolean("sms_enabled", false)) }
    var signalModuleEnabled by remember { mutableStateOf(modulePreferences.getBoolean("signal_enabled", false)) }
    var continuousBackupEnabled by remember {
        mutableStateOf(modulePreferences.getBoolean("continuous_backup_enabled", false))
    }
    var signalFolderDisplay by remember {
        mutableStateOf(modulePreferences.getString("signal_folder_display", null) ?: "Nicht ausgewählt")
    }
    var showSignalPathError by remember { mutableStateOf(false) }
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
                if (selectedFolderValid) {
                    showSignalPathError = false
                } else if (signalModuleEnabled) {
                    signalModuleEnabled = false
                    modulePreferences.edit().putBoolean("signal_enabled", false).apply()
                }
                FlowLog.event(context, "EINSTELLUNG", "Signal-Ordner gewählt: $selectedFolderDisplay (${if (selectedFolderValid) "gültig" else "ungültig"})")
                modulePreferences.edit()
                    .putString("signal_folder_uri", uri.toString())
                    .putString("signal_folder_display", selectedFolderDisplay)
                    .apply()
            }
        }
    }
    var targetPath by remember {
        mutableStateOf(initialConfig?.targetPath?.takeIf { it.isNotBlank() } ?: "/home")
    }
    var certPin by remember { mutableStateOf(initialConfig?.certPin ?: "") }
    var acceptSelfSignedCertificates by remember { mutableStateOf(initialConfig?.acceptSelfSignedCertificates ?: false) }
    var hourText by remember { mutableStateOf((initialConfig?.backupHour ?: 3).toString()) }
    var minuteText by remember {
        mutableStateOf((initialConfig?.backupMinute ?: 0).toString().padStart(2, '0'))
    }
    var requireCharging by remember { mutableStateOf(initialConfig?.requireCharging ?: false) }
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
    var smsPermissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED)
    }
    var callLogPermissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED)
    }
    var exactAlarmPermissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                (context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager)?.canScheduleExactAlarms() == true
        )
    }
    var notificationPermissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionsGranted = smsPermissionGranted && callLogPermissionGranted
    var isDefaultSmsApp by remember {
        mutableStateOf(roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true)
    }
    // Rein informative Statuswerte für den Berechtigungsbildschirm.
    // Sie werden nicht für Freigabe- oder Pflichtprüfungen verwendet.
    var permissionDisplayDefaultSmsAppSelected by remember {
        mutableStateOf(roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true)
    }
    var permissionDisplayWriteCallLogGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALL_LOG) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var dailyEnabled by remember { mutableStateOf(BackupRuntimeSettings.isAutoEnabled(context)) }
    var backupExecutionMode by remember { mutableStateOf(modulePreferences.getString("backup_execution_mode", "work") ?: "work") }
    var busy by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var nasFeedback by remember { mutableStateOf("") }
    var connectionTestSuccessful by remember {
        mutableStateOf(initialConfig != null && CredentialVault.hasSuccessfulConnectionTest(context))
    }
    var connectionTestAt by remember { mutableStateOf(CredentialVault.connectionTestAt(context)) }
    var nasValidationMessage by remember { mutableStateOf("") }
    var scheduleBusy by remember { mutableStateOf(false) }
    var localNetworkGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 37 ||
                ContextCompat.checkSelfPermission(context, "android.permission.ACCESS_LOCAL_NETWORK") == PackageManager.PERMISSION_GRANTED
        )
    }
    var backgroundRequirementsGranted by remember { mutableStateOf<Boolean?>(null) }
    var backgroundRequirementsInitialized by remember { mutableStateOf(false) }
    var writeCallLogRevocationPending by remember { mutableStateOf(false) }
    val modulePermissionsGranted =
        (!smsModuleEnabled || smsPermissionGranted) &&
            (!callLogModuleEnabled || callLogPermissionGranted)
    val necessaryPermissionsGranted = modulePermissionsGranted &&
        localNetworkGranted && backgroundRequirementsGranted == true
    val dashboardPermissionStatus = PermissionStatusManager.evaluate(
        smsModuleEnabled = smsModuleEnabled,
        smsPermissionGranted = smsPermissionGranted,
        callLogModuleEnabled = callLogModuleEnabled,
        callLogPermissionGranted = callLogPermissionGranted,
        exactTimeModeSelected = backupExecutionMode == "exact",
        exactAlarmPermissionGranted = exactAlarmPermissionGranted,
        notificationPermissionGranted = notificationPermissionGranted,
        localNetworkGranted = localNetworkGranted,
        backgroundRequirementsGranted = backgroundRequirementsGranted
    )
    val requiredBackupPermissionsGranted = necessaryPermissionsGranted &&
        (backupExecutionMode != "exact" || exactAlarmPermissionGranted)
    val hasEnabledBackupModules = callLogModuleEnabled || smsModuleEnabled || signalModuleEnabled
    val autoBackupAvailability = BackupRuntimeSettings.evaluateAutoBackupAvailability(
        hasEnabledModules = hasEnabledBackupModules,
        requiredPermissionsGranted = requiredBackupPermissionsGranted
    )
    val lifecycleOwner = context as? LifecycleOwner
    val hasRequestableRuntimePermissions = runtimePermissions.any { permission ->
        ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED &&
            (permission !in requestedRuntimePermissions ||
                (context as? Activity)?.shouldShowRequestPermissionRationale(permission) == true)
    }

    var lastPermissionLine by remember { mutableStateOf("") }
    fun refreshPermissionStatus() {
        smsPermissionGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        callLogPermissionGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
        notificationPermissionGranted = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        localNetworkGranted = Build.VERSION.SDK_INT < 37 ||
            ContextCompat.checkSelfPermission(
                context, "android.permission.ACCESS_LOCAL_NETWORK"
            ) == PackageManager.PERMISSION_GRANTED
        exactAlarmPermissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            (context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager)?.canScheduleExactAlarms() == true
        isDefaultSmsApp = roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
        permissionDisplayDefaultSmsAppSelected =
            roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
        permissionDisplayWriteCallLogGranted =
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.WRITE_CALL_LOG
            ) == PackageManager.PERMISSION_GRANTED
        val permissionLine = "SMS=$smsPermissionGranted, Anrufliste=$callLogPermissionGranted, " +
            "Benachrichtigungen=$notificationPermissionGranted, Lokales Netzwerk=$localNetworkGranted, " +
            "Exaktalarm=$exactAlarmPermissionGranted"
        if (permissionLine != lastPermissionLine) {
            FlowLog.event(context, "BERECHTIGUNG", "Status: $permissionLine")
            lastPermissionLine = permissionLine
        }
    }

    suspend fun refreshBackgroundRequirements() {
        backgroundRequirementsGranted = withContext(Dispatchers.IO) {
            BackupRuntimeSettings.areBackgroundRequirementsGranted(context)
        }
        backgroundRequirementsInitialized = true
    }

    LaunchedEffect(Unit) {
        FlowLog.event(context, "APP", "App gestartet")
        refreshPermissionStatus()
        refreshBackgroundRequirements()
    }

    LaunchedEffect(
        autoBackupAvailability.isAvailable,
        dailyEnabled,
        backgroundRequirementsInitialized
    ) {
        if (!backgroundRequirementsInitialized) return@LaunchedEffect
        when {
            dailyEnabled && !autoBackupAvailability.isAvailable &&
                !BackupRuntimeSettings.isAutoSuspended(context) -> {
                scheduleBusy = true
                try {
                    withContext(Dispatchers.IO) { BackupScheduler.suspendForMissingRequirements(context) }
                } finally {
                    scheduleBusy = false
                }
            }
            dailyEnabled && autoBackupAvailability.isAvailable &&
                BackupRuntimeSettings.isAutoSuspended(context) -> {
                scheduleBusy = true
                try {
                    withContext(Dispatchers.IO) { BackupScheduler.resumeAfterRequirementsMet(context) }
                } catch (_: Exception) {
                    // Die Nutzereinstellung bleibt eingeschaltet; der Zeitplan bleibt bei Fehlern gesperrt.
                } finally {
                    scheduleBusy = false
                }
            }
            !dailyEnabled && BackupRuntimeSettings.isAutoSuspended(context) -> {
                BackupRuntimeSettings.setAutoSuspended(context, false)
            }
        }
    }

    val appVersion = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "unbekannt"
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


    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
            refreshPermissionStatus()
            backgroundRequirementsInitialized = false
            scope.launch { refreshBackgroundRequirements() }
            connectionTestSuccessful = CredentialVault.hasSuccessfulConnectionTest(context)
            connectionTestAt = CredentialVault.connectionTestAt(context)
            dailyEnabled = BackupRuntimeSettings.isAutoEnabled(context)
            lastRunAt = BackupRuntimeSettings.lastRunAt(context)
            noticeText = BackupRuntimeSettings.noticeText(context)
            noticeAt = BackupRuntimeSettings.noticeAt(context)
            lastRunOk = BackupRuntimeSettings.lastRunOk(context)
            status = BackupRuntimeSettings.lastRunMessage(context).ifBlank { "Noch kein Backup ausgeführt." }
            logText = BackupLog.read(context)
        }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        refreshPermissionStatus()
        status = when {
            !callLogPermissionGranted -> "Die Anruflistenberechtigung wurde nicht erteilt."
            !localNetworkGranted -> "Zugriff auf Geräte in der Nähe wurde nicht freigegeben."
            !notificationPermissionGranted -> "Benachrichtigungen sind noch nicht erlaubt."
            else -> "Alle anforderbaren Berechtigungen wurden erteilt."
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isDefaultSmsApp = roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
        permissionDisplayDefaultSmsAppSelected = isDefaultSmsApp
        permissionDisplayWriteCallLogGranted =
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.WRITE_CALL_LOG
            ) == PackageManager.PERMISSION_GRANTED
        status = if (result.resultCode == Activity.RESULT_OK && isDefaultSmsApp) {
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
        backupHour = hourText.toIntOrNull() ?: -1,
        backupMinute = minuteText.toIntOrNull() ?: -1,
        requireCharging = requireCharging,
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
        currentConfig().copy(backupHour = 3, backupMinute = 0).validate()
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
        BackupScheduler.cancel(context)
        nasHost = ""
        nasPort = "5001"
        username = ""
        storedPassword = ""
        passwordDraft = ""
        passwordInput = ""
        passwordFocused = false
        passwordVisible = false
        targetPath = ""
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

    fun nasConnectionPart(config: BackupConfig): BackupConfig =
        config.copy(backupHour = 3, backupMinute = 0, requireCharging = false)

    fun hasUnsavedNasChanges(): Boolean =
        savedConfig == null || nasConnectionPart(currentConfig()) != nasConnectionPart(savedConfig!!)

    fun saveConfig(): BackupConfig {
        val config = validatedConfig()
        CredentialVault.clearSessionCookie(context, config.nasUrl, config.username)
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
        nasFeedback = "Einstellungen gespeichert. Bitte Verbindung testen."
        return config
    }

    fun saveScheduleConfig(): BackupConfig {
        val base = savedConfig ?: validatedConfig()
        val config = base.copy(
            backupHour = hourText.toIntOrNull() ?: -1,
            backupMinute = minuteText.toIntOrNull() ?: -1,
            requireCharging = requireCharging
        )
        config.validate()
        securityText = CredentialVault.save(context, config)
        if (base.backupHour != config.backupHour || base.backupMinute != config.backupMinute ||
            base.requireCharging != config.requireCharging
        ) {
            FlowLog.event(context, "EINSTELLUNG", "Zeitplan gespeichert: ${config.backupHour}:${config.backupMinute.toString().padStart(2, '0')} Uhr, nur beim Laden=${config.requireCharging}")
        }
        savedConfig = config
        return config
    }

    fun requestRuntimePermissions() {
        val updatedRequestedPermissions = (requestedRuntimePermissions + runtimePermissions.toSet()).toMutableSet()
        permissionPreferences.edit()
            .putStringSet("requested_runtime_permissions", updatedRequestedPermissions)
            .apply()
        requestedRuntimePermissions = updatedRequestedPermissions
        FlowLog.event(context, "BERECHTIGUNG", "Anforderung gestartet: ${runtimePermissions.joinToString { it.substringAfterLast('.') }}")
        permissionLauncher.launch(runtimePermissions)
    }

    fun testConnection() {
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
            currentConfig().copy(backupHour = 3, backupMinute = 0).also { it.validate() }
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
                nasFeedback = result.message
            } catch (e: Exception) {
                connectionTestSuccessful = false
                FlowLog.event(context, "AKTION", "Verbindungstest fehlgeschlagen: ${e.message.orEmpty().take(200)}")
                CredentialVault.recordConnectionTest(context, false)
                connectionTestAt = CredentialVault.connectionTestAt(context)
                nasFeedback = if (e is kotlinx.coroutines.TimeoutCancellationException) {
                    "Fehler: Zeitüberschreitung – die NAS hat innerhalb von 15 Sekunden nicht geantwortet."
                } else {
                    "Fehler: " + (e.message ?: "Verbindungstest fehlgeschlagen.")
                }
            } finally {
                busy = false
            }
        }
    }

    fun runBackupNow() {
        FlowLog.event(context, "AKTION", "Manuelles Backup angefordert (Module: " +
            listOfNotNull(
                "Anrufe".takeIf { callLogModuleEnabled }, "SMS".takeIf { smsModuleEnabled }, "Signal".takeIf { signalModuleEnabled }
            ).ifEmpty { listOf("keine") }.joinToString() + ")")
        if (!callLogModuleEnabled && !smsModuleEnabled && !signalModuleEnabled) {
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

        val config = try {
            saveScheduleConfig()
        } catch (e: Exception) {
            status = e.message ?: "Einstellungen konnten nicht gespeichert werden."
            return
        }

        scope.launch {
            busy = true
            status = "Backup wird vorbereitet und zur NAS übertragen ..."
            try {
                val outcome = withContext(Dispatchers.IO) {
                    BackupManager.runBackup(context, config)
                }
                status = outcome.message
                if (!outcome.skipped) {
                    BackupRuntimeSettings.recordRun(context, outcome.ok, outcome.message)
                    status = BackupRuntimeSettings.lastRunMessage(context)
                    lastRunAt = BackupRuntimeSettings.lastRunAt(context)
                    lastRunOk = outcome.ok
                    FlowLog.event(context, "AKTION", "Manuelles Backup beendet: ${if (outcome.ok) "erfolgreich" else "fehlgeschlagen"}")
                    logText = BackupLog.read(context)
                    logStartedAt = BackupLog.startedAt(context)
                    Notifier.show(context, outcome.ok, outcome.message)
                }
            } catch (e: Exception) {
                status = e.message ?: "Backup fehlgeschlagen."
                BackupRuntimeSettings.recordRun(context, false, status)
                lastRunAt = BackupRuntimeSettings.lastRunAt(context)
                lastRunOk = false
                logText = BackupLog.read(context)
                logStartedAt = BackupLog.startedAt(context)
                Notifier.show(context, false, status)
            } finally {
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
                        "SynoCourier",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = appBarTitleFontSize),
                        color = Color(0xFF173344),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Filled.Menu, contentDescription = "Menü", tint = Color(0xFF173344)) }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        listOf(
                            "Startseite" to 1,
                            "Berechtigungen" to 2,
                            "Verbindung" to 3,
                            "Backup" to 4,
                            "Wiederherstellung" to 5,
                            "Log" to 7,
                            "Über" to 6
                        ).forEach { (label, page) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { currentPage = page; menuExpanded = false; focusManager.clearFocus() })
                        }
                    }
                }
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth()
                .background(Color(0xFFFFF8F1))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { focusManager.clearFocus() }
                .verticalScroll(rememberScrollState())
                .padding(pageHorizontalPadding).padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (currentPage == 1) {
                Text(
                    "Android Backup-App",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    "Anrufliste und Messages automatisch auf ein Synology NAS sichern.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Übersicht",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val dashboardError = Color(0xFFB3261E)
                        Text(
                            "Berechtigungen",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        val permissionStatusColor = when (dashboardPermissionStatus) {
                            PermissionStatusManager.Status.REQUIRED_MISSING -> dashboardError
                            PermissionStatusManager.Status.ALL_GRANTED -> Color(0xFF2E7D32)
                            PermissionStatusManager.Status.OPTIONAL_MISSING -> Color(0xFFB26A00)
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
                        Text(
                            buildAnnotatedString {
                                append("Verbindungstest: ")
                                withStyle(SpanStyle(color = if (connectionTestSuccessful) Color(0xFF2E7D32) else dashboardError)) {
                                    append(if (connectionTestSuccessful) "erfolgreich" else "fehlgeschlagen")
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            if (connectionTestAt > 0L) formatTimestamp(connectionTestAt) else "Datum/Uhrzeit unbekannt",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(Modifier.height(8.dp))
                        Text("Backup", style = MaterialTheme.typography.titleMedium)
                        listOf(
                            "Anrufliste" to callLogModuleEnabled,
                            "SMS" to smsModuleEnabled,
                            "Signal" to signalModuleEnabled,
                            "WhatsApp" to false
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
                            if (BackupRuntimeSettings.isAutoRunnable(context)) "Aktiviert (täglich ${hourText.padStart(2, '0')}:${minuteText.padStart(2, '0')} Uhr)"
                            else "Deaktiviert",
                            color = if (BackupRuntimeSettings.isAutoRunnable(context)) Color(0xFF2E7D32) else dashboardError,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (BackupRuntimeSettings.isAutoRunnable(context) && requireCharging) {
                            Text(
                                "Wird nur während des Ladens ausgeführt!",
                                color = dashboardError,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (lastRunAt > 0L) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Zuletzt: ", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    if (lastRunOk) "erfolgreich" else "fehlgeschlagen",
                                    color = if (lastRunOk) Color(0xFF2E7D32) else dashboardError,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Text(formatTimestamp(lastRunAt), style = MaterialTheme.typography.bodyMedium)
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

        if (currentPage == 3) {
        Text(
            "Verbindungen",
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                    onValueChange = { username = it },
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
                        enabled = !busy && nasInputValid && !hasUnsavedNasChanges(),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (busy) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                                Text("Prüfe ...")
                            }
                        } else Text("Testen")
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
                if (nasFeedback.isNotBlank() || connectionTestSuccessful) {
                    val feedback = nasFeedback.ifBlank { "NAS-Verbindung zuletzt erfolgreich getestet." }
                    Text(
                        feedback,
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
        if (currentPage == 4) {
        Text(
            "Backup",
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
        )
        Card(
            modifier = Modifier.fillMaxWidth().alpha(if (nasConfigValid) 1f else 0.45f),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Einstellungen", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                Text(
                    "Für SMS und Anrufliste wird jeweils eine Jahresdatei pro Kalenderjahr geführt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Fortlaufendes Backup", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = continuousBackupEnabled,
                        enabled = nasConfigValid && !busy && !scheduleBusy,
                        colors = switchColors,
                        onCheckedChange = { enabled ->
                            continuousBackupEnabled = enabled
                            FlowLog.event(context, "EINSTELLUNG", "Fortlaufendes Backup: ${if (enabled) "an" else "aus"}")
                            modulePreferences.edit()
                                .putBoolean("continuous_backup_enabled", enabled)
                                .apply()
                        }
                    )
                }
                Text(
                    if (continuousBackupEnabled) {
                        "Aktiv: Es werden nur neue Einträge ab dem höchsten Zeitstempel der jeweiligen NAS-Jahresdatei abgeglichen."
                    } else {
                        "Inaktiv: Der gesamte lokale Bestand jedes Jahres wird mit der NAS-Jahresdatei abgeglichen."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = targetPath,
                    onValueChange = { targetPath = it },
                    label = { Text("Zielordner innerhalb der NAS-Freigabe") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { focusState ->
                        if (!focusState.isFocused) {
                            if (targetPath.isBlank()) targetPath = "/home"
                            onNasFieldFocusLost()
                        }
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth().alpha(
                        if (!autoBackupAvailability.isAvailable) 0.45f else 1f
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Automatisches Backup", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = dailyEnabled,
                        enabled = nasConfigValid && !busy && !scheduleBusy &&
                            autoBackupAvailability.isAvailable,
                        colors = switchColors,
                        onCheckedChange = { enabled ->
                            FlowLog.event(context, "AKTION", "Schalter Automatisches Backup: ${if (enabled) "an" else "aus"}")
                            scope.launch {
                                scheduleBusy = true
                                try {
                                    if (enabled) {
                                        saveScheduleConfig()
                                        withContext(Dispatchers.IO) { BackupScheduler.scheduleDaily(context) }
                                        dailyEnabled = true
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
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Täglich um " + hourText.padStart(2, '0') + ":" + minuteText.padStart(2, '0') + " Uhr",
                        style = MaterialTheme.typography.bodyMedium)
                    Box(
                        modifier = Modifier
                            .size(width = 52.dp, height = 32.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                            .background(Color(0xFF303030))
                            .border(
                                2.dp,
                                Color(0xFF202020),
                                androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                            )
                            .clickable(enabled = nasConfigValid) {
                                val hour = hourText.toIntOrNull()?.coerceIn(0, 23) ?: 3
                                val minute = minuteText.toIntOrNull()?.coerceIn(0, 59) ?: 0
                                TimePickerDialog(
                                    context,
                                    { _, selectedHour, selectedMinute ->
                                        hourText = selectedHour.toString()
                                        minuteText = selectedMinute.toString().padStart(2, '0')
                                        if (dailyEnabled) {
                                            scope.launch {
                                                scheduleBusy = true
                                                try {
                                                    saveScheduleConfig()
                                                    withContext(Dispatchers.IO) { BackupScheduler.scheduleDaily(context) }
                                                } catch (_: Exception) {
                                                } finally {
                                                    scheduleBusy = false
                                                }
                                            }
                                        }
                                    },
                                    hour,
                                    minute,
                                    true
                                ).show()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Uhrzeit ändern", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Nur während des Ladens")
                    Switch(
                        checked = requireCharging,
                        enabled = nasConfigValid,
                        colors = switchColors,
                        onCheckedChange = {
                            requireCharging = it
                            FlowLog.event(context, "EINSTELLUNG", "Nur beim Laden ausführen: ${if (it) "an" else "aus"}")
                            if (dailyEnabled) {
                                scope.launch {
                                    scheduleBusy = true
                                    try {
                                        saveScheduleConfig()
                                        withContext(Dispatchers.IO) { BackupScheduler.scheduleDaily(context) }
                                    } catch (e: Exception) {
                                    } finally {
                                        scheduleBusy = false
                                    }
                                }
                            }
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
                            backupExecutionMode = "work"
                            FlowLog.event(context, "EINSTELLUNG", "Ausführungsmodus: Energiesparend (WorkManager)")
                            modulePreferences.edit().putString("backup_execution_mode", "work").apply()
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (backupExecutionMode == "work") Color(0xFFE4EAD9) else Color(0xFFECE1CE)
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            width = if (backupExecutionMode == "work") 2.dp else 1.dp,
                            color = if (backupExecutionMode == "work") Color(0xFF35A853) else Color(0xFFD2C5B1)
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
                            backupExecutionMode = "exact"
                            FlowLog.event(context, "EINSTELLUNG", "Ausführungsmodus: Exaktzeit")
                            modulePreferences.edit().putString("backup_execution_mode", "exact").apply()
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (backupExecutionMode == "exact" && !exactAlarmPermissionGranted) Color(0xFFFCE4E4) else if (backupExecutionMode == "exact") Color(0xFFE4EAD9) else Color(0xFFECE1CE)
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            width = if (backupExecutionMode == "exact") 2.dp else 1.dp,
                            color = if (backupExecutionMode == "exact" && !exactAlarmPermissionGranted) Color(0xFFB3261E) else if (backupExecutionMode == "exact") Color(0xFF35A853) else Color(0xFFD2C5B1)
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
                val executionDescription = if (backupExecutionMode == "work") {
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
                    if (backupExecutionMode == "work") {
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
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Module", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Anrufliste", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = callLogModuleEnabled, onCheckedChange = {
                            callLogModuleEnabled = it
                            FlowLog.event(context, "EINSTELLUNG", "Modul Anrufliste: ${if (it) "an" else "aus"}")
                            modulePreferences.edit().putBoolean("call_log_enabled", it).apply()
                        }, colors = switchColors)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("SMS", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = smsModuleEnabled, onCheckedChange = {
                            smsModuleEnabled = it
                            FlowLog.event(context, "EINSTELLUNG", "Modul SMS: ${if (it) "an" else "aus"}")
                            modulePreferences.edit().putBoolean("sms_enabled", it).apply()
                        }, colors = switchColors)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Signal", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = signalModuleEnabled, onCheckedChange = { enabled ->
                            FlowLog.event(context, "EINSTELLUNG", "Modul Signal: ${if (enabled && signalFolderValid) "an" else if (enabled) "abgelehnt (Ordner ungültig)" else "aus"}")
                            if (enabled && !signalFolderValid) {
                                signalModuleEnabled = false
                                showSignalPathError = true
                                modulePreferences.edit().putBoolean("signal_enabled", false).apply()
                            } else {
                                signalModuleEnabled = enabled
                                if (enabled) showSignalPathError = false
                                modulePreferences.edit().putBoolean("signal_enabled", enabled).apply()
                            }
                        }, colors = switchColors)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Ordner: $signalFolderDisplay",
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 52.dp, height = 32.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                .background(Color(0xFF303030))
                                .border(2.dp, Color(0xFF202020), androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                .clickable { signalFolderPicker.launch(null) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Ordner ändern", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    Text(
                        "Gib den Pfad für den Ordner SignalBackups an.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (showSignalPathError) {
                        Text(
                            "Falscher Pfad ausgewählt. Bitte den Ordner SignalBackups auswählen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB3261E)
                        )
                    }
                }
            }
        }


        }
        if (currentPage == 2) {
        Text(
            "App-Berechtigungen",
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Automatisch", style = MaterialTheme.typography.titleMedium)

                PermissionStatusRow(
                    "Anrufliste",
                    callLogPermissionGranted,
                    missingColor = if (callLogModuleEnabled) Color(0xFFB3261E) else Color(0xFFB26A00)
                )
                PermissionStatusRow("Benachrichtigungen", notificationPermissionGranted, missingColor = Color(0xFFB26A00))
                PermissionStatusRow("Geräte in der Nähe", localNetworkGranted)
                Button(
                    onClick = { requestRuntimePermissions() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = hasRequestableRuntimePermissions
                ) { Text("Berechtigungen anfordern") }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                Text(
                    "Öffne die App-Info für SynoCourier. Tippe oben rechts auf ⋮ und wähle „Eingeschränkte Einstellungen zulassen“.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Erteile anschließend die Berechtigung für:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text("Berechtigungen → SMS", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (smsPermissionGranted) "Erteilt" else "Nicht erteilt",
                        color = when {
                            smsPermissionGranted -> Color(0xFF2E7D32)
                            smsModuleEnabled -> Color(0xFFB3261E)
                            else -> Color(0xFFB26A00)
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
                BackgroundSettingsSection(
                    onRequirementsChanged = { backgroundRequirementsGranted = it },
                    additionalContent = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.Start,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                "Wecker und Erinnerungen",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp)
                            )
                            Text(
                                if (exactAlarmPermissionGranted) "Erteilt" else "Nicht erteilt",
                                color = when {
                                    exactAlarmPermissionGranted -> Color(0xFF2E7D32)
                                    backupExecutionMode == "exact" -> Color(0xFFB3261E)
                                    else -> Color(0xFFB26A00)
                                },
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                )
            }
        }


        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Wiederherstellung", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().alpha(
                        if (permissionDisplayDefaultSmsAppSelected) 1f else 0.45f
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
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
                                val manager = roleManager
                                if (manager?.isRoleAvailable(RoleManager.ROLE_SMS) == true) {
                                    roleLauncher.launch(manager.createRequestRoleIntent(RoleManager.ROLE_SMS))
                                } else {
                                    context.startActivity(
                                        Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                                    )
                                }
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
                        verticalArrangement = Arrangement.spacedBy(2.dp)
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
                Box(
                    modifier = Modifier.fillMaxWidth().height(16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (writeCallLogRevocationPending) {
                        Text(
                            "Wird nach App-Neustart wirksam.",
                            color = Color(0xFFB3261E),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }


        }
        if (currentPage == 4) {
        Card(
            modifier = Modifier.fillMaxWidth().alpha(if (nasConfigValid) 1f else 0.45f),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Status", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                if (lastRunAt > 0L) {
                    Text(
                        buildAnnotatedString {
                            append("Zuletzt: ${formatTimestamp(lastRunAt)} – ")
                            withStyle(SpanStyle(color = if (lastRunOk) Color(0xFF2E7D32) else Color(0xFFB3261E))) {
                                append(if (lastRunOk) "erfolgreich" else "fehlgeschlagen")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text("Zuletzt: Noch kein Backup durchgeführt", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    status.ifBlank { "Noch kein Backup ausgeführt." },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (lastRunAt > 0L && !lastRunOk) Color(0xFFB3261E)
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { runBackupNow() },
                    enabled = nasConfigValid && !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (busy) "Bitte warten ..." else "Jetzt sichern")
                }
            }
        }


        }
        if (currentPage == 5) {
            Text(
                "Wiederherstellung",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
            )
            RestoreWizard(config = savedConfig?.takeIf { connectionTestSuccessful })
        }

        if (currentPage == 7) {
            logText = BackupLog.read(context)
            logStartedAt = BackupLog.startedAt(context)
            flowLogText = FlowLog.read(context)
            val logBoxHeight = (LocalConfiguration.current.screenHeightDp * 0.5f).dp
            Text("Log", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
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
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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

        if (currentPage == 6) {
            Text(
                "Über",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
            )
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SynoCourier", style = MaterialTheme.typography.titleLarge)
                    Text("Version: $appVersion", style = MaterialTheme.typography.bodyMedium)
                    Text("© Chialya 2026", style = MaterialTheme.typography.bodyMedium)
                    Text("Zweck", style = MaterialTheme.typography.titleMedium)
                    Text("SynoCourier dient dazu Anruflisten, SMS und Messenger-Backup auf ein eigenes Synology NAS zu sichern.")
                    Text("Entwicklung", style = MaterialTheme.typography.titleMedium)
                    Text("SynoCourier ist ein eigenständiges und privat entwickeltes Projekt.")
                    Text("Datenschutz und Sicherheit", style = MaterialTheme.typography.titleMedium)
                    Text("Die Zugangsdaten werden verschlüsselt auf dem Android-Gerät gespeichert. Die Sicherungsdaten werden an das konfigurierte NAS per HTTPS übertragen.")
                    Text("Hinweis", style = MaterialTheme.typography.titleMedium)
                    Text("Die App wird ohne Gewähr bereitgestellt. Prüfe regelmäßig, ob Sicherungen erfolgreich erstellt wurden, und bewahre zusätzliche Sicherungskopien auf.")
                }
            }
        }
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

@Composable
private fun DashboardStatusCard(title: String, detail: String, ok: Boolean, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = if (ok) Color(0xFF2E7D32) else Color(0xFF8A5A00))
            }
            Text("›", style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    missingColor: Color = Color(0xFFB3261E)
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            if (granted) "Erteilt" else "Nicht erteilt",
            color = if (granted) Color(0xFF2E7D32) else missingColor,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        )
    }
}

private fun formatTimestamp(timestamp: Long): String =
    SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(timestamp))


private data class RestoreBackupItem(
    val name: String,
    val path: String,
    val displayTimestamp: String,
    val detail: String,
    val sortTimestamp: Long
)

private fun loadRestoreBackups(
    context: Context,
    config: BackupConfig,
    module: String
): List<RestoreBackupItem> {
    config.validate()
    val basePath = BackupManager.normalizeBasePath(config.targetPath)
    val moduleFolder = when (module) {
        "sms" -> "SMS"
        "calls" -> "Calls"
        "signal" -> "SignalBackups"
        else -> throw IllegalArgumentException("Unbekanntes Wiederherstellungsmodul.")
    }

    val client = SynologyFileStationClient(context.applicationContext, config)
    try {
        client.login()
        val baseEntry = client.listDirectory(basePath)
            .firstOrNull { it.name == moduleFolder }
            ?: return emptyList()
        if (!baseEntry.isDirectory) {
            throw java.io.IOException("Der NAS-Ordner '$basePath/$moduleFolder' ist keine Verzeichnisstruktur.")
        }

        return client.listDirectory(baseEntry.path).mapNotNull { entry ->
            when (module) {
                "sms", "calls" -> {
                    if (entry.isDirectory || !entry.name.endsWith(".json", ignoreCase = true)) {
                        return@mapNotNull null
                    }
                    val prefix = if (module == "sms") "sms" else "calls"
                    val dateMatch = Regex("""^${prefix}_(\d{4})(?:_(\d{8})(?:_(\d{6}))?)?\.json$""")
                        .matchEntire(entry.name) ?: return@mapNotNull null
                    if (module == "calls" && dateMatch.groupValues[2].isNotBlank()) {
                        return@mapNotNull null
                    }
                    val yearText = dateMatch.groupValues[1]
                    val dateText = dateMatch.groupValues[2].ifBlank { yearText + "0101" }
                    val backupDate = runCatching {
                        java.text.SimpleDateFormat("yyyyMMdd", Locale.ROOT).apply {
                            isLenient = false
                        }.parse(dateText)?.takeIf {
                            java.text.SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(it) == dateText
                        }
                    }.getOrNull()
                    val filenameTimestamp = dateMatch.groupValues[3].takeIf { it.isNotBlank() }?.let { time ->
                        runCatching {
                            java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).apply {
                                isLenient = false
                            }.parse(dateText + "_" + time)?.takeIf {
                                java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(it) == dateText + "_" + time
                            }
                        }.getOrNull()
                    }
                    val legacyTimestamp = if (filenameTimestamp == null) entry.creationTimeMillis?.let { Date(it) } else null
                    val sortTime = filenameTimestamp?.time ?: legacyTimestamp?.time ?: backupDate?.time ?: 0L
                    val displayTime = (filenameTimestamp ?: legacyTimestamp)?.let {
                        val timestampPattern = if (module == "calls") "dd.MM.yyyy HH:mm" else "dd.MM.yyyy HH:mm:ss"
                        java.text.SimpleDateFormat(timestampPattern, Locale.GERMANY).format(it)
                    } ?: backupDate?.let {
                        if (module == "calls") {
                            "Datum nicht verfügbar"
                        } else if (dateMatch.groupValues[2].isBlank()) {
                            java.text.SimpleDateFormat("yyyy", Locale.GERMANY).format(it)
                        } else {
                            java.text.SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY).format(it)
                        }
                    } ?: "Datum nicht lesbar"
                    val displayTimestamp = if (module == "calls") "$yearText - $displayTime" else displayTime
                    RestoreBackupItem(
                        name = entry.name,
                        path = entry.path,
                        displayTimestamp = displayTimestamp,
                        detail = "Datei · ${formatRestoreBackupSize(entry.size)}",
                        sortTimestamp = sortTime
                    )
                }
                else -> {
                    if (!entry.isDirectory || !entry.name.startsWith("signal-backup-")) {
                        return@mapNotNull null
                    }
                    val signalStamp = entry.name.removePrefix("signal-backup-")
                    val parsed = parseRestoreSignalTimestamp(signalStamp)
                    RestoreBackupItem(
                        name = entry.name,
                        path = entry.path,
                        displayTimestamp = parsed?.second ?: "Datum nicht lesbar",
                        detail = "Signal-Backup-Ordner",
                        sortTimestamp = parsed?.first ?: 0L
                    )
                }
            }
        }.sortedWith(compareByDescending<RestoreBackupItem> { it.sortTimestamp }.thenByDescending { it.name })
    } finally {
        client.logoutQuietly()
    }
}

private fun parseRestoreSignalTimestamp(value: String): Pair<Long, String>? {
    val formats = listOf(
        "yyyy-MM-dd-HH-mm-ss" to "dd.MM.yyyy HH:mm:ss",
        "yyyy-MM-dd-HH-mm" to "dd.MM.yyyy HH:mm"
    )
    for ((inputPattern, outputPattern) in formats) {
        val parser = java.text.SimpleDateFormat(inputPattern, Locale.ROOT).apply {
            isLenient = false
        }
        val parsed = runCatching { parser.parse(value) }.getOrNull() ?: continue
        if (parser.format(parsed) != value) continue
        val display = java.text.SimpleDateFormat(outputPattern, Locale.GERMANY).format(parsed)
        return parsed.time to display
    }
    return null
}

private fun formatRestoreBackupSize(size: Long): String = when {
    size >= 1024L * 1024L -> String.format(Locale.GERMANY, "%.1f MB", size / (1024.0 * 1024.0))
    size >= 1024L -> "${size / 1024L} KB"
    else -> "${size} Byte"
}

private fun hasWritableRestoreFolder(context: Context, module: String): Boolean {
    val preferences = context.getSharedPreferences("module_settings", Context.MODE_PRIVATE)
    val key = when (module) {
        "signal" -> "signal_folder_uri"
        "whatsapp" -> "whatsapp_folder_uri"
        else -> return false
    }
    val rawUri = preferences.getString(key, null) ?: return false
    val uri = runCatching { android.net.Uri.parse(rawUri) }.getOrNull() ?: return false
    val persistedWriteGrant = context.contentResolver.persistedUriPermissions.any {
        it.uri == uri && it.isWritePermission
    }
    if (!persistedWriteGrant) return false
    val folder = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull() ?: return false
    if (!folder.exists() || !folder.isDirectory || !folder.canWrite()) return false
    if (module == "signal" && folder.name != "SignalBackups") return false
    return true
}

@Composable
private fun RestoreWizard(config: BackupConfig?) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(0) }
    var selectedModule by remember { mutableStateOf("") }
    var restoreBackups by remember { mutableStateOf<List<RestoreBackupItem>>(emptyList()) }
    var selectedBackupPath by remember { mutableStateOf("") }
    var restoreLoading by remember { mutableStateOf(false) }
    var restoreError by remember { mutableStateOf("") }
    var restoreMode by remember { mutableStateOf("merge") }
    var countdownDone by remember { mutableStateOf(false) }
    var countdownValue by remember { mutableStateOf(10) }
    var swipeProgress by remember { mutableStateOf(0f) }
    var simulatedRestoreSuccess by remember { mutableStateOf(true) }
    var simulatedRestoreProgress by remember { mutableStateOf(0f) }
    var simulatedRestoreStage by remember { mutableStateOf("Vorbereitung …") }
    var actualSignalRestore by remember { mutableStateOf(false) }
    var actualCallRestore by remember { mutableStateOf(false) }
    var actualCallRestoreResult by remember { mutableStateOf<CallLogBackupRestorer.Result?>(null) }
    var actualRestoreError by remember { mutableStateOf("") }
    var actualRestoreResult by remember { mutableStateOf<de.dasuku.synocourier.backup.SignalRestoreResult?>(null) }
    var restoreCompletedFiles by remember { mutableStateOf(0) }
    var restoreTotalFiles by remember { mutableStateOf(0) }
    var restoreScannedDirectories by remember { mutableStateOf(0) }
    val restoreRoleManager = remember { context.getSystemService(RoleManager::class.java) }
    var restoreSmsRoleGranted by remember {
        mutableStateOf(restoreRoleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true)
    }
    var restoreCallWriteGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALL_LOG) == PackageManager.PERMISSION_GRANTED)
    }
    var restoreCallReadGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED)
    }
    var restoreCallWriteDenied by remember { mutableStateOf(false) }
    var restoreSignalFolderValid by remember { mutableStateOf(hasWritableRestoreFolder(context, "signal")) }
    val restoreLifecycleOwner = context as? LifecycleOwner
    fun refreshRestoreRequirement() {
        restoreSmsRoleGranted = restoreRoleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
        restoreCallWriteGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.WRITE_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
        restoreCallReadGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
        restoreCallWriteDenied = !restoreCallWriteGranted || !restoreCallReadGranted
        restoreSignalFolderValid = hasWritableRestoreFolder(context, "signal")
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
    val restoreRequirementGranted = when (selectedModule) {
        "sms" -> restoreSmsRoleGranted
        "calls" -> restoreCallWriteGranted && restoreCallReadGranted
        "signal" -> restoreSignalFolderValid
        "whatsapp" -> hasWritableRestoreFolder(context, "whatsapp")
        else -> false
    }

    val moduleLabel = when (selectedModule) {
        "sms" -> "SMS"
        "calls" -> "Anrufliste"
        "signal" -> "Signal"
        "whatsapp" -> "WhatsApp"
        else -> "Modul"
    }
    val selectedBackup = restoreBackups.firstOrNull { it.path == selectedBackupPath }
    val restoreMethodLabel = if (selectedModule == "calls") {
        "Nur fehlende Einträge"
    } else if (restoreMode == "replace") {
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
        if (selectedModule == "calls") restoreMode = "merge"
    }

    LaunchedEffect(step, selectedModule, config) {
        if (step == 1) {
            restoreBackups = emptyList()
            selectedBackupPath = ""
            restoreError = ""
            if (config == null) {
                restoreError = "Bitte zuerst eine gespeicherte NAS-Verbindung erfolgreich testen."
                return@LaunchedEffect
            }
            restoreLoading = true
            try {
                val found = withContext(Dispatchers.IO) {
                    loadRestoreBackups(context.applicationContext, config, selectedModule)
                }
                restoreBackups = found
                selectedBackupPath = found.firstOrNull()?.path.orEmpty()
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

    LaunchedEffect(step, selectedModule, selectedBackupPath, restoreMode) {
        if (step != 5) return@LaunchedEffect
        simulatedRestoreProgress = 0f
        restoreCompletedFiles = 0
        restoreTotalFiles = 0
        restoreScannedDirectories = 0
        actualRestoreResult = null
        actualCallRestoreResult = null
        actualSignalRestore = false
        actualCallRestore = false
        actualRestoreError = ""

        if (selectedModule == "signal") {
            actualSignalRestore = true
            simulatedRestoreStage = "NAS-Verbindung wird aufgebaut …"
            try {
                val restoreConfig = config
                    ?: throw IllegalStateException("Die gespeicherte NAS-Verbindung fehlt.")
                val result = withContext(Dispatchers.IO) {
                    SignalBackupRestorer.restore(
                        context.applicationContext,
                        restoreConfig,
                        selectedBackupPath,
                        replaceExisting = restoreMode == "replace"
                    ) { progress ->
                        withContext(Dispatchers.Main) {
                            restoreCompletedFiles = progress.completedFiles
                            restoreTotalFiles = progress.totalFiles
                            restoreScannedDirectories = progress.scannedDirectories
                            simulatedRestoreProgress = progress.fraction
                            simulatedRestoreStage = progress.stage
                        }
                    }
                }
                actualRestoreResult = result
                simulatedRestoreSuccess = true
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                actualRestoreError = e.message?.takeIf { it.isNotBlank() }
                    ?: "Unbekannter Fehler bei der Signal-Wiederherstellung."
                simulatedRestoreSuccess = false
            }
            step = 6
        } else if (selectedModule == "calls") {
            actualCallRestore = true
            simulatedRestoreStage = "Anruflisten-Backup wird geladen …"
            try {
                val restoreConfig = config
                    ?: throw IllegalStateException("Die gespeicherte NAS-Verbindung fehlt.")
                val result = withContext(Dispatchers.IO) {
                    CallLogBackupRestorer.restore(
                        context.applicationContext,
                        restoreConfig,
                        selectedBackupPath
                    ) { progress ->
                        withContext(Dispatchers.Main) {
                            restoreCompletedFiles = progress.completedRecords
                            restoreTotalFiles = progress.totalRecords
                            simulatedRestoreProgress = progress.fraction
                            simulatedRestoreStage = progress.stage
                        }
                    }
                }
                actualCallRestoreResult = result
                simulatedRestoreSuccess = true
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                actualRestoreError = e.message?.takeIf { it.isNotBlank() }
                    ?: "Unbekannter Fehler bei der Anruflisten-Wiederherstellung."
                simulatedRestoreSuccess = false
            }
            step = 6
        } else {
            val stages = listOf(
                0.01f to "Backup wird vorbereitet …",
                0.20f to "Backup-Inhalt wird geprüft …",
                0.42f to "Einträge werden abgeglichen …",
                0.68f to "Daten werden übertragen (Simulation) …",
                0.90f to "Abschluss wird vorbereitet …"
            )
            repeat(50) { index ->
                kotlinx.coroutines.delay(120)
                simulatedRestoreProgress = (index + 1) / 50f
                simulatedRestoreStage = stages.lastOrNull { simulatedRestoreProgress >= it.first }?.second
                    ?: stages.first().second
            }
            simulatedRestoreStage = "Simulation abgeschlossen"
            step = 6
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                            onClick = { selectedModule = "sms" }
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
                            onClick = { selectedModule = "calls" }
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
                            onClick = { selectedModule = "signal" }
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
                            selected = false,
                            enabled = false,
                            onClick = {}
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_restore_whatsapp),
                                contentDescription = "WhatsApp (noch nicht verfügbar)",
                                tint = Color.Black,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                    Button(
                        onClick = { step = 1 },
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
                                                .clickable { selectedBackupPath = backup.path }
                                                .padding(vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                                        ) {
                                            Icon(
                                                if (selectedModule == "signal") Icons.Filled.FolderOpen else if (selectedModule == "sms") Icons.Filled.Sms else Icons.Filled.Call,
                                                contentDescription = null,
                                                tint = Color(0xFF2B2418),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(backup.displayTimestamp, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            }
                                            if (selectedBackupPath == backup.path) {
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
                        onClick = {
                            if (selectedModule == "calls") {
                                refreshRestoreRequirement()
                                val callsRestoreRequirementGranted =
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALL_LOG) == PackageManager.PERMISSION_GRANTED &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED
                                if (callsRestoreRequirementGranted) {
                                    countdownDone = false
                                    countdownValue = 10
                                    swipeProgress = 0f
                                    step = 4
                                } else {
                                    step = 3
                                }
                            } else {
                                step = 2
                            }
                        },
                        enabled = !restoreLoading && restoreError.isBlank() && selectedBackup != null,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Weiter") }
                }
                2 -> {
                    RestoreModeCard(
                        selected = restoreMode == "merge",
                        title = "Nur fehlende Einträge",
                        description = if (selectedModule == "signal") {
                            "Fehlende Dateien ergänzen. Bereits vorhandene Dateien bleiben erhalten."
                        } else {
                            "Nur Einträge ergänzen, die auf dem Gerät noch fehlen. Vorhandene Einträge bleiben unverändert."
                        },
                        recommended = true,
                        symbol = Icons.Filled.FolderOpen,
                        onClick = { restoreMode = "merge" }
                    )
                    if (selectedModule != "calls") {
                        RestoreModeCard(
                            selected = restoreMode == "replace",
                            title = "Vollständiger Ersatz",
                            description = when (selectedModule) {
                                "signal" -> "Alle Dateien des ausgewählten Backups lokal überschreiben oder ergänzen. Zusätzliche lokale Dateien und andere Backup-Ordner bleiben erhalten."
                                else -> "Die vorhandenen Daten dieses Moduls durch den Inhalt des ausgewählten Backups ersetzen."
                            },
                            recommended = false,
                            symbol = Icons.Filled.Folder,
                            onClick = { restoreMode = "replace" }
                        )
    
                    }
                    Button(
                        onClick = {
                            refreshRestoreRequirement()
                            if (restoreRequirementGranted) {
                                countdownDone = false
                                countdownValue = 10
                                swipeProgress = 0f
                                step = 4
                            } else {
                                step = 3
                            }
                        },
                        enabled = selectedBackup != null,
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
                        else -> "Der unter Backup ausgewählte WhatsApp-Ordner muss vorhanden sein und ein gültiger Schreibzugriff bestehen. Prüfe den Ordner unter Backup → Einstellungen."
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
                    Button(
                        onClick = {
                            refreshRestoreRequirement()
                            if (restoreRequirementGranted) {
                                countdownDone = false
                                countdownValue = 10
                                swipeProgress = 0f
                                step = 4
                            }
                        },
                        enabled = requirementGranted,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Weiter") }
                }
                4 -> {
                    val warningColor = if (restoreMode == "replace" && selectedModule != "calls") {
                        Color(0xFFB3261E)
                    } else {
                        Color(0xFFB26A00)
                    }
                    val warningText = if (selectedModule == "calls") {
                        buildAnnotatedString {
                            append("Bei der Anruflisten-Wiederherstellung werden ausschließlich fehlende Einträge ergänzt. Vorhandene lokale Anrufe bleiben unverändert. Möchtest du die Wiederherstellung wirklich starten?")
                        }
                    } else if (restoreMode == "replace" && selectedModule == "signal") {
                        buildAnnotatedString {
                            append("Alle Dateien des ausgewählten NAS-Backups werden auf dem Handy ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append("vollständig ersetzt")
                            }
                            append(". Zusätzliche lokale Dateien und andere Signal-Backup-Ordner bleiben erhalten. Möchtest du die Wiederherstellung wirklich starten?")
                        }
                    } else if (restoreMode == "replace") {
                        buildAnnotatedString {
                            append("Beim Start der Wiederherstellung werden vorhandene Daten auf deinem Handy überschrieben und durch die zuvor ausgewählten Sicherungsdaten ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append("vollständig ersetzt")
                            }
                            append(". Dabei können aktuelle Daten verloren gehen, welche nicht in der Sicherung enthalten sind. Möchtest du die Wiederherstellung wirklich starten?")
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
                                RestoreInfoRow("Backup-Datum", selectedBackup?.displayTimestamp.orEmpty())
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
                                simulatedRestoreProgress = 0f
                                simulatedRestoreStage = "Vorbereitung …"
                                step = 5
                            }
                        )
                    }
                }
                5 -> {
                    val simulatedTotal = when (selectedModule) {
                        "sms" -> 12
                        "calls" -> 8
                        else -> 24
                    }
                    val actualRestoreActive = actualSignalRestore || actualCallRestore
                    val progressTotal = if (actualRestoreActive) restoreTotalFiles else simulatedTotal
                    val progressCompleted = if (actualRestoreActive) restoreCompletedFiles
                        else (simulatedTotal * simulatedRestoreProgress).toInt()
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
                                RestoreInfoRow("Backup-Datum", selectedBackup?.displayTimestamp.orEmpty())
                                RestoreInfoRow("Methode", restoreMethodLabel)
                            }
                        }
                        CircularProgressIndicator(modifier = Modifier.size(58.dp), strokeWidth = 5.dp, color = Color(0xFF2685B8))
                        Text("Wiederherstellung läuft", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                        Text(simulatedRestoreStage, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), textAlign = TextAlign.Center)
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Fortschritt", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    if (actualSignalRestore && progressTotal == 0) "$restoreScannedDirectories Ordner geprüft"
                                    else if (actualSignalRestore) "$progressCompleted von $progressTotal Dateien"
                                    else if (actualCallRestore) "$progressCompleted von $progressTotal Einträge"
                                    else "$progressCompleted von $progressTotal",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Box(Modifier.fillMaxWidth().height(9.dp).clip(MaterialTheme.shapes.small).background(Color(0xFFD8E5D8))) {
                                Box(Modifier.fillMaxWidth(simulatedRestoreProgress).height(9.dp).background(Color(0xFF35A853)))
                            }
                            Text("${(simulatedRestoreProgress * 100).toInt()} %", modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End)
                        }
                        Text(
                            when {
                                actualSignalRestore && restoreMode == "replace" ->
                                    "Dateien des ausgewählten Backups werden lokal ersetzt oder ergänzt; zusätzliche lokale Dateien bleiben erhalten."
                                actualSignalRestore ->
                                    "Es werden ausschließlich fehlende Dateien in SignalBackups ergänzt."
                                actualCallRestore ->
                                    "Es werden ausschließlich fehlende Anruflisteneinträge ergänzt; vorhandene bleiben unverändert."
                                else ->
                                    "Simulation – es werden keine Daten auf dem Gerät oder NAS kopiert oder verändert."
                            },
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                6 -> {
                    val resultText = when {
                        actualSignalRestore -> {
                            if (simulatedRestoreSuccess) {
                                val result = actualRestoreResult
                                if (restoreMode == "replace") {
                                    "${result?.filesAdded ?: 0} Dateien wurden ergänzt und ${result?.filesReplaced ?: 0} vorhandene Dateien ersetzt. Zusätzliche lokale Dateien blieben erhalten. Öffne anschließend Signal und starte dort den Import."
                                } else {
                                    "${result?.filesAdded ?: 0} Dateien wurden ergänzt. ${result?.filesAlreadyPresent ?: 0} bereits vorhandene Dateien blieben unverändert. Öffne anschließend Signal und starte dort den Import."
                                }
                            } else if (restoreMode == "replace") {
                                "Die Signal-Dateien konnten nicht vollständig ersetzt werden: $actualRestoreError. Bereits erfolgreich verarbeitete Dateien bleiben erhalten; zusätzliche lokale Dateien werden nicht gelöscht. Bitte sende die Log-Datei an den Ersteller."
                            } else {
                                "Die Signal-Dateien konnten nicht vollständig bereitgestellt werden: $actualRestoreError. Bereits vorhandene Dateien wurden nicht überschrieben oder gelöscht. Bereits ergänzte Dateien bleiben erhalten; ein erneuter Lauf ergänzt nur noch fehlende Dateien. Bitte sende die Log-Datei an den Ersteller."
                            }
                        }
                        actualCallRestore -> {
                            if (simulatedRestoreSuccess) {
                                val result = actualCallRestoreResult
                                "${result?.recordsInserted ?: 0} fehlende Anruflisteneinträge ergänzt. ${result?.recordsUnchanged ?: 0} bereits vorhandene Einträge blieben unverändert."
                            } else {
                                "Die Anruflisteneinträge konnten nicht vollständig ergänzt werden: $actualRestoreError. Vorhandene Anrufe blieben unverändert; bereits ergänzte Einträge bleiben erhalten. Bitte sende die Log-Datei an den Ersteller."
                            }
                        }
                        simulatedRestoreSuccess -> when (selectedModule) {
                            "sms" -> "12 SMS-Einträge wurden wiederhergestellt. Das Backup war vollständig."
                            "calls" -> "8 Anruflisteneinträge wurden wiederhergestellt. Das Backup war nicht vollständig."
                            "signal", "whatsapp" -> "24 Dateien wurden wiederhergestellt. Das Backup war vollständig."
                            else -> "Die Wiederherstellung wurde erfolgreich abgeschlossen."
                        }
                        else -> when (selectedModule) {
                            "sms" -> "Die SMS-Einträge konnten nicht vollständig wiederhergestellt werden. Bitte sende die Log-Datei an den Ersteller."
                            "calls" -> "Die Anruflisteneinträge konnten nicht vollständig wiederhergestellt werden. Bitte sende die Log-Datei an den Ersteller."
                            "signal", "whatsapp" -> "Die Backup-Dateien konnten nicht vollständig wiederhergestellt werden. Bitte sende die Log-Datei an den Ersteller."
                            else -> "Die Wiederherstellung ist fehlgeschlagen. Bitte sende die Log-Datei an den Ersteller."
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
                                RestoreInfoRow("Backup-Datum", selectedBackup?.displayTimestamp.orEmpty())
                                RestoreInfoRow(
                                    "Methode",
                                    restoreMethodLabel
                                )
                            }
                        }
                        Icon(
                            imageVector = if (simulatedRestoreSuccess) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                            contentDescription = if (simulatedRestoreSuccess) "Erfolgreich" else "Fehlgeschlagen",
                            tint = if (simulatedRestoreSuccess) Color(0xFF2E7D32) else Color(0xFFB3261E),
                            modifier = Modifier.padding(bottom = 12.dp).size(76.dp)
                        )
                        Text(
                            resultText,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 21.dp),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                            color = if (simulatedRestoreSuccess) MaterialTheme.colorScheme.onSurface else Color(0xFFB3261E),
                            textAlign = TextAlign.Center
                        )
                        if (selectedModule == "sms") {
                            Text("Standard-SMS-App zurückstellen", style = MaterialTheme.typography.titleMedium)
                            Text("Stelle anschließend deine vorherige SMS-App wieder als Standard ein.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Auch dieser Schritt wird in der Testversion nur angezeigt.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = {
                                step = 0
                                simulatedRestoreProgress = 0f
                                simulatedRestoreStage = "Vorbereitung …"
                                selectedModule = ""
                                restoreBackups = emptyList()
                                selectedBackupPath = ""
                                restoreMode = "merge"
                                countdownDone = false
                                countdownValue = 10
                                swipeProgress = 0f
                            },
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
                    .then(if (step in 1..4) Modifier.clickable { step -= 1 } else Modifier),
                color = if (step >= 5) MaterialTheme.colorScheme.onSurfaceVariant else if (step >= 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge
            )
            if (step == 6) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        "Ergebnis: ${if (simulatedRestoreSuccess) "Erfolgreich" else "Fehlgeschlagen"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Switch(
                        checked = simulatedRestoreSuccess,
                        onCheckedChange = { simulatedRestoreSuccess = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun RestoreModuleCard(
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
private fun SignalRestoreIcon(tint: Color, modifier: Modifier = Modifier) {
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
private fun WhatsAppRestoreIcon(tint: Color, modifier: Modifier = Modifier) {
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
private fun RestoreStatusChip(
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

@Composable
private fun RestoreInfoRow(label: String, value: String) {
    Text(
        "$label: $value",
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodySmall,
        color = Color(0xFF2B2418)
    )
}

@Composable
private fun RestoreWarningIcon(tint: Color, modifier: Modifier = Modifier) {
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
private fun RestoreSwipeControl(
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
private fun RestoreModeCard(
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
private fun RestoreResultRow(label: String, result: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF2E7D32), modifier = Modifier.size(16.dp))
            Text(result, color = Color(0xFF2E7D32), style = MaterialTheme.typography.labelSmall)
        }
    }
}