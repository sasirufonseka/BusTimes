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

// ---------- DATABASE ----------
@Entity
data class BusRoute(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
)

@Entity
data class Destination(@PrimaryKey val name: String)

@Entity(
    foreignKeys = [ForeignKey(
        entity = BusRoute::class,
        parentColumns = ["id"],
        childColumns = ["routeId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("routeId")]
)
data class Bus(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routeId: Long,
    val type: String,        // Private / CTB / Luxury / Highway
    val startName: String,   // starting destination
    val minutes: Int,        // minutes since midnight
    val via: String? = null  // for route 17
)

@Entity(
    foreignKeys = [ForeignKey(
        entity = Bus::class,
        parentColumns = ["id"],
        childColumns = ["busId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("busId")]
)
data class Arrival(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val busId: Long,
    val minutes: Int,   // actual arrival, minutes since midnight
    val day: Long       // LocalDate.toEpochDay()
)

@Dao
interface BusDao {
    @Query("SELECT * FROM BusRoute ORDER BY name")
    fun routes(): Flow<List<BusRoute>>

    @Query("SELECT * FROM Bus WHERE routeId = :rid ORDER BY minutes")
    fun buses(rid: Long): Flow<List<Bus>>

    @Insert suspend fun addRoute(r: BusRoute): Long
    @Insert suspend fun addBus(b: Bus): Long
    @Delete suspend fun deleteBus(b: Bus)
    @Delete suspend fun deleteRoute(r: BusRoute)

    @Query("SELECT * FROM Destination ORDER BY name")
    fun destinations(): Flow<List<Destination>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addDestination(d: Destination)

    @Delete suspend fun deleteDestination(d: Destination)

    @Query("SELECT * FROM Arrival WHERE busId = :bid ORDER BY day DESC, minutes DESC")
    fun arrivals(bid: Long): Flow<List<Arrival>>

    @Insert suspend fun addArrival(a: Arrival)
    @Delete suspend fun deleteArrival(a: Arrival)

    @Query("SELECT * FROM Bus ORDER BY minutes")
    fun allBuses(): Flow<List<Bus>>

    @Query("SELECT * FROM Arrival")
    fun allArrivals(): Flow<List<Arrival>>

    @Query("SELECT * FROM BusRoute ORDER BY name")
    suspend fun routesOnce(): List<BusRoute>

    @Query("SELECT * FROM BusRoute WHERE name = :name LIMIT 1")
    suspend fun routeByName(name: String): BusRoute?

    @Query("SELECT * FROM Bus WHERE routeId = :rid ORDER BY minutes")
    suspend fun busesOnce(rid: Long): List<Bus>

    @Query("SELECT * FROM Arrival WHERE busId = :bid")
    suspend fun arrivalsOnce(bid: Long): List<Arrival>

    @Query("SELECT COUNT(*) FROM BusRoute") fun routeCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM Bus") fun busCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM Arrival") fun arrivalCount(): Flow<Int>
}

@Database(
    entities = [BusRoute::class, Bus::class, Destination::class, Arrival::class],
    version = 4,
    exportSchema = false
)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): BusDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `Destination` (`name` TEXT NOT NULL, PRIMARY KEY(`name`))")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `Bus` ADD COLUMN `via` TEXT")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `Arrival` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`busId` INTEGER NOT NULL, `minutes` INTEGER NOT NULL, `day` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`busId`) REFERENCES `Bus`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_Arrival_busId` ON `Arrival` (`busId`)")
    }
}