package com.example.bustimetable

import java.util.Locale

private val MULTI_SPACE_REGEX = Regex("\\s+")

fun dedupeStopNames(rawStops: Iterable<String>, limit: Int? = null): List<String> {
    val cleaned = rawStops
        .map { it.trim().replace(MULTI_SPACE_REGEX, " ") }
        .filter { it.isNotEmpty() }
        .groupBy { it.lowercase(Locale.ROOT) }
        .values
        .map { group ->
            group.firstOrNull { s -> s.any { it.isUpperCase() } } ?: group.first()
        }
        .sortedBy { it.lowercase(Locale.ROOT) }

    return if (limit != null) cleaned.take(limit) else cleaned
}