package de.dasuku.synocourier

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import de.dasuku.synocourier.backup.BackupManager
import de.dasuku.synocourier.backup.BackupRuntimeSettings
import de.dasuku.synocourier.backup.BackupScheduler
import de.dasuku.synocourier.backup.Notifier
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.security.CredentialVault
import android.app.TimePickerDialog
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.rgb(255, 248, 241)
        window.navigationBarColor = android.graphics.Color.rgb(255, 248, 241)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        BackupScheduler.ensureScheduled(this)
        setContent {
            val ink = Color(0xFF2B2418)
            val sand = Color(0xFFEFE2CB)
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
                titleLarge = baseTypography.titleLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                titleMedium = baseTypography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                titleSmall = baseTypography.titleSmall.copy(fontSize = 14.sp),
                bodyLarge = baseTypography.bodyLarge.copy(fontSize = 14.sp),
                bodyMedium = baseTypography.bodyMedium.copy(fontSize = 14.sp),
                bodySmall = baseTypography.bodySmall.copy(fontSize = 12.sp),
                labelLarge = baseTypography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                labelMedium = baseTypography.labelMedium.copy(fontSize = 14.sp),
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
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val roleManager = remember { context.getSystemService(RoleManager::class.java) }
    val backupPermissions = remember {
        arrayOf(Manifest.permission.READ_SMS, Manifest.permission.READ_CALL_LOG)
    }
    val runtimePermissions = remember {
        buildList {
            add(Manifest.permission.READ_SMS)
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT >= 37) add("android.permission.ACCESS_LOCAL_NETWORK")
        }.toTypedArray()
    }

    val initialConfig = remember {
        runCatching { CredentialVault.load(context) }.getOrNull()
    }

    val initialUri = remember { runCatching { URI(initialConfig?.nasUrl.orEmpty()) }.getOrNull() }
    var nasHost by remember { mutableStateOf(initialUri?.host ?: "") }
    var nasPort by remember { mutableStateOf((initialUri?.port?.takeIf { it > 0 } ?: 5001).toString()) }
    var username by remember { mutableStateOf(initialConfig?.username ?: "") }
    var password by remember { mutableStateOf("") }
    var storedPassword by remember { mutableStateOf(initialConfig?.password.orEmpty()) }
    var passwordVisible by remember { mutableStateOf(false) }
    var passwordFocused by remember { mutableStateOf(false) }
    var passwordSaved by remember { mutableStateOf(!initialConfig?.password.isNullOrEmpty()) }
    var targetPath by remember { mutableStateOf(initialConfig?.targetPath ?: "/Software/SynoCourier") }
    var certPin by remember { mutableStateOf(initialConfig?.certPin ?: "") }
    var hourText by remember { mutableStateOf((initialConfig?.backupHour ?: 3).toString()) }
    var minuteText by remember {
        mutableStateOf((initialConfig?.backupMinute ?: 0).toString().padStart(2, '0'))
    }
    var requireCharging by remember { mutableStateOf(initialConfig?.requireCharging ?: false) }
    var securityText by remember {
        mutableStateOf(
            runCatching { CredentialVault.securityLevel() }
                .getOrDefault("Noch kein Android-Keystore-Schlüssel angelegt")
        )
    }
    var permissionsGranted by remember {
        mutableStateOf(
            backupPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }
    var notificationPermissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isDefaultSmsApp by remember {
        mutableStateOf(roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true)
    }
    var dailyEnabled by remember { mutableStateOf(BackupRuntimeSettings.isAutoEnabled(context)) }
    var busy by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveMessage by remember { mutableStateOf("") }
    var connectionInfo by remember { mutableStateOf("") }
    var connectionError by remember { mutableStateOf("") }
    var scheduleMessage by remember { mutableStateOf("") }
    var scheduleBusy by remember { mutableStateOf(false) }
    var localNetworkGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 37 ||
                ContextCompat.checkSelfPermission(context, "android.permission.ACCESS_LOCAL_NETWORK") == PackageManager.PERMISSION_GRANTED
        )
    }
    val appVersion = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unbekannt" }
            .getOrDefault("unbekannt")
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
    var lastRunOk by remember { mutableStateOf(BackupRuntimeSettings.lastRunOk(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        permissionsGranted = backupPermissions.all {
            grants[it] == true ||
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        notificationPermissionGranted = Build.VERSION.SDK_INT < 33 ||
            grants[Manifest.permission.POST_NOTIFICATIONS] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        localNetworkGranted = Build.VERSION.SDK_INT < 37 ||
            grants["android.permission.ACCESS_LOCAL_NETWORK"] == true ||
            ContextCompat.checkSelfPermission(context, "android.permission.ACCESS_LOCAL_NETWORK") == PackageManager.PERMISSION_GRANTED

        status = when {
            !permissionsGranted -> "Für das Backup fehlen die SMS- oder Anruflistenberechtigungen."
            !localNetworkGranted -> "Zugriff auf Geräte im lokalen Netzwerk wurde nicht freigegeben."
            !notificationPermissionGranted -> "Datenzugriff freigegeben. Android-Benachrichtigungen sind noch nicht erlaubt."
            else -> "Alle erforderlichen Berechtigungen wurden erteilt."
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isDefaultSmsApp = roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
        status = if (result.resultCode == Activity.RESULT_OK && isDefaultSmsApp) {
            "SynoCourier ist jetzt als Standard-SMS-App ausgewählt."
        } else {
            "Die Auswahl als Standard-SMS-App wurde nicht abgeschlossen."
        }
    }

    fun currentConfig(): BackupConfig = BackupConfig(
        nasUrl = "https://" + nasHost.trim().removePrefix("https://").removeSuffix("/") + ":" + (nasPort.toIntOrNull() ?: 5001),
        username = username.trim(),
        password = password.ifBlank { storedPassword },
        targetPath = targetPath.trim(),
        backupHour = hourText.toIntOrNull() ?: -1,
        backupMinute = minuteText.toIntOrNull() ?: -1,
        requireCharging = requireCharging,
        certPin = certPin.trim()
    )

    fun saveConfig(): BackupConfig {
        val config = currentConfig()
        securityText = CredentialVault.save(context, config)
        return config
    }

    fun requestRuntimePermissions() {
        permissionLauncher.launch(runtimePermissions)
    }

    fun testConnection() {
        if (Build.VERSION.SDK_INT >= 37 && !localNetworkGranted) {
            connectionError = "Berechtigung ACCESS_LOCAL_NETWORK fehlt. Bitte „Geräte in der Nähe“ erlauben."
            status = "Lokaler Netzwerkzugriff nicht freigegeben."
            requestRuntimePermissions()
            return
        }
        val config = try {
            currentConfig().also { it.validate() }
        } catch (e: Exception) {
            connectionError = e.message ?: "Bitte prüfe die NAS-Einstellungen."
            status = "Verbindungstest konnte nicht gestartet werden."
            return
        }

        scope.launch {
            busy = true
            status = "Verbindung zur NAS wird geprüft ..."
            try {
                val result = withContext(Dispatchers.IO) {
                    BackupManager.testConnection(config)
                }
                status = result.message
                connectionInfo = result.apiInfo
                connectionError = ""
            } catch (e: Exception) {
                connectionError = e.message ?: "Unbekannter Verbindungsfehler"
                status = "Verbindungstest fehlgeschlagen."
                connectionInfo = ""
            } finally {
                busy = false
            }
        }
    }

    fun runBackupNow() {
        if (Build.VERSION.SDK_INT >= 37 && !localNetworkGranted) {
            status = "Für den Zugriff auf die NAS im WLAN wird „Geräte in der Nähe“ benötigt."
            requestRuntimePermissions()
            return
        }
        if (!permissionsGranted) {
            status = "Bitte zuerst den Zugriff auf SMS und Anrufliste freigeben."
            requestRuntimePermissions()
            return
        }

        val config = try {
            saveConfig().also {
                storedPassword = it.password
                password = ""
                passwordVisible = false
                passwordSaved = true
            }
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
                    lastRunAt = BackupRuntimeSettings.lastRunAt(context)
                    lastRunOk = outcome.ok
                    Notifier.show(context, outcome.ok, outcome.message)
                }
            } catch (e: Exception) {
                status = e.message ?: "Backup fehlgeschlagen."
                BackupRuntimeSettings.recordRun(context, false, status)
                lastRunAt = BackupRuntimeSettings.lastRunAt(context)
                lastRunOk = false
                Notifier.show(context, false, status)
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { focusManager.clearFocus() }
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("SynoCourier", style = MaterialTheme.typography.headlineLarge)
            Text("v$appVersion", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "SMS und Anrufliste sicher auf deiner Synology speichern.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFEFE2CB)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Synology NAS", style = MaterialTheme.typography.titleLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("https://", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                    OutlinedTextField(
                        value = nasHost,
                        onValueChange = { nasHost = it.trim().removePrefix("https://").substringBefore("/") },
                        label = { Text("NAS-Adresse", style = MaterialTheme.typography.bodyMedium) },
                        placeholder = { Text("nas.example.de") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.weight(1f)
                    )
                    Text(":", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                    OutlinedTextField(
                        value = nasPort,
                        onValueChange = { nasPort = it.filter(Char::isDigit).take(5) },
                        label = { Text("Port", style = MaterialTheme.typography.bodyMedium) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(84.dp).onFocusChanged { focusState ->
                            if (!focusState.isFocused && nasPort.isBlank()) nasPort = "5001"
                        }
                    )
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("DSM-Benutzername", style = MaterialTheme.typography.bodyMedium) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val showingSavedPasswordPlaceholder =
                    passwordSaved && password.isEmpty() && !passwordFocused
                OutlinedTextField(
                    value = if (showingSavedPasswordPlaceholder) "·····" else password,
                    onValueChange = {
                        password = it
                        passwordSaved = false
                    },
                    label = { Text("Passwort", style = MaterialTheme.typography.bodyMedium) },
                    visualTransformation = if (showingSavedPasswordPlaceholder || (passwordVisible && password.isNotEmpty())) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        autoCorrect = false
                    ),
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = { if (password.isNotEmpty()) passwordVisible = !passwordVisible },
                            enabled = password.isNotEmpty()
                        ) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (passwordVisible) "Passwort verbergen" else "Passwort anzeigen"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().onFocusChanged { focusState ->
                        passwordFocused = focusState.isFocused
                        if (!focusState.isFocused) passwordVisible = false
                    }
                )
OutlinedTextField(
                    value = targetPath,
                    onValueChange = { targetPath = it },
                    label = { Text("Zielordner innerhalb der Freigabe", style = MaterialTheme.typography.bodyMedium) },
                    placeholder = { Text("/Software/SynoCourier") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = certPin,
                    onValueChange = { certPin = it },
                    label = { Text("NAS-Zertifikat SHA-256 (optional)", style = MaterialTheme.typography.bodyMedium) },
                    placeholder = { Text("64 Hex-Zeichen; leer = Android-Systemprüfung") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Bei einem selbstsignierten NAS-Zertifikat kann hier dessen SHA-256-Fingerabdruck hinterlegt werden.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Zugangsdaten: AES-256-GCM, Android Keystore: $securityText",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            try {
                                val saved = saveConfig()
                                storedPassword = saved.password
                                password = ""
                                passwordVisible = false
                                passwordSaved = true
                                status = "Einstellungen verschlüsselt gespeichert."
                                saveMessage = "Einstellungen sicher gespeichert."
                                saving = true
                            } catch (e: Exception) {
                                saveMessage = "Fehler: " + (e.message ?: e.javaClass.simpleName)
                                status = saveMessage
                            }
                        },
                        enabled = !busy && !saving,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (saving) Color(0xFF16834A) else MaterialTheme.colorScheme.primary
                        )
                    ) { Text(if (saving) "Gespeichert ✓" else "Speichern") }
                    Button(
                        onClick = { testConnection() },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (busy) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                                Text("Prüfe ...")
                            }
                        } else Text("Verbindung testen")
                    }
                }
                if (saveMessage.isNotBlank()) {
                    Text(saveMessage, style = MaterialTheme.typography.bodySmall,
                        color = if (saveMessage.startsWith("Fehler:")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        fontFamily = FontFamily.Monospace)
                }
                if (connectionError.isNotBlank()) {
                    Text(
                        "Fehler: " + connectionError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
                if (connectionInfo.isNotBlank()) {
                    Text("Verbindung erfolgreich · DSM-API", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary)
                    Text(
                        connectionInfo,
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF1E5D0)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Backup-Zeitplan", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Tägliche Vollsicherung des laufenden Kalenderjahres. In den ersten Januartagen wird zusätzlich das Vorjahr abgeschlossen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Automatisches Backup", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = dailyEnabled,
                        enabled = !busy && !scheduleBusy,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                scheduleBusy = true
                                scheduleMessage = if (enabled) "Zeitplan wird eingerichtet ..." else "Zeitplan wird deaktiviert ..."
                                try {
                                    if (enabled) {
                                        val saved = saveConfig()
                                        storedPassword = saved.password
                                        password = ""
                                        passwordSaved = true
                                        withContext(Dispatchers.IO) { BackupScheduler.scheduleDaily(context) }
                                        dailyEnabled = true
                                        scheduleMessage = "Zeitplan aktiviert. Nächster Lauf: " + hourText.padStart(2, '0') + ":" + minuteText.padStart(2, '0') + " Uhr."
                                        status = "Tägliches Backup wurde eingeplant."
                                    } else {
                                        withContext(Dispatchers.IO) { BackupScheduler.cancel(context) }
                                        dailyEnabled = false
                                        scheduleMessage = "Zeitplan deaktiviert."
                                        status = "Täglicher Backup-Zeitplan wurde deaktiviert."
                                    }
                                } catch (e: Exception) {
                                    dailyEnabled = false
                                    scheduleMessage = "Fehler: " + (e.cause?.message ?: e.message ?: e.javaClass.simpleName)
                                    status = scheduleMessage
                                } finally {
                                    scheduleBusy = false
                                }
                            }
                        }
                    )
                }
                if (scheduleMessage.isNotBlank()) {
                    Text(scheduleMessage, style = MaterialTheme.typography.bodySmall,
                        color = if (scheduleMessage.startsWith("Fehler:")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        fontFamily = FontFamily.Monospace)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Täglich um " + hourText.padStart(2, '0') + ":" + minuteText.padStart(2, '0') + " Uhr",
                        style = MaterialTheme.typography.titleMedium)
                    TextButton(
                        onClick = {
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
                                                val saved = saveConfig()
                                                storedPassword = saved.password
                                                password = ""
                                                passwordVisible = false
                                                passwordSaved = true
                                                withContext(Dispatchers.IO) { BackupScheduler.scheduleDaily(context) }
                                                scheduleMessage = "Zeitplan aktualisiert."
                                            } catch (e: Exception) {
                                                scheduleMessage = "Fehler: " + (e.cause?.message ?: e.message ?: e.javaClass.simpleName)
                                                status = scheduleMessage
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
                        }
                    ) { Text("✎ Ändern") }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Nur während des Ladens")
                    Switch(
                        checked = requireCharging,
                        onCheckedChange = {
                            requireCharging = it
                            if (dailyEnabled) {
                                scope.launch {
                                    scheduleBusy = true
                                    try {
                                        val saved = saveConfig()
                                        storedPassword = saved.password
                                        password = ""
                                        passwordVisible = false
                                        passwordSaved = true
                                        withContext(Dispatchers.IO) { BackupScheduler.scheduleDaily(context) }
                                        scheduleMessage = "Zeitplan aktualisiert."
                                    } catch (e: Exception) {
                                        scheduleMessage = "Fehler: " + (e.cause?.message ?: e.message ?: e.javaClass.simpleName)
                                        status = scheduleMessage
                                    } finally {
                                        scheduleBusy = false
                                    }
                                }
                            }
                        }
                    )
                }
                Text(
                    if (dailyEnabled) "Zeitplan: aktiviert" else "Zeitplan: deaktiviert",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF1E5D0)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Android-Berechtigungen", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (permissionsGranted) "SMS und Anrufliste: freigegeben"
                    else "SMS und/oder Anrufliste: noch nicht freigegeben",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    if (localNetworkGranted) "Lokales Netzwerk: freigegeben"
                    else "Geräte in der Nähe / lokales Netzwerk: nicht freigegeben",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (localNetworkGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                Text(
                    if (notificationPermissionGranted) "Benachrichtigungen: erlaubt"
                    else "Benachrichtigungen: noch nicht erlaubt",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { requestRuntimePermissions() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Berechtigungen prüfen / anfordern") }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    if (isDefaultSmsApp) "Standard-SMS-App: SynoCourier ist ausgewählt"
                    else "Standard-SMS-App: SynoCourier ist nicht ausgewählt",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = {
                        if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_SMS)) {
                            roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS))
                        } else {
                            status = "Die Android-SMS-Rolle ist auf diesem Gerät nicht verfügbar."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Als Standard-SMS-App auswählen") }
                Text(
                    "Die SMS-/MMS-Empfangs- und Antwortkomponenten bleiben im Manifest erhalten. Die vollständige SMS-/MMS-Wiederherstellung und Nachrichtenoberfläche folgt später; bis dahin sollte SynoCourier nicht als tägliche Nachrichten-App verwendet werden.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF1E5D0)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Backup-Status", style = MaterialTheme.typography.titleLarge)
                if (lastRunAt > 0L) {
                    Text(
                        "Letzter Lauf: ${formatTimestamp(lastRunAt)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        if (lastRunOk) "Letztes Backup erfolgreich" else "Letztes Backup nicht erfolgreich",
                        color = if (lastRunOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Text("Bisher wurde noch kein Backup abgeschlossen.", style = MaterialTheme.typography.bodySmall)
                }
                Text(status, style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = { runBackupNow() },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (busy) "Bitte warten ..." else "Jetzt sichern")
                }
            }
        }
    }
}

private fun formatTimestamp(timestamp: Long): String =
    SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(timestamp))
