package com.example.bustimetable

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

// ---------- TAB 2: ARRIVALS (today board) ----------
fun delayColors(x: Int): Pair<Color, Color> = when {
    x < -1 -> Color(0xFFBBDEFB) to Color(0xFF0D47A1)   // early
    x <= 1 -> Color(0xFFB9F6CA) to Color(0xFF0B3D1E)   // on time
    x <= 5 -> Color(0xFFFFE0B2) to Color(0xFF8A4B00)   // a bit late
    else -> Color(0xFFFFCDD2) to Color(0xFF8E0000)     // very late
}

@Composable
fun Pill(text: String, bg: Color, fg: Color) {
    Surface(color = bg, contentColor = fg, shape = MaterialTheme.shapes.small) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArrivalsScreen(dao: BusDao) {
    val scope = rememberCoroutineScope()
    val routesLoaded by dao.routes().collectAsState(initial = null)
    val busesLoaded by dao.allBuses().collectAsState(initial = null)
    val arrivalsLoaded by dao.allArrivals().collectAsState(initial = null)
    val ready = routesLoaded != null && busesLoaded != null && arrivalsLoaded != null
    val routes = routesLoaded ?: emptyList()
    val allBuses = busesLoaded ?: emptyList()
    val allArrivals = arrivalsLoaded ?: emptyList()

    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var menuOpen by remember { mutableStateOf(false) }

    val selectedRoute = routes.firstOrNull { it.id == selectedId }
    val routeById = remember(routes) { routes.associateBy { it.id } }
    val arrivalsByBus = remember(allArrivals) { allArrivals.groupBy { it.busId } }
    val rid = selectedRoute?.id
    val shown = allBuses.filter { rid == null || it.routeId == rid }

    var now by remember { mutableIntStateOf(LocalTime.now().let { it.hour * 60 + it.minute }) }
    LaunchedEffect(Unit) {
        while (true) {
            val t = LocalTime.now()
            now = t.hour * 60 + t.minute
            delay(30.seconds)
        }
    }
    val nextId = shown.firstOrNull { it.minutes + 10 >= now }?.id

    Scaffold { pad ->
        LazyColumn(
            modifier = Modifier
                .padding(pad)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ---------- MATCHING HERO HEADER WITH ROUTE FILTER ----------
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                text = "Arrivals",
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
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(22.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${shown.size} scheduled buses",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        Box {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.clip(CircleShape)
                            ) {
                                TextButton(
                                    onClick = { menuOpen = true },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = selectedRoute?.name ?: "All routes",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.widthIn(max = 170.dp)
                                    )
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("All routes") },
                                    onClick = { selectedId = null; menuOpen = false }
                                )
                                routes.forEach { r ->
                                    DropdownMenuItem(
                                        text = { Text(r.name) },
                                        onClick = { selectedId = r.id; menuOpen = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (ready && allBuses.isEmpty()) {
                item {
                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("No buses to track yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Add a route and some bus times on the Routes tab first.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (ready && shown.isEmpty()) {
                item {
                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("No buses on this route", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Try switching back to All routes above.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(if (ready) shown else emptyList(), key = { it.id }) { b ->
                val routeName = routeById[b.routeId]?.name.orEmpty()
                val routeNo = routeName.trim().split(" ").firstOrNull()?.takeIf { it.any(Char::isDigit) }
                BusArrivalCard(
                    bus = b,
                    routeNo = routeNo,
                    routeName = routeName,
                    arrivals = arrivalsByBus[b.id].orEmpty(),
                    isNext = b.id == nextId,
                    onLog = { minutes ->
                        scope.launch {
                            dao.addArrival(
                                Arrival(busId = b.id, minutes = minutes, day = LocalDate.now().toEpochDay())
                            )
                        }
                    },
                    onUndo = { a -> scope.launch { dao.deleteArrival(a) } }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusArrivalCard(
    bus: Bus,
    routeNo: String?,
    routeName: String,
    arrivals: List<Arrival>,
    isNext: Boolean,
    onLog: (Int) -> Unit,
    onUndo: (Arrival) -> Unit
) {
    val ctx = LocalContext.current
    val today = LocalDate.now().toEpochDay()
    val loggedToday = arrivals.filter { it.day == today }.maxByOrNull { it.id }
    val deltas = arrivals
        .sortedWith(compareBy({ it.day }, { it.id }))
        .map { it.minutes - bus.minutes }
    val avg = if (deltas.isEmpty()) null else deltas.average().roundToInt()
    val (nextBg, nextFg) = nextBusColors()
    val (badgeBg, badgeFg) = routeBadgeColors(routeName)

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (isNext) nextBg else MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = if (isNext) nextFg else MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (routeNo != null) {
                            Surface(
                                color = badgeBg,
                                contentColor = badgeFg,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = routeNo,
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
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Text(
                        text = "${bus.type} • from ${bus.startName}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                bus.via?.let { v ->
                    val (bg, fg) = viaColors(v)
                    Pill("via $v", bg, fg)
                }
            }

            if (avg == null) {
                Text(
                    "No records yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val (bg, fg) = delayColors(avg)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Pill("avg ${deltaText(avg)}", bg, fg)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        deltas.takeLast(6).forEach { d ->
                            Box(Modifier.size(10.dp).background(delayColors(d).second, CircleShape))
                        }
                    }
                    Text(
                        "expect ~${fmt(bus.minutes + avg)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (loggedToday != null) {
                val d = loggedToday.minutes - bus.minutes
                val (bg, fg) = delayColors(d)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = bg, contentColor = fg, shape = MaterialTheme.shapes.small) {
                        Row(
                            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Check, null, Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Logged • ${deltaText(d)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    TextButton(onClick = { onUndo(loggedToday) }) { Text("Undo") }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val t = LocalTime.now()
                            onLog(t.hour * 60 + t.minute)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("Bus came now") }
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                ctx,
                                { _, h, m -> onLog(h * 60 + m) },
                                bus.minutes / 60, bus.minutes % 60, false
                            ).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalContentColor.current),
                        border = BorderStroke(1.dp, LocalContentColor.current.copy(alpha = 0.6f)),
                        modifier = Modifier.weight(1f)
                    ) { Text("Custom time") }
                }
            }
        }
    }
}