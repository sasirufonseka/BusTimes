package com.example.bustimetable

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment as GAlign
import androidx.glance.layout.Box
import androidx.glance.layout.Column as GColumn
import androidx.glance.layout.Row as GRow
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth as gFillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding as gPadding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight as GFontWeight
import androidx.glance.text.Text as GText
import androidx.glance.text.TextStyle as GTextStyle
import androidx.glance.unit.ColorProvider
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val StepKey = ActionParameters.Key<Int>("step")
private val TickKey = longPreferencesKey("refresh_tick")

// Blue and black, same in light and dark mode
private val BlueBlack = androidx.compose.material3.darkColorScheme(
    primary = Color(0xFF90CAF9),
    primaryContainer = Color(0xFF0D47A1),
    onPrimaryContainer = Color.White,
    secondaryContainer = Color(0xFF14233D),
    onSecondaryContainer = Color(0xFFBBDEFB),
    surface = Color.Black,
    surfaceContainerLow = Color(0xFF14233D),
    surfaceContainerHigh = Color(0xFF0A0F1A),
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFF90CAF9)
)
private val WidgetColors = ColorProviders(light = BlueBlack, dark = BlueBlack)

@Volatile private var dbInstance: AppDb? = null

// One shared instance, never closed
private val dbLock = Any()
private fun widgetDb(context: Context): AppDb = dbInstance ?: synchronized(dbLock) {
    dbInstance ?: Room.databaseBuilder(context.applicationContext, AppDb::class.java, "bus.db")
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
        .build()
        .also { dbInstance = it }
}

/** Call this from the app too, after buses or routes change. */

suspend fun refreshAllWidgets(context: Context) = withContext(Dispatchers.IO) {
    val app = context.applicationContext
    val manager = GlanceAppWidgetManager(app)
    val widget = NextBusWidget()
    val ids = try {
        manager.getGlanceIds(NextBusWidget::class.java)
    } catch (_: Exception) {
        emptyList()
    }
    ids.forEach { id ->
        try {
            updateAppWidgetState(app, PreferencesGlanceStateDefinition, id) { prefs ->
                prefs.toMutablePreferences().apply {
                    this[TickKey] = System.currentTimeMillis()
                }
            }
            widget.update(app, id)
        } catch (_: Exception) {
            // Keep other widgets updating even if one id is stale
        }
    }
}

private data class WidgetState(
    val routeName: String,
    val from: String,
    val timeText: String,
    val remainingText: String,
    val busType: String?,
    val via: String?,
    val hasMultipleRoutes: Boolean
)

private suspend fun loadState(context: Context): WidgetState = withContext(Dispatchers.IO) {
    try {
        val dao = widgetDb(context).dao()
        val routes = dao.routes().first()
        val savedId = RoutePrefs.getRouteId(context)
        val route = routes.firstOrNull { it.id == savedId } ?: routes.firstOrNull()

        val now = LocalTime.now().let { it.hour * 60 + it.minute }
        val buses = route?.let { dao.buses(it.id).first() }.orEmpty()
        val upcoming = buses.filter { it.minutes >= now }.minByOrNull { it.minutes }
        val next = upcoming ?: buses.minByOrNull { it.minutes }
        val diff = upcoming?.let { it.minutes - now }

        WidgetState(
            routeName = route?.name ?: "Choose route",
            from = next?.startName?.ifBlank { null } ?: "-",
            timeText = next?.let { fmt(it.minutes) } ?: "--:--",
            remainingText = when {
                next == null -> "No buses yet"
                diff == null -> "Tomorrow"
                diff == 0 -> "Departing now"
                diff < 60 -> "In ${diff}m"
                else -> "In ${diff / 60}h ${diff % 60}m"
            },
            busType = next?.type,
            via = next?.via,
            hasMultipleRoutes = routes.size > 1
        )
    } catch (_: Exception) {
        WidgetState(
            routeName = "BusTimes",
            from = "-",
            timeText = "--:--",
            remainingText = "Tap to open",
            busType = null,
            via = null,
            hasMultipleRoutes = false
        )
    }
}

class NextBusWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(140.dp, 56.dp),
            DpSize(140.dp, 110.dp),
            DpSize(140.dp, 150.dp),
            DpSize(280.dp, 110.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val fallback = WidgetState(
            routeName = "BusTimes",
            from = "-",
            timeText = "--:--",
            remainingText = "Tap to open",
            busType = null,
            via = null,
            hasMultipleRoutes = false
        )
        val initial = try {
            loadState(context)
        } catch (_: Exception) {
            fallback
        }

        provideContent {
            val prefs = currentState<Preferences>()
            val tick = prefs[TickKey] ?: 0L
            val state by produceState(initial, key1 = tick) {
                value = try {
                    loadState(context)
                } catch (_: Exception) {
                    fallback
                }
            }

            GlanceTheme(colors = WidgetColors) {
                WidgetContent(state)
            }
        }
    }
}

