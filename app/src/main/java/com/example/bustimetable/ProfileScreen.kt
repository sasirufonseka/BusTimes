package com.example.bustimetable

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.material3.FilledTonalButton
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PROFILE_PREFS = "bustimes_profile_prefs"
private const val KEY_HOME_STOP = "default_home_stop"

private fun loadDefaultStop(ctx: Context): String =
    ctx.getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE).getString(KEY_HOME_STOP, "") ?: ""


private fun saveDefaultStop(ctx: Context, stop: String) {
    ctx.getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE).edit {
        putString(KEY_HOME_STOP, stop.trim())
    }
}

// ---------- TAB 3: PROFILE ----------
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(dao: BusDao) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val routes by dao.routes().collectAsState(initial = emptyList())
    val routeCount by dao.routeCount().collectAsState(initial = 0)
    val busCount by dao.busCount().collectAsState(initial = 0)
    val arrivalCount by dao.arrivalCount().collectAsState(initial = 0)

    var name by remember { mutableStateOf(loadName(ctx)) }
    var defaultStop by remember { mutableStateOf(loadDefaultStop(ctx)) }
    var photoVersion by remember { mutableIntStateOf(0) }
    val photo = remember(photoVersion) { loadProfileImage(ctx) }

    var showNameDialog by remember { mutableStateOf(false) }
    var showStopDialog by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var pendingJson by remember { mutableStateOf<String?>(null) }
    var importPreview by remember { mutableStateOf<List<ExportRoute>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); message = null }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            if (saveProfileImage(ctx, uri)) photoVersion++ else message = "Couldn't use that photo."
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingJson
        pendingJson = null
        if (uri != null && json != null) {
            message = try {
                ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                "Backup saved."
            } catch (e: Exception) {
                "Couldn't save the file."
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                importPreview = parseBackup(readTextLimited(ctx, uri))
            } catch (e: BackupException) {
                message = e.message
            } catch (e: Exception) {
                message = "Couldn't read that file."
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 2.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Project by Sasiru Fonseka · BusTimes",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

    ) { pad ->
        Column(
            modifier = Modifier
                .padding(pad)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ---------- HERO HEADER + CLEAN RIDER CARD ----------
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "BUS TIMES",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Profile",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(22.dp)
                        )
                    }
                }

                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (photo != null) {
                            Image(
                                photo,
                                contentDescription = "Profile photo",
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Surface(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = name.ifBlank { "Your name" },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (name.isBlank()) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { showNameDialog = true },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Edit name",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text(
                                        text = if (photo == null) "Add photo" else "Change photo",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                if (photo != null) {
                                    OutlinedButton(
                                        onClick = { deleteProfileImage(ctx); photoVersion++ },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text(
                                            text = "Remove",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ---------- 3-COLUMN STATS STRIP + BACKUP + CREDIT ----------
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(label = "Routes", value = routeCount, modifier = Modifier.weight(1f))
                    StatTile(label = "Buses", value = busCount, modifier = Modifier.weight(1f))
                    StatTile(label = "Arrivals", value = arrivalCount, modifier = Modifier.weight(1f))
                }

                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "BACKUP & SHARING",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Exports routes and bus times only. Your name, photo and settings stay private.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showExport = true },
                                enabled = routes.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("Export routes") }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("Import routes") }
                        }
                    }
                }


                Spacer(Modifier.height(14.dp))
            }
        }
    }

    if (showNameDialog) {
        var draft by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Your name", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(40) },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    saveName(ctx, draft)
                    name = draft.trim()
                    showNameDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNameDialog = false }) { Text("Cancel") } }
        )
    }

    if (showStopDialog) {
        var stopDraft by remember { mutableStateOf(defaultStop) }
        AlertDialog(
            onDismissRequest = { showStopDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Default boarding stop", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = stopDraft,
                    onValueChange = { stopDraft = it.take(40) },
                    label = { Text("e.g. Panadura or SLIIT") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    saveDefaultStop(ctx, stopDraft)
                    defaultStop = stopDraft.trim()
                    showStopDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showStopDialog = false }) { Text("Cancel") } }
        )
    }

    if (showExport) {
        ExportDialog(
            routes = routes,
            onDismiss = { showExport = false },
            onExport = { ids, includeArrivals ->
                showExport = false
                scope.launch {
                    pendingJson = buildBackupJson(dao, ids, includeArrivals)
                    exportLauncher.launch(if (includeArrivals) "bus-backup.json" else "bus-routes.json")
                }
            }
        )
    }

    importPreview?.let { parsed ->
        ImportPreviewDialog(
            routes = parsed,
            onDismiss = { importPreview = null },
            onConfirm = { includeArrivals ->
                importPreview = null
                val toImport = if (includeArrivals) parsed else parsed.map { r ->
                    r.copy(buses = r.buses.map { it.copy(arrivals = emptyList()) })
                }
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        val imported = importRoutes(dao, toImport)
                        refreshAllWidgets(ctx.applicationContext)
                        imported
                    }
                    message = "Added ${res.routesAdded} routes and ${res.busesAdded} buses" +
                            (if (res.busesSkipped > 0) " (${res.busesSkipped} already existed)" else "")
                }
            }
        )
    }
}

@Composable
private fun StatTile(label: String, value: Int, modifier: Modifier = Modifier) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "$value",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ExportDialog(
    routes: List<BusRoute>,
    onDismiss: () -> Unit,
    onExport: (Set<Long>, Boolean) -> Unit
) {
    var selected by remember { mutableStateOf(routes.map { it.id }.toSet()) }
    var includeArrivals by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Export routes", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Choose routes", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = {
                        selected = if (selected.size == routes.size) emptySet() else routes.map { it.id }.toSet()
                    }) { Text(if (selected.size == routes.size) "Clear all" else "Select all") }
                }
                routes.forEach { r ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            selected = if (r.id in selected) selected - r.id else selected + r.id
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = r.id in selected, onCheckedChange = null)
                        Spacer(Modifier.width(8.dp))
                        Text(r.name)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(
                    Modifier.fillMaxWidth().clickable { includeArrivals = !includeArrivals },
                    verticalAlignment = Alignment.Top
                ) {
                    Checkbox(checked = includeArrivals, onCheckedChange = null)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Include my arrival records")
                        Text(
                            "Dates and times you logged. For your own backup only. Keep this off when sharing.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Text(
                    "Route and destination names are exported exactly as you typed them. Check them before sharing.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(enabled = selected.isNotEmpty(), onClick = { onExport(selected, includeArrivals) }) {
                Text("Export")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ImportPreviewDialog(
    routes: List<ExportRoute>,
    onDismiss: () -> Unit,
    onConfirm: (Boolean) -> Unit
) {
    val hasArrivals = routes.any { r -> r.buses.any { it.arrivals.isNotEmpty() } }
    var includeArrivals by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Import ${routes.size} route${if (routes.size > 1) "s" else ""}?", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                routes.forEach { r ->
                    Text("• ${r.name} (${r.buses.size} buses)")
                }
                Text(
                    "Routes with the same name are merged, and buses you already have are skipped.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
                if (hasArrivals) {
                    Row(
                        Modifier.fillMaxWidth().clickable { includeArrivals = !includeArrivals },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = includeArrivals, onCheckedChange = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Also import arrival records")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(includeArrivals) }) { Text("Import") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}