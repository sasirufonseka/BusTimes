package com.example.bustimetable

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// ---------- SCREEN 1: ROUTES (M3) ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteListScreen(dao: BusDao, onOpen: (BusRoute) -> Unit) {
    val routes by dao.routes().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }
    var editingRoute by remember { mutableStateOf<BusRoute?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Bus Routes", fontWeight = FontWeight.Bold)
                        Text(
                            "${routes.size} saved routes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add route") }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (routes.isEmpty()) {
                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("No routes yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Tap '+ Add route' below to create your first bus route and add departure times.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(routes, key = { it.id }) { r ->
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(r) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = r.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Tap to view or add bus times",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { editingRoute = r }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit route")
                        }
                        IconButton(onClick = { scope.launch { dao.deleteRoute(r) } }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete route",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        RouteEditorDialog(
            title = "Add route",
            initialName = "",
            onDismiss = { showAdd = false },
            onSave = { formattedName ->
                scope.launch { dao.addRoute(BusRoute(name = formattedName)) }
                showAdd = false
            }
        )
    }

    editingRoute?.let { routeToEdit ->
        RouteEditorDialog(
            title = "Edit route",
            initialName = routeToEdit.name,
            onDismiss = { editingRoute = null },
            onSave = { formattedName ->
                scope.launch { dao.updateRoute(routeToEdit.copy(name = formattedName)) }
                editingRoute = null
            }
        )
    }
}

