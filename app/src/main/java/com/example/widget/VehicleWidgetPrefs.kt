package com.example.widget

import android.content.Context
import com.example.model.OfficialCarPaint
import com.example.model.VehicleState

data class WidgetVehicleSnapshot(
    val modelName: String = "长安 UNI-K iDD 2022款",
    val plateNumber: String = "渝A·D8862",
    val paintColorId: String = OfficialCarPaint.AZURE_BLUE.id,
    val locked: Boolean = true,
    val climateOn: Boolean = false,
    val targetTempC: Int = 22,
    val trunkOpen: Boolean = false,
    val evBatteryPercent: Int = 86,
    val evRangeKm: Int = 112,
    val totalRangeKm: Int = 886,
    val statusNote: String = "蓝牙近场钥匙就绪 · 空调关闭",
    val lastUpdatedMs: Long = 0L
)

object VehicleWidgetPrefs {
    const val PREFS_NAME = "unik_idd_widget_prefs"
    private const val KEY_MODEL_NAME = "model_name"
    private const val KEY_PLATE_NUMBER = "plate_number"
    private const val KEY_PAINT_COLOR_ID = "paint_color_id"
    private const val KEY_LOCKED = "locked"
    private const val KEY_CLIMATE_ON = "climate_on"
    private const val KEY_TARGET_TEMP = "target_temp"
    private const val KEY_TRUNK_OPEN = "trunk_open"
    private const val KEY_EV_BATTERY = "ev_battery"
    private const val KEY_EV_RANGE = "ev_range"
    private const val KEY_TOTAL_RANGE = "total_range"
    private const val KEY_STATUS_NOTE = "status_note"
    private const val KEY_LAST_UPDATED = "last_updated_ms"

    fun read(context: Context): WidgetVehicleSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WidgetVehicleSnapshot(
            modelName = prefs.getString(KEY_MODEL_NAME, "长安 UNI-K iDD 2022款") ?: "长安 UNI-K iDD 2022款",
            plateNumber = prefs.getString(KEY_PLATE_NUMBER, "渝A·D8862") ?: "渝A·D8862",
            paintColorId = prefs.getString(KEY_PAINT_COLOR_ID, OfficialCarPaint.AZURE_BLUE.id) ?: OfficialCarPaint.AZURE_BLUE.id,
            locked = prefs.getBoolean(KEY_LOCKED, true),
            climateOn = prefs.getBoolean(KEY_CLIMATE_ON, false),
            targetTempC = prefs.getInt(KEY_TARGET_TEMP, 22),
            trunkOpen = prefs.getBoolean(KEY_TRUNK_OPEN, false),
            evBatteryPercent = prefs.getInt(KEY_EV_BATTERY, 86),
            evRangeKm = prefs.getInt(KEY_EV_RANGE, 112),
            totalRangeKm = prefs.getInt(KEY_TOTAL_RANGE, 886),
            statusNote = prefs.getString(KEY_STATUS_NOTE, "蓝牙近场钥匙就绪 · 空调关闭") ?: "蓝牙近场钥匙就绪",
            lastUpdatedMs = prefs.getLong(KEY_LAST_UPDATED, 0L)
        )
    }

    fun write(context: Context, snapshot: WidgetVehicleSnapshot) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_MODEL_NAME, snapshot.modelName)
            .putString(KEY_PLATE_NUMBER, snapshot.plateNumber)
            .putString(KEY_PAINT_COLOR_ID, snapshot.paintColorId)
            .putBoolean(KEY_LOCKED, snapshot.locked)
            .putBoolean(KEY_CLIMATE_ON, snapshot.climateOn)
            .putInt(KEY_TARGET_TEMP, snapshot.targetTempC)
            .putBoolean(KEY_TRUNK_OPEN, snapshot.trunkOpen)
            .putInt(KEY_EV_BATTERY, snapshot.evBatteryPercent)
            .putInt(KEY_EV_RANGE, snapshot.evRangeKm)
            .putInt(KEY_TOTAL_RANGE, snapshot.totalRangeKm)
            .putString(KEY_STATUS_NOTE, snapshot.statusNote)
            .putLong(KEY_LAST_UPDATED, System.currentTimeMillis())
            .apply()
    }

    fun syncFromVehicleState(context: Context, state: VehicleState, note: String? = null) {
        val defaultNote = buildString {
            append(if (state.bleAutoUnlockEnabled) "蓝牙近场自动解锁已开启" else "蓝牙近场解锁已暂停")
            append(" · ")
            append(if (state.climateOn) "空调运行中 ${state.targetTempC}°C" else "空调已关闭")
        }
        write(
            context,
            WidgetVehicleSnapshot(
                modelName = state.modelName,
                plateNumber = state.plateNumber,
                paintColorId = state.paintColorId,
                locked = state.locked,
                climateOn = state.climateOn,
                targetTempC = state.targetTempC.toInt(),
                trunkOpen = state.trunkOpen,
                evBatteryPercent = state.evBatteryPercent.toInt(),
                evRangeKm = state.evRangeKm.toInt(),
                totalRangeKm = state.totalRangeKm.toInt(),
                statusNote = note ?: defaultNote
            )
        )
    }
}
