package de.dasuku.synocourier

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import de.dasuku.synocourier.backup.BackupManager
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.network.SynologyFileStationClient.RemoteEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PickerBackground = Color(0xFFECE1CE)
private val PickerBorder = Color(0xFFD2C5B1)
private val PillShape = RoundedCornerShape(50)

/**
 * Zielordner-Auswahl auf der NAS (FileStation), gestaltet wie die Android-Ordnerauswahl:
 * Titel, Pfadleiste mit festem „NAS“-Feld (lange Pfade schieben sich links darunter),
 * Ordnerliste, Plus-Button für neuen Ordner, unten „Abbrechen“ / „OK“.
 * Oberste Ebene = Freigaben; „OK“ übernimmt den aktuell geöffneten Ordner.
 */
@Composable
fun NasFolderPickerDialog(
    config: BackupConfig,
    initialPath: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // null = Ebene der Freigaben. Start im zuletzt gewählten Ordner; ist er nicht (mehr) lesbar, Rückfall auf die Freigaben.
    var currentPath by remember { mutableStateOf(initialPath?.trim()?.trimEnd('/')?.takeIf { it.startsWith("/") && it.length > 1 }) }
    var startFallbackDone by remember { mutableStateOf(false) }
    var folders by remember { mutableStateOf<List<RemoteEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var showNewFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    LaunchedEffect(currentPath) {
        loading = true
        error = ""
        folders = emptyList()
        try {
            folders = withContext(Dispatchers.IO) { BackupManager.listNasFolders(context, config, currentPath) }
            startFallbackDone = true
        } catch (e: Exception) {
            if (!startFallbackDone && currentPath != null) {
                startFallbackDone = true
                currentPath = null
                return@LaunchedEffect
            }
            error = e.message ?: tr(R.string.ordner_konnten_nicht_geladen_werden)
        } finally {
            loading = false
        }
    }

    fun goUp() {
        val path = currentPath ?: return
        currentPath = path.substringBeforeLast('/', "").ifEmpty { null }
    }

    BackHandler(enabled = currentPath != null) { goUp() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = PickerBackground, tonalElevation = 6.dp) {
            Column(modifier = Modifier.padding(top = 24.dp, bottom = 12.dp)) {
                Text(
                    tr(R.string.ordner_auswaehlen),
                    modifier = Modifier.padding(horizontal = 24.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(16.dp))
                Breadcrumb(currentPath = currentPath, onNavigate = { currentPath = it })
                Spacer(Modifier.height(8.dp))

                // Feste Höhe: der Dialog springt beim Wechseln der Ordner nicht.
                Box(modifier = Modifier.fillMaxWidth().height(380.dp)) {
                    when {
                        loading -> CircularProgressIndicator(
                            modifier = Modifier.size(28.dp).align(Alignment.Center),
                            strokeWidth = 2.dp
                        )
                        error.isNotEmpty() -> Text(
                            tr(R.string.fehler, error),
                            modifier = Modifier.padding(horizontal = 24.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB3261E)
                        )
                        folders.isEmpty() -> Text(
                            tr(R.string.keine_unterordner),
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(folders, key = { it.path }) { folder ->
                                FolderRow(name = folder.name) { currentPath = folder.path }
                            }
                        }
                    }
                    // Plus-Button für einen neuen Ordner (nicht auf der Ebene der Freigaben).
                    if (currentPath != null && !loading) {
                        FloatingActionButton(
                            onClick = { showNewFolder = true },
                            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 8.dp),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = tr(R.string.neuer_ordner))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text(tr(R.string.abbrechen)) }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        enabled = currentPath != null && !loading,
                        onClick = { currentPath?.let(onSelect) }
                    ) { Text(tr(R.string.ok)) }
                }
            }
        }
    }

    if (showNewFolder) {
        AlertDialog(
            onDismissRequest = { showNewFolder = false; newFolderName = "" },
            containerColor = PickerBackground,
            title = { Text(tr(R.string.neuer_ordner)) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text(tr(R.string.ordnername)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newFolderName.isNotBlank(),
                    onClick = {
                        val parent = currentPath ?: return@TextButton
                        val name = newFolderName
                        showNewFolder = false
                        newFolderName = ""
                        scope.launch {
                            loading = true
                            try {
                                currentPath = withContext(Dispatchers.IO) {
                                    BackupManager.createNasFolder(context, config, parent, name)
                                }
                            } catch (e: Exception) {
                                error = e.message ?: tr(R.string.ordner_konnte_nicht_angelegt_werden)
                                loading = false
                            }
                        }
                    }
                ) { Text(tr(R.string.anlegen)) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolder = false; newFolderName = "" }) { Text(tr(R.string.abbrechen)) }
            }
        )
    }
}

/**
 * Pfadleiste: festes Feld „NAS“ links, rechts daneben die Pfadteile. Ist der Pfad zu lang,
 * wird ans Ende gescrollt, der Anfang schiebt sich unter das „NAS“-Feld. Antippen springt zur Ebene.
 */
@Composable
private fun Breadcrumb(currentPath: String?, onNavigate: (String?) -> Unit) {
    val segments = currentPath?.trimStart('/')?.split('/')?.filter { it.isNotEmpty() }.orEmpty()
    val scrollState = rememberScrollState()
    LaunchedEffect(currentPath, scrollState.maxValue) { scrollState.animateScrollTo(scrollState.maxValue) }

    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(scrollState),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Platz für das darüberliegende „NAS“-Feld.
            Spacer(Modifier.width(76.dp))
            segments.forEachIndexed { index, segment ->
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val last = index == segments.lastIndex
                Text(
                    segment,
                    modifier = Modifier
                        .clickable(enabled = !last) { onNavigate("/" + segments.take(index + 1).joinToString("/")) }
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (last) FontWeight.Bold else FontWeight.Normal),
                    color = if (last) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        // Festes „NAS“-Feld; deckt den nach links geschobenen Pfadanfang ab.
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .background(PickerBackground)
                .padding(end = 4.dp)
        ) {
            Text(
                "NAS",
                modifier = Modifier
                    .clip(PillShape)
                    .border(1.dp, PickerBorder, PillShape)
                    .clickable { onNavigate(null) }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (segments.isEmpty()) FontWeight.Bold else FontWeight.Normal
                ),
                color = if (segments.isEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun FolderRow(name: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(Icons.Outlined.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            name,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}
