package com.example.bustimetable

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check

import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton

import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import androidx.activity.compose.BackHandler

// ---------- SCREEN 1: ROUTES (MATCHING HOME HERO + COLORED ROUTE BADGES) ----------
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RouteListScreen(dao: BusDao, onOpen: (BusRoute) -> Unit) {
    val routes by dao.routes().collectAsState(initial = emptyList())
    val allBuses by dao.allBuses().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }
    var editingRoute by remember { mutableStateOf<BusRoute?>(null) }
    var deletingRoute by remember { mutableStateOf<BusRoute?>(null) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add route", fontWeight = FontWeight.SemiBold) }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .padding(pad)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                text = "Bus Routes",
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
                                imageVector = Icons.Default.DirectionsBus,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(22.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${routes.size} saved routes",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${allBuses.size} total buses",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            if (routes.isEmpty()) {
                item {
                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "No routes yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap '+ Add route' below to create your first bus route and add departure times.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(routes, key = { it.id }) { r ->
                val parts = r.name.trim().split(" ", limit = 2)
                val routeNo = parts.firstOrNull()?.takeIf { it.any(Char::isDigit) }
                val routeTitle = if (routeNo != null && parts.size > 1) parts[1] else r.name
                val (badgeBg, badgeFg) = routeBadgeColors(r.name)

                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .combinedClickable(
                            onClick = { onOpen(r) },
                            onLongClick = { deletingRoute = r }
                        ),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (routeNo != null) {
                            Surface(
                                color = badgeBg,
                                contentColor = badgeFg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.widthIn(min = 56.dp)
                            ) {
                                Text(
                                    text = routeNo,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                        }

                        Text(
                            text = routeTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        IconButton(onClick = { editingRoute = r }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit route")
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

    deletingRoute?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingRoute = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete route?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Remove \"${target.name}\" and its logged bus times? This cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch { dao.deleteRoute(target) }
                        deletingRoute = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingRoute = null }) { Text("Cancel") }
            }
        )
    }
}

// ---------- ADD / EDIT ROUTE DIALOG ----------
@Composable
fun RouteEditorDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val parsed = remember(initialName) {
        val trimmed = initialName.trim()
        val match = Regex("^(\\d+[A-Za-z]?)\\s+(.*)$").find(trimmed)
        val no = match?.groupValues?.get(1).orEmpty()
        val rest = match?.groupValues?.get(2) ?: trimmed
        val parts = rest.split("-", "→").map { it.trim() }
        Triple(no, parts.getOrElse(0) { "" }, parts.getOrElse(1) { "" })
    }

    var routeNo by remember { mutableStateOf(parsed.first) }
    var start by remember { mutableStateOf(parsed.second) }
    var end by remember { mutableStateOf(parsed.third) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    FilledTonalIconButton(onClick = { val t = start; start = end; end = t }) {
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
                    onSave("$prefix${start.trim()} - ${end.trim()}".take(60))
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun StopSuggestField(
    label: String,
    placeholder: String,
    value: String,
    suggestions: List<String>,
    fieldColors: androidx.compose.material3.TextFieldColors,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    val matches = remember(value, suggestions) {
        val q = value.trim()
        val pool = suggestions.distinctBy { it.lowercase() }
        if (q.isEmpty()) pool.take(5)
        else pool
            .filter { it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = true) }
            .take(5)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                onValueChange(it)
                focused = true
            },
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (focused && matches.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 2.dp,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    matches.forEachIndexed { idx, name ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onValueChange(name)
                                    focused = false
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (idx < matches.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }
    }
}

// ---------- ADD / EDIT BUS DIALOG (M3 THEMED + ROUTE ROW + BLANK BOARDING) ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusEditorDialog(
    title: String,
    dao: BusDao,
    route: BusRoute,
    initialBus: Bus?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int?, Int, String?) -> Unit
) {
    val scope = rememberCoroutineScope()
    val destinations by dao.destinations().collectAsState(initial = emptyList())

    val endpoints = remember(route.name) {
        val clean = route.name.trim().replaceFirst(Regex("^\\d+[A-Za-z]?\\s+"), "")
        val parts = clean.split("-", "→").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size >= 2) parts[0] to parts[1] else null
    }

    var isReversed by remember(initialBus, endpoints) {
        mutableStateOf(
            if (endpoints != null && initialBus != null) {
                val (a, b) = endpoints
                initialBus.startName.equals(b, ignoreCase = true) ||
                        initialBus.startName.contains("→ $a", ignoreCase = true)
            } else {
                false
            }
        )
    }

    val dirFrom = endpoints?.let { if (isReversed) it.second else it.first }
    val dirTo = endpoints?.let { if (isReversed) it.first else it.second }

    // Keep new bus entry blank so the example placeholder shows inside; preserve existing value on edit.
    val initialCleanStart = remember(initialBus) {
        initialBus?.startName
            ?.replace(Regex("\\s*\\(→\\s*[^)]+\\)$"), "")
            ?.trim()
            .orEmpty()
    }

    var type by remember { mutableStateOf(initialBus?.type ?: BUS_TYPES.first()) }
    var start by remember { mutableStateOf(initialCleanStart) }
    var end by remember { mutableStateOf(initialBus?.endName.orEmpty()) }
    var fareText by remember { mutableStateOf(initialBus?.fare?.toString().orEmpty()) }
    var minutes by remember { mutableStateOf<Int?>(initialBus?.minutes) }
    var via by remember { mutableStateOf<String?>(initialBus?.via) }
    var showTimePicker by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Route / direction line on its own row
                if (dirFrom != null && dirTo != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                isReversed = !isReversed
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ROUTE DIRECTION",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "$dirFrom → $dirTo",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "⇄",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Bus type pills (horizontal strip)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BUS_TYPES.forEach { t ->
                        val (bg, fg) = busTypeColors(t)
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = bg,
                                selectedLabelColor = fg
                            )
                        )
                    }
                }

                // Via chips (horizontal strip)
                val viaChoices = viaOptions(route)
                if (viaChoices.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Via:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        viaChoices.forEach { v ->
                            val (bg, fg) = viaColors(v)
                            FilterChip(
                                selected = via == v,
                                onClick = { via = if (via == v) null else v },
                                label = { Text(v, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    selectedContainerColor = bg,
                                    selectedLabelColor = fg
                                )
                            )
                        }
                    }
                }


                val stopNames = remember(destinations) { destinations.map { it.name } }

                StopSuggestField(
                    label = "From stop (Boarding)",
                    placeholder = "e.g. Moratuwa",
                    value = start,
                    suggestions = stopNames,
                    fieldColors = fieldColors,
                    onValueChange = { start = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    StopSuggestField(
                        label = "To stop",
                        placeholder = "e.g. SLIIT",
                        value = end,
                        suggestions = stopNames,
                        fieldColors = fieldColors,
                        onValueChange = { end = it },
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = fareText,
                        onValueChange = { input -> fareText = input.filter(Char::isDigit).take(5) },
                        label = { Text("Fare (Rs)") },
                        placeholder = { Text("120") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.7f)
                    )
                }

                // Departure time pill using tertiaryContainer
                Surface(
                    color = if (minutes != null) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (minutes != null) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimePicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = minutes?.let { "Departure: ${fmt(it)}" } ?: "Pick departure time",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (minutes != null) "Change" else "Select",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = start.isNotBlank() && minutes != null,
                onClick = {
                    val cleanStop = start.trim().take(40)
                    val cleanEnd = end.trim().take(40)
                    val parsedFare = fareText.trim().toIntOrNull()

                    scope.launch {
                        dao.addDestination(Destination(cleanStop))
                        if (cleanEnd.isNotBlank()) {
                            dao.addDestination(Destination(cleanEnd))
                        }
                    }

                    val savedStartName = if (
                        dirFrom != null &&
                        dirTo != null &&
                        !cleanStop.equals(dirFrom, ignoreCase = true)
                    ) {
                        "$cleanStop (→ $dirTo)".take(60)
                    } else {
                        cleanStop
                    }
                    onSave(type, savedStartName, cleanEnd, parsedFare, minutes!!, via)
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showTimePicker) {
        BusTimePickerDialog(
            initialMinutes = minutes ?: 480,
            onDismiss = { showTimePicker = false },
            onConfirm = { picked ->
                minutes = picked
                showTimePicker = false
            }
        )
    }
}

// ---------- SCREEN 2: BUSES ON A ROUTE (M3 + TYPE PILLS + TYPE FILTER) ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusListScreen(dao: BusDao, route: BusRoute, onBack: () -> Unit) {
    val buses by dao.buses(route.id).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }
    var editingBus by remember { mutableStateOf<Bus?>(null) }
    var detailBus by remember { mutableStateOf<Bus?>(null) }

    var selectedType by rememberSaveable { mutableStateOf<String?>(null) }
    var filterMenuOpen by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        when {
            filterMenuOpen -> filterMenuOpen = false
            selectedType != null -> selectedType = null
            else -> onBack()
        }
    }

    val filteredBuses = remember(buses, selectedType) {
        if (selectedType == null) buses
        else buses.filter { it.type.equals(selectedType, ignoreCase = true) }
    }

    var now by remember { mutableIntStateOf(LocalTime.now().let { it.hour * 60 + it.minute }) }
    LaunchedEffect(Unit) {
        while (true) {
            val t = LocalTime.now()
            now = t.hour * 60 + t.minute
            delay(30.seconds)
        }
    }
    val nextId = filteredBuses.firstOrNull { it.minutes >= now }?.id
    val (nextBg, nextFg) = nextBusColors()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = route.name,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selectedType != null) {
                            Text(
                                text = "Filtered: $selectedType",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { filterMenuOpen = true }) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = "Filter by bus type",
                                tint = if (selectedType != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        DropdownMenu(
                            expanded = filterMenuOpen,
                            onDismissRequest = { filterMenuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All types") },
                                trailingIcon = {
                                    if (selectedType == null) {
                                        Icon(Icons.Default.Check, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    selectedType = null
                                    filterMenuOpen = false
                                }
                            )
                            BUS_TYPES.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t) },
                                    trailingIcon = {
                                        if (selectedType.equals(t, ignoreCase = true)) {
                                            Icon(Icons.Default.Check, contentDescription = null)
                                        }
                                    },
                                    onClick = {
                                        selectedType = t
                                        filterMenuOpen = false
                                    }
                                )
                            }
                        }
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
            if (filteredBuses.isEmpty() && selectedType != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "No $selectedType buses on this route.",
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { selectedType = null }) {
                                Text("Show all")
                            }
                        }
                    }
                }
            }

            items(filteredBuses, key = { it.id }) { b ->
                val isNext = b.id == nextId
                val (typeBg, typeFg) = busTypeColors(b.type)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { detailBus = b },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isNext) nextBg else MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = if (isNext) nextFg else MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = fmt(b.minutes),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (isNext) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = "Next bus",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { editingBus = b },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Edit time",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            IconButton(
                                onClick = { scope.launch { dao.deleteBus(b) } },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Text(
                            text = "from ${b.startName}",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(2.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                color = typeBg,
                                contentColor = typeFg,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = b.type,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            b.via?.let { v ->
                                val (bg, fg) = viaColors(v)
                                Surface(
                                    color = bg,
                                    contentColor = fg,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = "via $v",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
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
            onSave = { type, start, end, fare, min, via ->
                scope.launch {
                    dao.addBus(
                        Bus(
                            routeId = route.id,
                            type = type,
                            startName = start,
                            endName = end,
                            fare = fare,
                            minutes = min,
                            via = via
                        )
                    )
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
            onSave = { type, start, end, fare, min, via ->
                scope.launch {
                    dao.updateBus(
                        busToEdit.copy(
                            type = type,
                            startName = start,
                            endName = end,
                            fare = fare,
                            minutes = min,
                            via = via
                        )
                    )
                }
                editingBus = null
            }
        )
    }

    detailBus?.let { BusDetailDialog(dao, it) { detailBus = null } }
}

// ---------- POPUP: ARRIVAL DETAILS FOR ONE BUS (M3 + COLORED PILL BADGES) ----------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusDetailDialog(dao: BusDao, bus: Bus, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val arrivals by dao.arrivals(bus.id).collectAsState(initial = emptyList())
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM") }
    var showCustomPicker by remember { mutableStateOf(false) }

    BackHandler(enabled = showCustomPicker) {
        showCustomPicker = false
    }

    fun record(minutes: Int) {
        scope.launch {
            dao.addArrival(Arrival(busId = bus.id, minutes = minutes, day = LocalDate.now().toEpochDay()))
        }
    }

    val cleanStart = bus.startName.replace(Regex("\\s*\\(→\\s*[^)]+\\)$"), "").trim()
    val tripLine = if (bus.endName.isNotBlank()) "$cleanStart → ${bus.endName}" else "From ${bus.startName}"
    val (typeBg, typeFg) = busTypeColors(bus.type)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Scheduled ${fmt(bus.minutes)}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = tripLine,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(color = typeBg, contentColor = typeFg, shape = RoundedCornerShape(50)) {
                        Text(
                            text = bus.type,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    bus.fare?.let { fare ->
                        Surface(
                            color = Color(0xFFC8E6C9),
                            contentColor = Color(0xFF1B5E20),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "Rs. $fare",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    bus.via?.let { v ->
                        val (viaBg, viaFg) = viaColors(v)
                        Surface(color = viaBg, contentColor = viaFg, shape = RoundedCornerShape(50)) {
                            Text(
                                text = "via $v",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                HorizontalDivider()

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
                        val day = LocalDate.ofEpochDay(a.day).format(dateFormatter)
                        Row(verticalAlignment = Alignment.CenterVertically) {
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
                    OutlinedButton(onClick = { showCustomPicker = true }) {
                        Text("Add custom time")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )

    if (showCustomPicker) {
        BusTimePickerDialog(
            initialMinutes = bus.minutes,
            onDismiss = { showCustomPicker = false },
            onConfirm = { picked ->
                record(picked)
                showCustomPicker = false
            }
        )
    }
}

// ---------- M3 TIME PICKER DIALOG ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusTimePickerDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = (initialMinutes / 60).coerceIn(0, 23),
        initialMinute = (initialMinutes % 60).coerceIn(0, 59),
        is24Hour = false
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Select time", fontWeight = FontWeight.Bold) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text("OK", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

