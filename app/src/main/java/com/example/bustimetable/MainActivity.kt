package com.example.bustimetable

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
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
import androidx.room.Room

// ---------- ACTIVITY + NAVIGATION ----------
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val db = Room.databaseBuilder(applicationContext, AppDb::class.java, "bus.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .build()
        setContent { BusTheme { App(db.dao()) } }
    }
}

@Composable
fun App(dao: BusDao) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openRoute by remember { mutableStateOf<BusRoute?>(null) }

    val tabs = listOf(
        "Timetable" to Icons.Default.DirectionsBus,
        "Arrivals" to Icons.Default.Schedule,
        "Profile" to Icons.Default.Person
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(icon, label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { inner ->
        Box(Modifier.padding(inner).consumeWindowInsets(inner)) {
            when (tab) {
                0 -> {
                    val r = openRoute
                    if (r == null) RouteListScreen(dao) { openRoute = it }
                    else BusListScreen(dao, r) { openRoute = null }
                }
                1 -> ArrivalsScreen(dao)
                else -> ProfileScreen(dao)
            }
        }
    }
}