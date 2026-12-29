package com.example.bustimetable

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.activity.compose.BackHandler
import kotlin.time.Duration.Companion.seconds
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween


class MainActivity : ComponentActivity() {
    private var ready = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        splash.setKeepOnScreenCondition { !ready }

        val db = Room.databaseBuilder(applicationContext, AppDb::class.java, "bus.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .build()
        val dao = db.dao()

        lifecycleScope.launch {
            // opens the database while the logo is showing; gives up after 2 seconds
            withTimeoutOrNull(2.seconds) { dao.routes().first() }
            ready = true
        }

        setContent { BusTheme { App(dao) } }
    }
}

@Composable
fun App(dao: BusDao) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openRoute by remember { mutableStateOf<BusRoute?>(null) }
    var detailBus by remember { mutableStateOf<Bus?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()



    BackHandler(enabled = tab != 0 && openRoute == null && detailBus == null) {
        tab = 0
    }

    DisposableEffect(tab, openRoute?.id) {
        onDispose {
            scope.launch {
                refreshAllWidgets(context.applicationContext)
            }
        }
    }

    val navItems = listOf(
        Triple("Home", Icons.Filled.Home, Icons.Outlined.Home),
        Triple("Routes",
            Icons.AutoMirrored.Filled.List,
            Icons.AutoMirrored.Outlined.List
        ),
        Triple("Arrivals", Icons.Filled.DateRange, Icons.Outlined.DateRange),
        Triple("Profile", Icons.Filled.Person, Icons.Outlined.Person)
    )

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 3.dp
            ) {
                navItems.forEachIndexed { i, (label, filled, outlined) ->
                    val selected = tab == i
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            tab = i
                            openRoute = null
                        },
                        icon = { Icon(if (selected) filled else outlined, contentDescription = label) },
                        label = { Text(label) },
                        alwaysShowLabel = true
                    )
                }
            }
        }
    ) { inner ->
        Box(Modifier.padding(inner).consumeWindowInsets(inner)) {
            Crossfade(
                targetState = tab,
                animationSpec = tween(durationMillis = 160),
                label = "tab_crossfade"
            ) { currentTab ->
                when (currentTab) {
                    0 -> {
                        val r = openRoute
                        if (r != null) {
                            BusListScreen(dao, r) { openRoute = null }
                        } else {
                            HomeSearchScreen(
                                dao = dao,
                                onSelectBus = { detailBus = it },
                                onOpenRoute = { openRoute = it },
                                onManageRoutes = { tab = 1 }
                            )
                        }
                    }
                    1 -> {
                        val r = openRoute
                        if (r != null) {
                            BusListScreen(dao, r) { openRoute = null }
                        } else {
                            RouteListScreen(dao) { openRoute = it }
                        }
                    }
                    2 -> ArrivalsScreen(dao)
                    else -> ProfileScreen(dao)
                }
            }
        }
    }

    detailBus?.let { bus ->
        BusDetailDialog(dao, bus) { detailBus = null }
    }
}