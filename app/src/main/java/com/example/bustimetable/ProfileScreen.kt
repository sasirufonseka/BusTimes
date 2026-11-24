package com.example.bustimetable

import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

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
    var photoVersion by remember { mutableIntStateOf(0) }
    val photo = remember(photoVersion) { loadProfileImage(ctx) }

    var showNameDialog by remember { mutableStateOf(false) }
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
        topBar = { TopAppBar(title = { Text("Profile") }) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // ----- personal details -----
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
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
                                .size(72.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Surface(
                            modifier = Modifier.size(72.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(36.dp))
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = name.ifBlank { "Your name" },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = if (name.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TextButton(
                                onClick = { showNameDialog = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) { Text("Edit name") }

                            TextButton(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) { Text(if (photo == null) "Add photo" else "Change photo") }

                            if (photo != null) {
                                TextButton(
                                    onClick = { deleteProfileImage(ctx); photoVersion++ },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) { Text("Remove photo") }
                            }
                        }
                    }
                }
            }

            // ----- stats -----
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatRow("Routes saved", routeCount)
                    StatRow("Bus times saved", busCount)
                    StatRow("Arrivals recorded", arrivalCount)
                }
            }

            // ----- backup and sharing -----
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Route backup and sharing", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Exports routes and bus times only. Your name, photo and settings are never included.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showExport = true },
                            enabled = routes.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        ) { Text("Export routes") }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Import routes") }
                    }
                }
            }
        }
    }

    if (showNameDialog) {
        var draft by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Your name") },
            text = {
                OutlinedTextField(
                    draft, { draft = it.take(40) },
                    label = { Text("Name") },
                    singleLine = true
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
                    val res = importRoutes(dao, toImport)
                    message = "Added ${res.routesAdded} routes and ${res.busesAdded} buses" +
                            (if (res.busesSkipped > 0) " (${res.busesSkipped} already existed)" else "")
                }
            }
        )
    }
}

@Composable
fun StatRow(label: String, value: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Text("$value", style = MaterialTheme.typography.titleMedium)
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
        title = { Text("Export routes") },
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
        title = { Text("Import ${routes.size} route${if (routes.size > 1) "s" else ""}?") },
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