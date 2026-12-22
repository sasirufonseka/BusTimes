package com.example.bustimetable

import android.content.Context

object RoutePrefs {
    private const val PREFS = "bustimes_widget_prefs"
    private const val KEY_ROUTE_ID = "selected_route_id"

    fun getRouteId(context: Context): Long? {
        val v = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_ROUTE_ID, -1L)
        return if (v == -1L) null else v
    }

    fun setRouteId(context: Context, routeId: Long) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_ROUTE_ID, routeId)
            .commit()
    }
}