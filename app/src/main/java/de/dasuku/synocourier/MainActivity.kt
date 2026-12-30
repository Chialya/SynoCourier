package de.dasuku.synocourier

import android.app.Activity
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import de.dasuku.synocourier.backup.BackupRuntimeSettings
import de.dasuku.synocourier.backup.BackupScheduler
import de.dasuku.synocourier.backup.FlowLog
import de.dasuku.synocourier.backup.RunCoordinator
import de.dasuku.synocourier.backup.SmsAppReminder
import de.dasuku.synocourier.permissions.Requirements
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private val appBarTitleFontSize = 24.sp

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()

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
                    BackupScreen(model)
                }
            }
        }
    }
}

@Composable
private fun BackupScreen(model: MainViewModel) {
    val context = LocalContext.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val landscapeNavigationInset = WindowInsets.navigationBars.asPaddingValues().calculateEndPadding(LayoutDirection.Ltr)
    val pageHorizontalPadding = if (isLandscape) {
        PaddingValues(start = landscapeNavigationInset, end = 0.dp)
    } else {
        PaddingValues(horizontal = 18.dp)
    }
    // Übersteht einen Neubau der Ansicht; eine fertige SMS-Wiederherstellung ohne Zurückstellen der SMS-App öffnet Seite 5.
    var currentPage by rememberSaveable {
        mutableStateOf(if (savedRestoreState(context) != null) 5 else 1)
    }
    // Reihenfolge wie im Menü; gilt auch für das Blättern per Wischgeste.
    val menuPages = listOf(
        tr(R.string.startseite) to 1,
        tr(R.string.berechtigungen) to 2,
        tr(R.string.verbindung) to 3,
        tr(R.string.backup) to 4,
        tr(R.string.wiederherstellung) to 5,
        tr(R.string.log) to 7,
        tr(R.string.ueber) to 6
    )
    var swipeDistance by remember { mutableStateOf(0f) }
    val swipeThresholdPx = with(LocalDensity.current) { 60.dp.toPx() }
    var menuExpanded by remember { mutableStateOf(false) }
    BackHandler(enabled = currentPage != 1) { currentPage = 1 }
    val logExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> if (uri != null) model.exportLog(uri) }
    val focusManager = LocalFocusManager.current
    val signalFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) model.onSignalFolderPicked(uri)
    }
    // Ordnerauswahl direkt im WhatsApp-Ordner öffnen; gibt es ihn nicht, zeigt Android den üblichen Start.
    val whatsAppPickerStart = remember {
        android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:${de.dasuku.synocourier.backup.WhatsAppSyncPlan.SOURCE_PATH}")
    }
    val whatsappFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) model.onWhatsAppFolderPicked(uri)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> model.onPermissionsResult() }
    val lifecycleOwner = context as? LifecycleOwner
    val hasRequestableRuntimePermissions = model.runtimePermissions.any { permission ->
        !Requirements.isGranted(context, permission) &&
            (permission !in model.requestedRuntimePermissions ||
                (context as? Activity)?.shouldShowRequestPermissionRationale(permission) == true)
    }

    LaunchedEffect(Unit) {
        FlowLog.event(context, "APP", "App gestartet")
        FlowLog.event(context, "SYSTEM", de.dasuku.synocourier.backup.SystemDiagnostics.describe(context))
        launch(Dispatchers.IO) {
            runCatching { de.dasuku.synocourier.backup.SystemDiagnostics.recheckBlockedDataStatus(context, "App-Start") }
        }
        model.refreshPermissionStatus()
        model.refreshBackgroundRequirements()
    }

    LaunchedEffect(
        model.autoBackupAvailability.isAvailable,
        model.dailyEnabled,
        model.backgroundRequirementsInitialized
    ) { model.reconcileSchedule() }

    LaunchedEffect(model.testLockSeconds) {
        if (model.testLockSeconds > 0) {
            kotlinx.coroutines.delay(1000)
            model.testLockSeconds--
        }
    }

    LaunchedEffect(model.saving) {
        if (model.saving) {
            kotlinx.coroutines.delay(1400)
            model.saving = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) model.onResume()
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }
    // Ergebnisse von Worker-Läufen (geplant/Exaktzeit) sofort übernehmen, ohne App-Neustart.
    DisposableEffect(Unit) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            model.onStoredResultChanged()
        }
        BackupRuntimeSettings.registerChangeListener(context, listener)
        onDispose { BackupRuntimeSettings.unregisterChangeListener(context, listener) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            model.externalBackupRunning = RunCoordinator.running() == RunCoordinator.BACKUP
            kotlinx.coroutines.delay(1000)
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
                    IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Filled.Menu, contentDescription = tr(R.string.menue), tint = Color(0xFF173344)) }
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
            when (page) {
                1 -> HomePage(model)
                2 -> PermissionsPage(model, hasRequestableRuntimePermissions) {
                    permissionLauncher.launch(model.markPermissionsRequested())
                }
                3 -> ConnectionPage(model)
                4 -> BackupPage(
                    model,
                    onPickSignalFolder = { signalFolderPicker.launch(null) },
                    onPickWhatsAppFolder = { whatsappFolderPicker.launch(whatsAppPickerStart) }
                )
                5 -> {
                    PageTitle(tr(R.string.wiederherstellung), 5)
                    RestoreWizard(config = model.savedConfig?.takeIf { model.connectionTestSuccessful })
                }
                6 -> AboutPage(model.appVersion)
                7 -> LogPage(model, onExportLog = { logExportLauncher.launch("SynoCourier-Backup-Log.txt") })
            }
        }
        }
    }

    NasDialogs(model)
}

/** Schalterfarben aller Seiten. */
@Composable
internal fun appSwitchColors() = SwitchDefaults.colors(
    uncheckedThumbColor = Color(0xFF2B2418),
    uncheckedTrackColor = Color(0xFFE2D4B5),
    uncheckedBorderColor = Color(0xFF2B2418),
    disabledUncheckedThumbColor = Color(0xFF2B2418),
    disabledUncheckedTrackColor = Color(0xFFE2D4B5),
    disabledUncheckedBorderColor = Color(0xFF2B2418),
    disabledCheckedTrackColor = Color(0xFFE2D4B5),
    disabledCheckedBorderColor = Color(0xFF2B2418)
)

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
        Text("$label ", style = MaterialTheme.typography.bodyMedium)
        Text(if (ok) "✓ " else "✕ ", color = color, style = MaterialTheme.typography.titleMedium)
        Text(text, color = color, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
