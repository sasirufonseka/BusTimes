package com.example.bustimetable

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.time.Duration.Companion.seconds
import androidx.compose.ui.text.style.TextOverflow

private val ARROW_DEST_REGEX = Regex("\\(→\\s*([^)]+)\\)")
private val CLEAN_START_REGEX = Regex("\\s*\\(→\\s*[^)]+\\)$")
private val ROUTE_NO_REGEX = Regex("^\\d+[a-z]?\\s+")

private data class IndexedBus(
    val bus: Bus,
    val route: BusRoute,
    val routeNameLower: String,
    val busStartLower: String,
    val cleanBusStart: String,
    val busEndLower: String,
    val viaLower: String,
    val busHeadingTo: String,
    val routeNoBadge: String?,
    val routeTitle: String,
    val badgeColors: Pair<Color, Color>
)

data class SearchBusMatch(
    val bus: Bus,
    val route: BusRoute,
    val isUpcoming: Boolean,
    val routeNoBadge: String?,
    val routeTitle: String,
    val badgeBg: Color,
    val badgeFg: Color
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeSearchScreen(
    dao: BusDao,
    onSelectBus: (Bus) -> Unit,
    onOpenRoute: (BusRoute) -> Unit,
    onManageRoutes: () -> Unit = {}
) {
    val routes by dao.routes().collectAsState(initial = emptyList())
    val allBuses by dao.allBuses().collectAsState(initial = emptyList())
    val destinations by dao.destinations().collectAsState(initial = emptyList())

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var selectedRouteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var routeMenuOpen by remember { mutableStateOf(false) }

    var startQuery by rememberSaveable { mutableStateOf("") }
    var endQuery by rememberSaveable { mutableStateOf("") }
    var activeField by rememberSaveable { mutableIntStateOf(0) } // 0 = FROM, 1 = TO
    var onlyUpcoming by rememberSaveable { mutableStateOf(false) }

    var startMenuOpen by remember { mutableStateOf(false) }
    var endMenuOpen by remember { mutableStateOf(false) }

    var now by remember { mutableIntStateOf(LocalTime.now().let { it.hour * 60 + it.minute }) }
    LaunchedEffect(Unit) {
        while (true) {
            val t = LocalTime.now()
            now = t.hour * 60 + t.minute
            delay(30.seconds)
        }
    }

    val indexedBuses = remember(routes, allBuses) {
        val routeById = routes.associateBy { it.id }
        allBuses.mapNotNull { bus ->
            val route = routeById[bus.routeId] ?: return@mapNotNull null
            val routeNameLower = route.name.lowercase()
            val busStartLower = bus.startName.lowercase()
            val viaLower = bus.via?.lowercase().orEmpty()

            val cleanRoute = routeNameLower.replaceFirst(ROUTE_NO_REGEX, "")
            val routeParts = cleanRoute.split("-", "→").map { it.trim() }.filter { it.isNotEmpty() }
            val routeLeft = routeParts.getOrNull(0).orEmpty()
            val routeRight = routeParts.getOrNull(1).orEmpty()

            val explicitArrowDest = ARROW_DEST_REGEX.find(busStartLower)?.groupValues?.get(1)?.trim()
            val busHeadingTo = when {
                !explicitArrowDest.isNullOrEmpty() -> explicitArrowDest
                routeLeft.isNotEmpty() && busStartLower.startsWith(routeLeft) -> routeRight
                routeRight.isNotEmpty() && busStartLower.startsWith(routeRight) -> routeLeft
                else -> ""
            }

            val cleanBusStart = busStartLower.replace(CLEAN_START_REGEX, "").trim()
            val busEndLower = bus.endName.trim().lowercase()

            val nameParts = route.name.trim().split(" ", limit = 2)
            val routeNoBadge = nameParts.firstOrNull()?.takeIf { it.any(Char::isDigit) }
            val routeTitle = if (routeNoBadge != null && nameParts.size > 1) nameParts[1] else route.name

            IndexedBus(
                bus = bus,
                route = route,
                routeNameLower = routeNameLower,
                busStartLower = busStartLower,
                cleanBusStart = cleanBusStart,
                busEndLower = busEndLower,
                viaLower = viaLower,
                busHeadingTo = busHeadingTo,
                routeNoBadge = routeNoBadge,
                routeTitle = routeTitle,
                badgeColors = routeBadgeColors(route.name)
            )
        }
    }

    val registeredStops = remember(indexedBuses, destinations) {
        val raw = buildList {
            destinations.forEach { if (it.name.isNotBlank()) add(it.name) }
            indexedBuses.forEach { item ->
                val cleanStart = item.bus.startName.replace(CLEAN_START_REGEX, "").trim()
                if (cleanStart.isNotBlank()) add(cleanStart)
                if (item.bus.endName.isNotBlank()) add(item.bus.endName)
            }
        }
        dedupeStopNames(raw)
    }

    val quickStops = remember(destinations) {
        dedupeStopNames(destinations.map { it.name }, limit = 3)
    }

    val selectedRoute = remember(routes, selectedRouteId) {
        routes.firstOrNull { it.id == selectedRouteId }
    }

    val startSuggestions = remember(startQuery, startMenuOpen, registeredStops) {
        if (!startMenuOpen) emptyList()
        else {
            val q = startQuery.trim().lowercase()
            registeredStops.filter { q.isEmpty() || it.lowercase().contains(q) }.take(6)
        }
    }
    val endSuggestions = remember(endQuery, endMenuOpen, registeredStops) {
        if (!endMenuOpen) emptyList()
        else {
            val q = endQuery.trim().lowercase()
            registeredStops.filter { q.isEmpty() || it.lowercase().contains(q) }.take(6)
        }
    }

    val matches = remember(startQuery, endQuery, selectedRouteId, onlyUpcoming, now, indexedBuses) {
        val s = startQuery.trim().lowercase()
        val e = endQuery.trim().lowercase()

        indexedBuses.mapNotNull { item ->
            val bus = item.bus
            if (selectedRouteId != null && bus.routeId != selectedRouteId) return@mapNotNull null

            val startMatches = s.isEmpty() ||
                    item.cleanBusStart.contains(s) ||
                    item.busStartLower.contains(s) ||
                    item.viaLower.contains(s) ||
                    (item.busEndLower.isEmpty() && item.routeNameLower.contains(s) &&
                            (item.busHeadingTo.isEmpty() || !item.busHeadingTo.contains(s)))

            val endMatches = e.isEmpty() ||
                    if (item.busEndLower.isNotEmpty()) {
                        item.busEndLower.contains(e)
                    } else {
                        item.viaLower.contains(e) ||
                                item.routeNameLower.startsWith(e) ||
                                if (item.busHeadingTo.isNotEmpty()) item.busHeadingTo.contains(e)
                                else item.routeNameLower.contains(e)
                    }

            val upcoming = bus.minutes + 10 >= now
            if (onlyUpcoming && !upcoming) return@mapNotNull null

            if (startMatches && endMatches) {
                SearchBusMatch(
                    bus = bus,
                    route = item.route,
                    isUpcoming = upcoming,
                    routeNoBadge = item.routeNoBadge,
                    routeTitle = item.routeTitle,
                    badgeBg = item.badgeColors.first,
                    badgeFg = item.badgeColors.second
                )
            } else {
                null
            }
        }.sortedWith(
            compareByDescending<SearchBusMatch> { it.isUpcoming }
                .thenBy { it.bus.minutes }
        )
    }

    val nextMatchId = remember(matches) { matches.firstOrNull { it.isUpcoming }?.bus?.id }
    val (nextBg, nextFg) = nextBusColors()

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ---------- HERO HEADER + SEARCH CARD ----------
        item(key = "hero_search", contentType = "hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 16.dp, vertical = 18.dp),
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
                            text = "Find your bus",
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

                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "SELECT ROUTE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${routes.size} routes",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = routeMenuOpen,
                            onExpandedChange = { routeMenuOpen = it }
                        ) {
                            OutlinedTextField(
                                value = selectedRoute?.name ?: "All saved routes",
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                label = { Text("My saved routes") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = routeMenuOpen)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            )

                            ExposedDropdownMenu(
                                expanded = routeMenuOpen,
                                onDismissRequest = { routeMenuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All saved routes") },
                                    onClick = {
                                        selectedRouteId = null
                                        routeMenuOpen = false
                                    }
                                )
                                routes.forEach { r ->
                                    DropdownMenuItem(
                                        text = { Text(r.name) },
                                        onClick = {
                                            selectedRouteId = r.id
                                            val clean = r.name.replaceFirst(ROUTE_NO_REGEX, "")
                                            val parts = clean.split("-", "→").map { it.trim() }
                                            if (parts.size >= 2) {
                                                startQuery = parts[0]
                                                endQuery = parts[1]
                                            }
                                            routeMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        TextButton(
                            onClick = onManageRoutes,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Manage / Add routes", style = MaterialTheme.typography.labelLarge)
                        }

                        HorizontalDivider()

                        // 1. FROM field + autocomplete dropdown
                        ExposedDropdownMenuBox(
                            expanded = startMenuOpen && startSuggestions.isNotEmpty(),
                            onExpandedChange = { startMenuOpen = it }
                        ) {
                            OutlinedTextField(
                                value = startQuery,
                                onValueChange = { startQuery = it; activeField = 0; startMenuOpen = it.isNotEmpty() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                label = { Text("FROM (Start stop)") },
                                placeholder = { Text("e.g. Moratuwa") },
                                leadingIcon = { Icon(Icons.Default.Place, contentDescription = null) },
                                trailingIcon = {
                                    if (startQuery.isNotEmpty()) {
                                        IconButton(onClick = { startQuery = ""; startMenuOpen = false }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear start")
                                        }
                                    }
                                }
                            )
                            ExposedDropdownMenu(
                                expanded = startMenuOpen && startSuggestions.isNotEmpty(),
                                onDismissRequest = { startMenuOpen = false }
                            ) {
                                startSuggestions.forEach { stop ->
                                    DropdownMenuItem(
                                        text = { Text(stop) },
                                        onClick = {
                                            startQuery = stop
                                            startMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        // Swap button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    val temp = startQuery
                                    startQuery = endQuery
                                    endQuery = temp
                                    startMenuOpen = false
                                    endMenuOpen = false
                                }
                            ) {
                                Text("⇅", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }

                        // 2. TO field + autocomplete dropdown
                        ExposedDropdownMenuBox(
                            expanded = endMenuOpen && endSuggestions.isNotEmpty(),
                            onExpandedChange = { endMenuOpen = it }
                        ) {
                            OutlinedTextField(
                                value = endQuery,
                                onValueChange = { endQuery = it; activeField = 1; endMenuOpen = it.isNotEmpty() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                label = { Text("TO (Destination)") },
                                placeholder = { Text("e.g. SLIIT") },
                                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                                trailingIcon = {
                                    if (endQuery.isNotEmpty()) {
                                        IconButton(onClick = { endQuery = ""; endMenuOpen = false }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear end")
                                        }
                                    }
                                }
                            )
                            ExposedDropdownMenu(
                                expanded = endMenuOpen && endSuggestions.isNotEmpty(),
                                onDismissRequest = { endMenuOpen = false }
                            ) {
                                endSuggestions.forEach { stop ->
                                    DropdownMenuItem(
                                        text = { Text(stop) },
                                        onClick = {
                                            endQuery = stop
                                            endMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(2.dp))

                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                scope.launch {
                                    if (matches.isNotEmpty()) {
                                        listState.animateScrollToItem(2)
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Search buses (${matches.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // ---------- QUICK STOPS & FILTER BAR ----------
        item(key = "quick_stops", contentType = "filters") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (destinations.isNotEmpty()) "Quick stops" else "Matching buses",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (startQuery.isNotEmpty() || endQuery.isNotEmpty() || selectedRouteId != null) {
                            AssistChip(
                                onClick = {
                                    startQuery = ""
                                    endQuery = ""
                                    selectedRouteId = null
                                },
                                label = { Text("Reset") }
                            )
                        }
                        FilterChip(
                            selected = onlyUpcoming,
                            onClick = { onlyUpcoming = !onlyUpcoming },
                            label = { Text(if (onlyUpcoming) "Upcoming" else "All times") }
                        )
                    }
                }

                if (quickStops.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickStops.forEach { stopName ->
                            val isSelected = if (activeField == 0) {
                                startQuery.equals(stopName, ignoreCase = true)
                            } else {
                                endQuery.equals(stopName, ignoreCase = true)
                            }
                            if (isSelected) {
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        if (activeField == 0) startQuery = "" else endQuery = ""
                                    },
                                    label = {
                                        Text(
                                            text = stopName,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            } else {
                                AssistChip(
                                    onClick = {
                                        if (activeField == 0) startQuery = stopName
                                        else endQuery = stopName
                                    },
                                    label = {
                                        Text(
                                            text = stopName,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---------- EMPTY / NO-MATCH CARDS ----------
        if (allBuses.isEmpty()) {
            item(key = "empty_all", contentType = "empty") {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No bus schedules yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap 'Manage / Add routes' above to create a route and add departure times.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (matches.isEmpty()) {
            item(key = "empty_match", contentType = "empty") {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No buses match this search",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Try swapping FROM and TO, switching off 'Upcoming', or tapping Reset.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // ---------- SEARCH RESULTS ----------
        items(items = matches, key = { it.bus.id }, contentType = { "bus_result" }) { item ->
            val bus = item.bus
            val isNext = bus.id == nextMatchId

            val diffMin = bus.minutes - now
            val durationStr = when {
                diffMin <= 0 -> "Departing now"
                diffMin >= 60 -> "In ${diffMin / 60}h ${diffMin % 60}m".replace("0h ", "")
                else -> "In ${diffMin}m"
            }
            val statusLabel = when {
                isNext && diffMin > 0 -> "Next bus • in ${diffMin / 60}h ${diffMin % 60}m".replace(" 0h", "")
                isNext -> "Next bus • departing now"
                diffMin > 0 -> durationStr
                else -> "Earlier / Tomorrow"
            }

            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clickable { onSelectBus(bus) },
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = if (isNext) nextBg else MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = if (isNext) nextFg else MaterialTheme.colorScheme.onSurface
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (item.routeNoBadge != null) {
                                    Surface(
                                        color = item.badgeBg,
                                        contentColor = item.badgeFg,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = item.routeNoBadge,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    text = fmt(bus.minutes),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                text = item.routeTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                text = "${bus.type} • from ${bus.startName}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        TextButton(onClick = { onOpenRoute(item.route) }) {
                            Text("Route", fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            color = if (isNext) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = if (isNext) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = statusLabel,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        bus.via?.let { v ->
                            val (bg, fg) = viaColors(v)
                            Surface(
                                color = bg,
                                contentColor = fg,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "via $v",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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