// ---------- ADD / EDIT ROUTE DIALOG (ROUTE NO + START + ⇄ + END) ----------
@Composable
fun RouteEditorDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    // Parse existing "100 Panadura - Colombo" if editing
    val parsed = remember(initialName) {
        val trimmed = initialName.trim()
        val match = Regex("^(\\d+[A-Za-z]?)\\s+(.*)$").find(trimmed)
        val no = match?.groupValues?.get(1).orEmpty()
        val rest = match?.groupValues?.get(2) ?: trimmed
        val parts = rest.split("-", "→").map { it.trim() }
        Triple(
            no,
            parts.getOrElse(0) { "" },
            parts.getOrElse(1) { "" }
        )
    }

    var routeNo by remember { mutableStateOf(parsed.first) }
    var start by remember { mutableStateOf(parsed.second) }
    var end by remember { mutableStateOf(parsed.third) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = routeNo,
                    onValueChange = { routeNo = it },
                    label = { Text("Route No (e.g. 100)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = start,
                    onValueChange = { start = it },
                    label = { Text("Start (e.g. Panadura)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            val tmp = start
                            start = end
                            end = tmp
                        }
                    ) {
                        Text("⇄", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedTextField(
                    value = end,
                    onValueChange = { end = it },
                    label = { Text("End (e.g. Colombo)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = start.isNotBlank() && end.isNotBlank(),
                onClick = {
                    val prefix = if (routeNo.isNotBlank()) "${routeNo.trim()} " else ""
                    val full = "$prefix${start.trim()} - ${end.trim()}".take(60)
                    onSave(full)
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ---------- SCREEN 2: BUSES ON A ROUTE (M3 + EDIT BUS) ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusListScreen(dao: BusDao, route: BusRoute, onBack: () -> Unit) {
    val buses by dao.buses(route.id).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }
    var editingBus by remember { mutableStateOf<Bus?>(null) }
    var detailBus by remember { mutableStateOf<Bus?>(null) }

    var now by remember { mutableIntStateOf(LocalTime.now().let { it.hour * 60 + it.minute }) }
    LaunchedEffect(Unit) {
        while (true) {
            val t = LocalTime.now()
            now = t.hour * 60 + t.minute
            delay(30_000)
        }
    }
    val nextId = buses.firstOrNull { it.minutes >= now }?.id
    val (nextBg, nextFg) = nextBusColors()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(route.name, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add time") }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(buses, key = { it.id }) { b ->
                val isNext = b.id == nextId
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { detailBus = b },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isNext) nextBg else MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = if (isNext) nextFg else MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = fmt(b.minutes),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (isNext) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = "Next bus",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${b.type} • from ${b.startName}",
                                style = MaterialTheme.typography.bodyMedium
                            )

                            b.via?.let { v ->
                                val (bg, fg) = viaColors(v)
                                Spacer(Modifier.height(6.dp))
                                Surface(color = bg, contentColor = fg, shape = MaterialTheme.shapes.small) {
                                    Text(
                                        text = "via $v",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { editingBus = b }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit time")
                        }
                        IconButton(onClick = { scope.launch { dao.deleteBus(b) } }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete")
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        BusEditorDialog(
            title = "Add bus time",
            dao = dao,
            route = route,
            initialBus = null,
            onDismiss = { showAdd = false },
            onSave = { type, start, min, via ->
                scope.launch {
                    dao.addBus(Bus(routeId = route.id, type = type, startName = start, minutes = min, via = via))
                }
                showAdd = false
            }
        )
    }

    editingBus?.let { busToEdit ->
        BusEditorDialog(
            title = "Edit bus time",
            dao = dao,
            route = route,
            initialBus = busToEdit,
            onDismiss = { editingBus = null },
            onSave = { type, start, min, via ->
                scope.launch {
                    dao.updateBus(busToEdit.copy(type = type, startName = start, minutes = min, via = via))
                }
                editingBus = null
            }
        )
    }

    detailBus?.let { BusDetailDialog(dao, it) { detailBus = null } }
}

// ---------- ADD / EDIT BUS DIALOG (M3) ----------
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BusEditorDialog(
    title: String,
    dao: BusDao,
    route: BusRoute,
    initialBus: Bus?,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, String?) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val destinations by dao.destinations().collectAsState(initial = emptyList())

    // Pre-fill starting stop from route name if adding new
    val defaultStart = remember(route.name, initialBus) {
        initialBus?.startName ?: route.name
            .replaceFirst(Regex("^\\d+[A-Za-z]?\\s+"), "")
            .split("-", "→")
            .firstOrNull()
            ?.trim()
            .orEmpty()
    }

    var type by remember { mutableStateOf(initialBus?.type ?: BUS_TYPES[0]) }
    var start by remember { mutableStateOf(defaultStart) }
    var minutes by remember { mutableStateOf<Int?>(initialBus?.minutes) }
    var via by remember { mutableStateOf<String?>(initialBus?.via) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BUS_TYPES.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) })
                    }
                }

                val viaChoices = viaOptions(route)
                if (viaChoices.isNotEmpty()) {
                    Text("Via", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        viaChoices.forEach { v ->
                            val (bg, fg) = viaColors(v)
                            FilterChip(
                                selected = via == v,
                                onClick = { via = if (via == v) null else v },
                                label = { Text(v) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = bg,
                                    selectedLabelColor = fg
                                )
                            )
                        }
                    }
                }

                if (destinations.isNotEmpty()) {
                    Text("Saved stops", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        destinations.forEach { d ->
                            InputChip(
                                selected = start == d.name,
                                onClick = { start = d.name },
                                label = { Text(d.name) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove ${d.name}",
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { scope.launch { dao.deleteDestination(d) } }
                                    )
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = start,
                    onValueChange = { start = it },
                    label = { Text("Starting stop") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                FilledTonalButton(
                    onClick = {
                        val initH = (minutes ?: 480) / 60
                        val initM = (minutes ?: 480) % 60
                        TimePickerDialog(ctx, { _, h, m -> minutes = h * 60 + m }, initH, initM, false).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(minutes?.let { "Departure time: ${fmt(it)}" } ?: "Pick departure time")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = start.isNotBlank() && minutes != null,
                onClick = {
                    val name = start.trim().take(60)
                    scope.launch { dao.addDestination(Destination(name)) }
                    onSave(type, name, minutes!!, via)
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ---------- POPUP: ARRIVAL DETAILS FOR ONE BUS (M3) ----------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusDetailDialog(dao: BusDao, bus: Bus, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val arrivals by dao.arrivals(bus.id).collectAsState(initial = emptyList())

    fun record(minutes: Int) {
        scope.launch {
            dao.addArrival(Arrival(busId = bus.id, minutes = minutes, day = LocalDate.now().toEpochDay()))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Scheduled ${fmt(bus.minutes)}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${bus.type} • from ${bus.startName}" + (bus.via?.let { " • via $it" } ?: ""))

                if (arrivals.isEmpty()) {
                    Text(
                        "No arrivals recorded yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val avg = arrivals.map { it.minutes }.average().roundToInt()
                    Text(
                        "Average arrival ${fmt(avg)} (${deltaText(avg - bus.minutes)})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("From ${arrivals.size} records", style = MaterialTheme.typography.labelMedium)
                    HorizontalDivider()
                    arrivals.forEach { a ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val day = LocalDate.ofEpochDay(a.day).format(DateTimeFormatter.ofPattern("d MMM"))
                            Text(
                                "$day · ${fmt(a.minutes)} (${deltaText(a.minutes - bus.minutes)})",
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { scope.launch { dao.deleteArrival(a) } }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete arrival")
                            }
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Button(onClick = {
                        val t = LocalTime.now()
                        record(t.hour * 60 + t.minute)
                    }) { Text("Bus came now") }
                    OutlinedButton(onClick = {
                        TimePickerDialog(
                            ctx,
                            { _, h, m -> record(h * 60 + m) },
                            bus.minutes / 60, bus.minutes % 60, false
                        ).show()
                    }) { Text("Add custom time") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}