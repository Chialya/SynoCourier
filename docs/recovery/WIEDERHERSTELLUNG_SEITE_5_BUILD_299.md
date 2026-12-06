# Wiederherstellungsseite 5 – Quellcode-Snapshot Build 299

- Branch: `development/next`
- Ausgangscommit: `c7bd26f91c3e27bfb1844dac94c366c027fd629d`
- Quelldatei: `app/src/main/java/de/dasuku/nasbackuptest/MainActivity.kt`
- Unveränderte Sicherung vor der Änderung der fünften Wiederherstellungsseite.
- Enthalten sind die vollständige `RestoreWizard`-Implementierung und die bisherige `RestoreSwipeControl`-Composable.

## RestoreWizard

```kotlin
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
    var countdownValue by remember { mutableStateOf(5) }
    var swipeProgress by remember { mutableStateOf(0f) }
    val restoreRoleManager = remember { context.getSystemService(RoleManager::class.java) }
    var restoreSmsRoleGranted by remember {
        mutableStateOf(restoreRoleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true)
    }
    var restoreCallWriteGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALL_LOG) == PackageManager.PERMISSION_GRANTED)
    }
    var restoreCallWriteDenied by remember { mutableStateOf(false) }
    var restoreSignalFolderValid by remember { mutableStateOf(hasWritableRestoreFolder(context, "signal")) }
    val restoreLifecycleOwner = context as? LifecycleOwner
    fun refreshRestoreRequirement() {
        restoreSmsRoleGranted = restoreRoleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
        restoreCallWriteGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.WRITE_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
        restoreSignalFolderValid = hasWritableRestoreFolder(context, "signal")
    }
    val restoreSmsRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refreshRestoreRequirement() }
    val restoreCallWriteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        restoreCallWriteGranted = granted
        restoreCallWriteDenied = !granted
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
        "calls" -> restoreCallWriteGranted
        "signal" -> restoreSignalFolderValid
        "whatsapp" -> hasWritableRestoreFolder(context, "whatsapp")
        else -> false
    }

    val moduleLabel = when (selectedModule) {
        "sms" -> "SMS"
        "calls" -> "Anrufliste"
        "signal" -> "Signal"
        else -> "Modul"
    }
    val selectedBackup = restoreBackups.firstOrNull { it.path == selectedBackupPath }
    val stepTitle = when (step) {
        0 -> "Modul auswählen"
        1 -> "Backup auswählen"
        2 -> "Wiederherstellungsmodus"
        3 -> "Berechtigungen"
        4 -> "Wiederherstellung starten"
        else -> "Ablauf simuliert"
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
            countdownValue = 5
            repeat(5) {
                kotlinx.coroutines.delay(1000)
                countdownValue = (countdownValue - 1).coerceAtLeast(0)
            }
            countdownDone = true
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
                repeat(6) { index ->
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
                        onClick = { step = 2 },
                        enabled = !restoreLoading && restoreError.isBlank() && selectedBackup != null,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Weiter") }
                }
                2 -> {
                    Text("Ausgewähltes Backup: ${selectedBackup?.displayTimestamp.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    RestoreModeCard(
                        selected = restoreMode == "merge",
                        title = if (selectedModule == "signal") "Zusammenführung" else "Nur fehlende Einträge",
                        description = if (selectedModule == "signal") {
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
                        description = if (selectedModule == "signal") {
                            "Den lokalen SignalBackups-Ordner vollständig durch den Backup-Inhalt ersetzen."
                        } else {
                            "Die vorhandenen Daten dieses Moduls durch den Inhalt des ausgewählten Backups ersetzen."
                        },
                        recommended = false,
                        symbol = Icons.Filled.Folder,
                        onClick = { restoreMode = "replace" }
                    )
                    Button(
                        onClick = {
                            refreshRestoreRequirement()
                            if (restoreRequirementGranted) {
                                countdownDone = false
                                countdownValue = 5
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
                        "calls" -> "Anruflisten-Schreibzugriff"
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
                            "Android hat WRITE_CALL_LOG nicht freigegeben. Prüfe unter App-Info → Berechtigungen, ob Anrufliste zugelassen werden kann. Ist die Berechtigung dort nicht verfügbar, wurde sie vom Installer nicht freigegeben."
                        } else {
                            "Zum Wiederherstellen der Anrufliste benötigt SynoCourier die Berechtigung WRITE_CALL_LOG. Es werden hier nur die Berechtigung und ihre Erteilbarkeit getestet."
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
                                    onClick = { restoreCallWriteLauncher.launch(Manifest.permission.WRITE_CALL_LOG) },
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
                                countdownValue = 5
                                swipeProgress = 0f
                                step = 4
                            }
                        },
                        enabled = requirementGranted,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Weiter") }
                }
                4 -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8F1)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.AccessTime, contentDescription = null, tint = Color(0xFF8A5A00), modifier = Modifier.size(20.dp))
                                    Text("Wartezeit", style = MaterialTheme.typography.titleMedium)
                                }
                                RestoreStatusChip(
                                    if (countdownDone) "Abgeschlossen" else "${countdownValue} Sekunden",
                                    if (countdownDone) Color(0xFFE1F1E4) else Color(0xFFFFE9BD),
                                    if (countdownDone) Color(0xFF236B35) else Color(0xFF805400)
                                )
                            }
                            Text(
                                if (countdownDone) "Du kannst jetzt mit der Wischbewegung fortfahren." else "Bitte warte, bis der Countdown abgelaufen ist.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8F1)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Ziehe den Pfeil vollständig nach rechts, um fortzufahren.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            RestoreSwipeControl(
                                enabled = countdownDone,
                                progress = swipeProgress,
                                onProgressChange = { swipeProgress = it },
                                onComplete = { step = 5 }
                            )
                        }
                    }
                }
                5 -> {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Simuliert", tint = Color(0xFF2E7D32), modifier = Modifier.size(26.dp))
                        Text("Ablauf simuliert", style = MaterialTheme.typography.titleMedium)
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8F1)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            RestoreResultRow(moduleLabel, "Nur simuliert")
                            Text(
                                "Ausgewähltes Backup: ${selectedBackup?.displayTimestamp.orEmpty()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Modus: ${if (restoreMode == "merge") if (selectedModule == "signal") "Zusammenführung" else "Nur fehlende Einträge" else "Vollständiger Ersatz"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (selectedModule == "sms") {
                        Text("Standard-SMS-App zurückstellen", style = MaterialTheme.typography.titleMedium)
                        Text("Stelle anschließend deine vorherige SMS-App wieder als Standard ein.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Auch dieser Schritt wird in der Testversion nur angezeigt.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = {
                            step = 0
                            selectedModule = ""
                            restoreBackups = emptyList()
                            selectedBackupPath = ""
                            restoreMode = "merge"
                            countdownDone = false
                            countdownValue = 5
                            swipeProgress = 0f
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Abschließen") }
                }
            }

            Text(
                "Zurück",
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(end = 12.dp)
                    .alpha(if (step >= 1) 1f else 0.38f)
                    .then(if (step >= 1) Modifier.clickable { step -= 1 } else Modifier),
                color = if (step >= 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge
            )
            if (step == 5) {
                Text("Testmodus: Es wurden keine Daten auf dem Gerät oder NAS verändert.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
```

## RestoreSwipeControl

```kotlin
@Composable
private fun RestoreSwipeControl(
    enabled: Boolean,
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

        Text(
            if (enabled) "Zum Starten wischen" else "Wartezeit läuft …",
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.align(Alignment.Center)
        )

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
```
