package com.example.bustimetable

import android.app.TimePickerDialog
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowBack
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// ---------- HELPERS ----------
val BUS_TYPES = listOf("Private", "CTB", "Luxury", "Highway")
val ROUTE_17_VIA = listOf("Piliyandala", "Nugegoda")
// "Next bus" card: background colour, text colour
fun nextBusColors(): Pair<Color, Color> = Color(0xFFB9F6CA) to Color(0xFF0B3D1E)

// true only for route "17", not 170 or 177
fun viaOptions(route: BusRoute): List<String> =
    if (Regex("^17(\\D|$)").containsMatchIn(route.name.trim())) ROUTE_17_VIA else emptyList()

// background colour, text colour
fun viaColors(via: String): Pair<Color, Color> = when (via) {
    "Piliyandala" -> Color(0xFFE1BEE7) to Color(0xFF4A148C)
    "Nugegoda" -> Color(0xFFFFE0B2) to Color(0xFFE65100)
    else -> Color(0xFFE0E0E0) to Color(0xFF212121)
}

fun fmt(min: Int): String {
    val h = min / 60
    val m = min % 60
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "%d:%02d %s".format(h12, m, if (h < 12) "AM" else "PM")
}

fun deltaText(diff: Int): String = when {
    diff == 0 -> "on time"
    diff > 0 -> "+$diff min late"
    else -> "${-diff} min early"
}

@Composable
fun BusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content
    )
}