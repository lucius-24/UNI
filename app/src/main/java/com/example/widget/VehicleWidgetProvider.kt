package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.model.OfficialCarPaint
import com.example.ui.screens.NEDC_ELECTRIC_KM
import com.example.ui.screens.TANK_LITERS
import kotlin.math.roundToInt

class VehicleWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) updateAllWidgets(context)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        updateWidgets(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    companion object {
        private const val STUDIO_PHOTO_HEIGHT_RATIO = 768f / 1376f

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, VehicleWidgetProvider::class.java))
            updateWidgets(context, manager, ids)
        }

        fun requestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            return manager.requestPinAppWidget(ComponentName(context, VehicleWidgetProvider::class.java), null, null)
        }

        private fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            if (ids.isEmpty()) return
            val prefs = VehicleWidgetPrefs.read(context)
            val snapshot = LiveWidgetPrefs.read(context)
            val readings = WidgetReadings(snapshot)
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val launchPending = PendingIntent.getActivity(
                context, 100, launchIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val paint = OfficialCarPaint.fromId(prefs.paintColorId)
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_vehicle_control)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val options = manager.getAppWidgetOptions(id)
                    val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                    val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
                    if (width > 24 && height > 66) {
                        // Root padding and column gap total 24 dp. Photo takes 1.15 of 2.15 shares.
                        val photoWidth = (width - 24) * 1.15f / 2.15f
                        val photoHeight = minOf(photoWidth * STUDIO_PHOTO_HEIGHT_RATIO, height - 66f)
                        views.setViewLayoutHeight(R.id.widget_car_frame, photoHeight, TypedValue.COMPLEX_UNIT_DIP)
                    } else {
                        views.setViewLayoutHeight(R.id.widget_car_frame, -1f, TypedValue.COMPLEX_UNIT_DIP)
                    }
                }
                views.setOnClickPendingIntent(R.id.widget_root, launchPending)
                views.setImageViewResource(R.id.widget_car_thumb, paint.heroDrawableRes)
                views.setTextViewText(R.id.widget_plate_text, prefs.plateNumber)
                views.setTextViewText(R.id.widget_range_caption, readings.rangeLabel)
                views.setTextViewText(R.id.widget_range_value, readings.range)
                views.setTextViewText(R.id.widget_ev_value, readings.electric)
                views.setTextViewText(R.id.widget_fuel_value, readings.fuel)
                views.setProgressBar(R.id.widget_ev_progress, 100, (readings.electricProgress * 100).roundToInt(), false)
                views.setProgressBar(R.id.widget_fuel_progress, 100, (readings.fuelProgress * 100).roundToInt(), false)
                views.setContentDescription(R.id.widget_ev_progress, "纯电续航占比，参考 $NEDC_ELECTRIC_KM 公里")
                views.setContentDescription(R.id.widget_fuel_progress, "估算剩余油量占比，油箱容量 $TANK_LITERS 升")
                views.setTextViewText(
                    R.id.widget_body_status,
                    if (snapshot == null) context.getString(R.string.widget_live_disabled) else readings.bodyStatus
                )
                views.setContentDescription(
                    R.id.widget_body_status,
                    if (snapshot?.baseRetained == true) "上次车况 · " + readings.bodyStatus else null
                )
                manager.updateAppWidget(id, views)
            }
        }
    }
}
