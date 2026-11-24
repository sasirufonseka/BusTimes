package com.example.bustimetable

import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

// ---------- BACKUP / SHARING (routes + bus times only) ----------
const val BACKUP_APP_ID = "bustimetable"
const val BACKUP_VERSION = 1

data class ExportBus(
    val type: String,
    val startName: String,
    val minutes: Int,
    val via: String?,
    val arrivals: List<Pair<Int, Long>>   // (minutes, epoch day); only filled when included
)

data class ExportRoute(val name: String, val buses: List<ExportBus>)

class BackupException(message: String) : Exception(message)

data class ImportResult(val routesAdded: Int, val busesAdded: Int, val busesSkipped: Int, val arrivalsAdded: Int)

// Builds the file text. Only routes and bus times are written.
// Name, photo, settings and saved destinations are never included.
suspend fun buildBackupJson(dao: BusDao, routeIds: Set<Long>, includeArrivals: Boolean): String {
    val root = JSONObject()
    root.put("app", BACKUP_APP_ID)
    root.put("version", BACKUP_VERSION)
    val routesArr = JSONArray()
    for (r in dao.routesOnce().filter { it.id in routeIds }) {
        val ro = JSONObject()
        ro.put("name", r.name)
        val busesArr = JSONArray()
        for (b in dao.busesOnce(r.id)) {
            val bo = JSONObject()
            bo.put("type", b.type)
            bo.put("startName", b.startName)
            bo.put("minutes", b.minutes)
            b.via?.let { bo.put("via", it) }
            if (includeArrivals) {
                val arr = JSONArray()
                dao.arrivalsOnce(b.id).forEach { a ->
                    val ao = JSONObject()
                    ao.put("minutes", a.minutes)
                    ao.put("day", a.day)
                    arr.put(ao)
                }
                bo.put("arrivals", arr)
            }
            busesArr.put(bo)
        }
        ro.put("buses", busesArr)
        routesArr.put(ro)
    }
    root.put("routes", routesArr)
    return root.toString(2)
}

// A file from another person is untrusted: check everything and cap sizes.
fun parseBackup(text: String): List<ExportRoute> {
    val root = try { JSONObject(text) } catch (e: Exception) {
        throw BackupException("This isn't a valid backup file.")
    }
    if (root.optString("app") != BACKUP_APP_ID) throw BackupException("This file isn't from Bus Time Table.")
    if (root.optInt("version", 0) !in 1..BACKUP_VERSION) throw BackupException("This backup is from a newer version of the app.")
    val routesArr = root.optJSONArray("routes") ?: throw BackupException("No routes found in this file.")
    if (routesArr.length() > 50) throw BackupException("Too many routes in one file (max 50).")

    val out = mutableListOf<ExportRoute>()
    for (i in 0 until routesArr.length()) {
        val ro = routesArr.optJSONObject(i) ?: continue
        val name = ro.optString("name").trim().take(60)
        if (name.isEmpty()) continue
        val busesArr = ro.optJSONArray("buses") ?: JSONArray()
        if (busesArr.length() > 500) throw BackupException("Too many buses on one route (max 500).")

        val buses = mutableListOf<ExportBus>()
        for (j in 0 until busesArr.length()) {
            val bo = busesArr.optJSONObject(j) ?: continue
            val minutes = bo.optInt("minutes", -1)
            if (minutes !in 0..1439) continue
            val start = bo.optString("startName").trim().take(60)
            if (start.isEmpty()) continue
            val type = bo.optString("type").let { if (it in BUS_TYPES) it else BUS_TYPES[0] }
            val via = bo.optString("via", "").takeIf { it in ROUTE_17_VIA }

            val arrivals = mutableListOf<Pair<Int, Long>>()
            bo.optJSONArray("arrivals")?.let { arr ->
                for (k in 0 until minOf(arr.length(), 1000)) {
                    val ao = arr.optJSONObject(k) ?: continue
                    val am = ao.optInt("minutes", -1)
                    val day = ao.optLong("day", -1)
                    if (am in 0..1439 && day in 0L..100_000L) arrivals.add(am to day)
                }
            }
            buses.add(ExportBus(type, start, minutes, via, arrivals))
        }
        out.add(ExportRoute(name, buses))
    }
    if (out.isEmpty()) throw BackupException("No usable routes found in this file.")
    return out
}

// Same-named routes are merged; buses you already have are skipped.
suspend fun importRoutes(dao: BusDao, routes: List<ExportRoute>): ImportResult {
    var routesAdded = 0
    var busesAdded = 0
    var busesSkipped = 0
    var arrivalsAdded = 0
    for (r in routes) {
        val existing = dao.routeByName(r.name)
        val routeId = if (existing != null) existing.id else {
            routesAdded++
            dao.addRoute(BusRoute(name = r.name))
        }
        val have = dao.busesOnce(routeId)
            .map { Triple(it.type, it.startName, it.minutes) to it.via }
            .toMutableSet()
        for (b in r.buses) {
            val key = Triple(b.type, b.startName, b.minutes) to b.via
            if (key in have) { busesSkipped++; continue }
            val busId = dao.addBus(
                Bus(routeId = routeId, type = b.type, startName = b.startName, minutes = b.minutes, via = b.via)
            )
            have.add(key)
            busesAdded++
            dao.addDestination(Destination(b.startName))
            for ((m, d) in b.arrivals) {
                dao.addArrival(Arrival(busId = busId, minutes = m, day = d))
                arrivalsAdded++
            }
        }
    }
    return ImportResult(routesAdded, busesAdded, busesSkipped, arrivalsAdded)
}

fun readTextLimited(ctx: Context, uri: Uri, maxBytes: Int = 1_000_000): String {
    val input = ctx.contentResolver.openInputStream(uri) ?: throw BackupException("Couldn't open that file.")
    input.use { s ->
        val buf = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var total = 0
        while (true) {
            val n = s.read(chunk)
            if (n < 0) break
            total += n
            if (total > maxBytes) throw BackupException("That file is too large to be a route backup.")
            buf.write(chunk, 0, n)
        }
        return buf.toString("UTF-8")
    }
}

// ---------- PROFILE (stored only on this phone, never exported) ----------
private const val PROFILE_PREFS = "profile"

fun loadName(ctx: Context): String =
    ctx.getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE).getString("name", "") ?: ""

fun saveName(ctx: Context, name: String) {
    ctx.getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE)
        .edit().putString("name", name.trim().take(40)).apply()
}

private fun photoFile(ctx: Context) = File(ctx.filesDir, "profile.jpg")

fun loadProfileImage(ctx: Context): ImageBitmap? =
    photoFile(ctx).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }

fun deleteProfileImage(ctx: Context) {
    photoFile(ctx).delete()
}

// Copies the picked photo into the app's private storage, shrunk to max 768 px.
fun saveProfileImage(ctx: Context, uri: Uri): Boolean = try {
    val bmp: Bitmap? = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val scale = minOf(1f, 768f / maxOf(w, h))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > 1536 || bounds.outHeight / sample > 1536) sample *= 2
        ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }
    if (bmp == null) false else {
        photoFile(ctx).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        true
    }
} catch (e: Exception) {
    false
}