@Composable
private fun WidgetContent(state: WidgetState) {
    val size = LocalSize.current
    val colors = GlanceTheme.colors
    val root = GlanceModifier
        .fillMaxSize()
        .appWidgetBackground()
        .background(colors.surface)
        .cornerRadius(22.dp)
        .clickable(actionStartActivity<MainActivity>())

    when {
        size.height < 90.dp -> GRow(
            root.gPadding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = GAlign.CenterVertically
        ) {
            GColumn(GlanceModifier.defaultWeight()) {
                Label(state.timeText, colors.onSurface, 18, true)
                Label("From ${state.from} · ${state.remainingText}", colors.onSurfaceVariant, 10)
            }
            Arrows(state)
        }

        // Two equal halves
        size.width >= 260.dp -> GRow(root.gPadding(8.dp)) {
            TimeCard(state, GlanceModifier.defaultWeight().fillMaxHeight())
            Spacer(GlanceModifier.width(8.dp))
            GColumn(GlanceModifier.defaultWeight().fillMaxHeight()) {
                Header(state)
                Spacer(GlanceModifier.height(4.dp))
                Chip(state.busType ?: "-", GlanceModifier.gFillMaxWidth().defaultWeight())
                Spacer(GlanceModifier.height(4.dp))
                Chip(state.via?.let { "via $it" } ?: "Direct", GlanceModifier.gFillMaxWidth().defaultWeight())
            }
        }

        else -> GColumn(root.gPadding(8.dp)) {
            Header(state)
            Spacer(GlanceModifier.height(4.dp))
            TimeCard(state, GlanceModifier.gFillMaxWidth().defaultWeight())
            if (size.height >= 150.dp) {
                Spacer(GlanceModifier.height(4.dp))
                GRow(GlanceModifier.gFillMaxWidth().height(26.dp)) {
                    Chip(state.busType ?: "-", GlanceModifier.defaultWeight().fillMaxHeight())
                    Spacer(GlanceModifier.width(4.dp))
                    Chip(state.via?.let { "via $it" } ?: "Direct", GlanceModifier.defaultWeight().fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun Label(text: String, color: ColorProvider, size: Int, bold: Boolean = false) {
    GText(
        text = text,
        maxLines = 1,
        style = GTextStyle(
            color = color,
            fontSize = size.sp,
            fontWeight = if (bold) GFontWeight.Bold else GFontWeight.Medium
        )
    )
}

@Composable
private fun Header(state: WidgetState) {
    val colors = GlanceTheme.colors
    GRow(
        GlanceModifier.gFillMaxWidth().height(26.dp),
        verticalAlignment = GAlign.CenterVertically
    ) {
        Box(
            GlanceModifier
                .defaultWeight()
                .clickable(actionStartActivity<WidgetRoutePickerActivity>())
        ) {
            Label(state.routeName, colors.onSurface, 12, true)
        }
        SmallButton("↻", actionRunCallback<RefreshWidgetCallback>())
        if (state.hasMultipleRoutes) {
            Spacer(GlanceModifier.width(4.dp))
            Arrows(state)
        }
    }
}

// Tap the time card to refresh
@Composable
private fun TimeCard(state: WidgetState, modifier: GlanceModifier) {
    val colors = GlanceTheme.colors
    GColumn(
        modifier = modifier
            .cornerRadius(14.dp)
            .background(colors.primaryContainer)
            .clickable(actionRunCallback<RefreshWidgetCallback>())
            .gPadding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = GAlign.CenterVertically,
        horizontalAlignment = GAlign.CenterHorizontally
    ) {
        Label("From: ${state.from}", colors.onPrimaryContainer, 11)
        Label(state.timeText, colors.onPrimaryContainer, 22, true)
        Label(state.remainingText, colors.onPrimaryContainer, 11)
    }
}

@Composable
private fun Arrows(state: WidgetState) {
    if (!state.hasMultipleRoutes) return
    GRow {
        SmallButton("‹", actionRunCallback<CycleRouteCallback>(actionParametersOf(StepKey to -1)))
        Spacer(GlanceModifier.width(4.dp))
        SmallButton("›", actionRunCallback<CycleRouteCallback>(actionParametersOf(StepKey to 1)))
    }
}

@Composable
private fun SmallButton(label: String, action: androidx.glance.action.Action) {
    val colors = GlanceTheme.colors
    Box(
        modifier = GlanceModifier
            .size(26.dp)
            .cornerRadius(9.dp)
            .background(colors.secondaryContainer)
            .clickable(action),
        contentAlignment = GAlign.Center
    ) {
        Label(label, colors.onSecondaryContainer, 15, true)
    }
}

@Composable
private fun Chip(text: String, modifier: GlanceModifier) {
    val colors = GlanceTheme.colors
    Box(
        modifier = modifier
            .cornerRadius(10.dp)
            .background(colors.secondaryContainer)
            .gPadding(horizontal = 6.dp),
        contentAlignment = GAlign.Center
    ) {
        Label(text, colors.onSecondaryContainer, 11)
    }
}

class CycleRouteCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val step = parameters[StepKey] ?: 1
        val routes = widgetDb(context).dao().routes().first()
        if (routes.isEmpty()) return
        val currentId = RoutePrefs.getRouteId(context)
        val current = routes.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        RoutePrefs.setRouteId(context, routes[(current + step + routes.size) % routes.size].id)
        refreshAllWidgets(context)
    }
}

class RefreshWidgetCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        refreshAllWidgets(context)
    }
}

class NextBusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextBusWidget()
}

class WidgetRoutePickerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = widgetDb(this).dao()

        setContent {
            val routes by dao.routes().collectAsState(initial = emptyList())
            val selectedId = RoutePrefs.getRouteId(this)
            val scope = rememberCoroutineScope()

            MaterialTheme(colorScheme = BlueBlack) {
                AlertDialog(
                    onDismissRequest = { finish() },
                    title = { Text("Widget route", fontWeight = FontWeight.Bold) },
                    text = {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(routes, key = { it.id }) { route ->
                                val selected = route.id == selectedId
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        RoutePrefs.setRouteId(this@WidgetRoutePickerActivity, route.id)
                                        scope.launch {
                                            refreshAllWidgets(this@WidgetRoutePickerActivity)
                                            finish()
                                        }
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(route.name, modifier = Modifier.weight(1f))
                                        if (selected) Text("Active")
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { finish() }) { Text("Close") } }
                )
            }
        }
    }
}