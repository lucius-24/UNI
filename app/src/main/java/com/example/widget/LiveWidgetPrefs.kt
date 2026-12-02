package com.example.widget

import android.content.Context

data class LiveWidgetSnapshot(
    val electric: String,
    val fuel: String,
    val baseTime: Long,
    val energyTime: Long,
    val baseRetained: Boolean,
    val energyRetained: Boolean,
    val fuelLeftover: String? = null,
    val bodyStatus: String? = null
)

object LiveWidgetPrefs {
    private fun prefs(context: Context) =
        context.getSharedPreferences("garage_live_widget", Context.MODE_PRIVATE)

    fun enabled(context: Context): Boolean = prefs(context).getBoolean("enabled", false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().clear().putBoolean("enabled", enabled).apply()
    }

    fun read(context: Context): LiveWidgetSnapshot? {
        val values = prefs(context)
        if (!values.getBoolean("enabled", false)) return null
        return LiveWidgetSnapshot(
            values.getString("electric", "—") ?: "—",
            values.getString("fuel", "—") ?: "—",
            values.getLong("baseTime", 0L),
            values.getLong("energyTime", 0L),
            values.getBoolean("baseRetained", false),
            values.getBoolean("energyRetained", false),
            values.getString("fuelLeftover", null),
            values.getString("bodyStatus", null)
        )
    }

    fun write(context: Context, snapshot: LiveWidgetSnapshot) {
        prefs(context).edit()
            .putString("electric", snapshot.electric)
            .putString("fuel", snapshot.fuel)
            .putLong("baseTime", snapshot.baseTime)
            .putLong("energyTime", snapshot.energyTime)
            .putBoolean("baseRetained", snapshot.baseRetained)
            .putBoolean("energyRetained", snapshot.energyRetained)
            .putString("fuelLeftover", snapshot.fuelLeftover)
            .putString("bodyStatus", snapshot.bodyStatus)
            .apply()
    }
}
