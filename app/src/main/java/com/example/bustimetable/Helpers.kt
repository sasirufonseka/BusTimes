package com.example.bustimetable

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp


val BUS_TYPES = listOf("Private", "CTB", "Luxury", "Highway" ,"Metro")
val ROUTE_17_VIA = listOf("Piliyandala", "Nugegoda")

@Composable
fun nextBusColors(): Pair<Color, Color> =
    MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer

fun viaOptions(route: BusRoute): List<String> =
    if (Regex("^17(\\D|$)").containsMatchIn(route.name.trim())) ROUTE_17_VIA else emptyList()

fun viaColors(via: String): Pair<Color, Color> = when (via) {
    "Piliyandala" -> Color(0xFFE1BEE7) to Color(0xFF4A148C)
    "Nugegoda" -> Color(0xFFFFE0B2) to Color(0xFFE65100)
    else -> Color(0xFFE0E0E0) to Color(0xFF212121)
}

fun busTypeColors(type: String): Pair<Color, Color> = when (type.trim().lowercase()) {
    "ctb" -> Color(0xFFFFCDD2) to Color(0xFF8E0000)      // Red badge
    "metro" -> Color(0xFFE1BEE7) to Color(0xFF4A148C)    // Purple badge
    "luxury" -> Color(0xFFFFE0B2) to Color(0xFF8A4B00)   // Amber badge
    "highway" -> Color(0xFFBBDEFB) to Color(0xFF0D47A1)  // Blue badge
    else -> Color(0xFFE0E0E0) to Color(0xFF212121)       // Private / default slate
}

fun routeBadgeColors(routeName: String): Pair<Color, Color> {
    val palette = listOf(
        Color(0xFFD3E3FD) to Color(0xFF041E49), // Soft Blue
        Color(0xFFE8DEF8) to Color(0xFF1D192B), // Soft Purple
        Color(0xFFC4EED0) to Color(0xFF072711), // Soft Emerald
        Color(0xFFFFE0B2) to Color(0xFF4A2800), // Soft Amber
        Color(0xFFFFD8E4) to Color(0xFF31111D), // Soft Rose
        Color(0xFFCCF2F4) to Color(0xFF002022)  // Soft Teal
    )
    val routeNo = routeName.trim().split(" ").firstOrNull().orEmpty()
    val index = kotlin.math.abs(routeNo.hashCode()) % palette.size
    return palette[index]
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

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme()
        else -> lightColorScheme()
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = AppShapes,
        content = content
    )
}