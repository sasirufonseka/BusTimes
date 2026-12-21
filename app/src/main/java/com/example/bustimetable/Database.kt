package com.example.bustimetable

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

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
    val type: String,          // Private / CTB / Luxury / Highway
    val startName: String,     // starting destination
    val minutes: Int,          // minutes since midnight
    val via: String? = null,   // for route 17
    val endName: String = "",  // destination/end stop (hidden on front cards)
    val fare: Int? = null      // optional bus fare (LKR)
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

    @Update suspend fun updateRoute(r: BusRoute)
    @Update suspend fun updateBus(b: Bus)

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
    version = 5,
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

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `Bus` ADD COLUMN `endName` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `Bus` ADD COLUMN `fare` INTEGER")
    }
}