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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// ---------- SCREEN 1: ROUTES ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteListScreen(dao: BusDao, onOpen: (BusRoute) -> Unit) {
    val routes by dao.routes().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Bus Routes") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, "Add route")
            }
        }
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(routes) { r ->
                Card(Modifier.fillMaxWidth().clickable { onOpen(r) }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(r.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { scope.launch { dao.deleteRoute(r) } }) {
                            Icon(Icons.Default.Delete, "Delete")
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add route") },
            text = {
                OutlinedTextField(name, { name = it }, label = { Text("Route (e.g. 138 Colombo - Homagama)") })
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) scope.launch { dao.addRoute(BusRoute(name = name.trim().take(60))) }
                    showAdd = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

// ---------- SCREEN 2: BUSES ON A ROUTE ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusListScreen(dao: BusDao, route: BusRoute, onBack: () -> Unit) {
    val buses by dao.buses(route.id).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }
    var detailBus by remember { mutableStateOf<Bus?>(null) }

    // current time, refreshed every 30s
    var now by remember { mutableIntStateOf(LocalTime.now().let { it.hour * 60 + it.minute }) }
    LaunchedEffect(Unit) {
        while (true) {
            val t = LocalTime.now()
            now = t.hour * 60 + t.minute
            delay(30_000)
        }
    }
    // next bus = first one at or after now
    val nextId = buses.firstOrNull { it.minutes >= now }?.id

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(route.name) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, "Add bus") }
        }
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(buses) { b ->
                val isNext = b.id == nextId
                val (nextBg, nextFg) = nextBusColors()
                Card(
                    Modifier.fillMaxWidth().clickable { detailBus = b },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isNext) nextBg else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (isNext) nextFg else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(fmt(b.minutes), style = MaterialTheme.typography.titleLarge)
                            Text("${b.type} • from ${b.startName}")

                            b.via?.let { v ->
                                val (bg, fg) = viaColors(v)
                                Spacer(Modifier.height(4.dp))
                                Surface(color = bg, contentColor = fg, shape = MaterialTheme.shapes.small) {
                                    Text(
                                        "via $v",
                                        Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }

                            if (isNext) Text("Next bus", style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(onClick = { scope.launch { dao.deleteBus(b) } }) {
                            Icon(Icons.Default.Delete, "Delete")
                        }
                    }
                }
            }
        }
    }

    if (showAdd) AddBusDialog(
        dao, route,
        onDismiss = { showAdd = false },
        onSave = { type, start, min, via ->
            scope.launch {
                dao.addBus(
                    Bus(routeId = route.id, type = type, startName = start, minutes = min, via = via)
                )
            }
            showAdd = false
        }
    )

    detailBus?.let { BusDetailDialog(dao, it) { detailBus = null } }
}

// ---------- ADD BUS DIALOG ----------
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddBusDialog(
    dao: BusDao,
    route: BusRoute,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, String?) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val destinations by dao.destinations().collectAsState(initial = emptyList())
    var type by remember { mutableStateOf(BUS_TYPES[0]) }
    var start by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf<Int?>(null) }
    var via by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add bus") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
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
                    Text("Saved destinations", style = MaterialTheme.typography.labelMedium)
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
                                        Icons.Default.Close, "Remove ${d.name}",
                                        Modifier.size(18.dp).clickable {
                                            scope.launch { dao.deleteDestination(d) }
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    start, { start = it },
                    label = { Text("Starting destination") },
                    singleLine = true
                )
                OutlinedButton(onClick = {
                    TimePickerDialog(ctx, { _, h, m -> minutes = h * 60 + m }, 8, 0, false).show()
                }) { Text(minutes?.let { fmt(it) } ?: "Pick time") }
            }
        },
        confirmButton = {
            TextButton(
                enabled = start.isNotBlank() && minutes != null,
                onClick = {
                    val name = start.trim().take(60)
                    scope.launch { dao.addDestination(Destination(name)) }
                    onSave(type, name, minutes!!, via)
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ---------- POPUP: ARRIVAL DETAILS FOR ONE BUS ----------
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
        title = { Text("Scheduled ${fmt(bus.minutes)}") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${bus.type} • from ${bus.startName}" + (bus.via?.let { " • via $it" } ?: ""))

                if (arrivals.isEmpty()) {
                    Text("No arrivals recorded yet")
                } else {
                    val avg = arrivals.map { it.minutes }.average().roundToInt()
                    Text(
                        "Average arrival ${fmt(avg)} (${deltaText(avg - bus.minutes)})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("From ${arrivals.size} records", style = MaterialTheme.typography.labelMedium)
                    HorizontalDivider()
                    arrivals.forEach { a ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val day = LocalDate.ofEpochDay(a.day).format(DateTimeFormatter.ofPattern("d MMM"))
                            Text(
                                "$day · ${fmt(a.minutes)} (${deltaText(a.minutes - bus.minutes)})",
                                Modifier.weight(1f)
                            )
                            IconButton(onClick = { scope.launch { dao.deleteArrival(a) } }) {
                                Icon(Icons.Default.Delete, "Delete arrival")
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