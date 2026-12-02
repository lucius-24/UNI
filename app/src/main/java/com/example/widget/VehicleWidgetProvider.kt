package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.model.OfficialCarPaint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class VehicleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val current = VehicleWidgetPrefs.read(context)
        val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

        val updatedSnapshot = when (action) {
            ACTION_TOGGLE_LOCK -> {
                val nextLocked = !current.locked
                val label = if (nextLocked) "已落锁 ($timeText)" else "已解锁 ($timeText)"
                current.copy(locked = nextLocked, statusNote = label)
            }

            ACTION_TOGGLE_CLIMATE -> {
                val nextClimate = !current.climateOn
                val label = if (nextClimate) "空调 ${current.targetTempC}°C ($timeText)" else "空调已关 ($timeText)"
                current.copy(climateOn = nextClimate, statusNote = label)
            }

            ACTION_TOGGLE_TRUNK -> {
                val nextTrunk = !current.trunkOpen
                val label = if (nextTrunk) "尾门开启 ($timeText)" else "尾门闭合 ($timeText)"
                current.copy(trunkOpen = nextTrunk, statusNote = label)
            }

            ACTION_FIND_CAR -> {
                current.copy(statusNote = "闪灯寻车 ($timeText)")
            }

            else -> return
        }

        VehicleWidgetPrefs.write(context, updatedSnapshot)
        updateAllWidgets(context)
    }

    companion object {
        const val ACTION_TOGGLE_LOCK = "com.unikidd.garage.ACTION_TOGGLE_LOCK"
        const val ACTION_TOGGLE_CLIMATE = "com.unikidd.garage.ACTION_TOGGLE_CLIMATE"
        const val ACTION_TOGGLE_TRUNK = "com.unikidd.garage.ACTION_TOGGLE_TRUNK"
        const val ACTION_FIND_CAR = "com.unikidd.garage.ACTION_FIND_CAR"

        private val SUPPORTED_ACTIONS = setOf(
            ACTION_TOGGLE_LOCK,
            ACTION_TOGGLE_CLIMATE,
            ACTION_TOGGLE_TRUNK,
            ACTION_FIND_CAR
        )

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, VehicleWidgetProvider::class.java)
            )
            for (id in ids) {
                updateSingleWidget(context, manager, id)
            }
        }

        fun requestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = AppWidgetManager.getInstance(context)
                val provider = ComponentName(context, VehicleWidgetProvider::class.java)
                if (manager.isRequestPinAppWidgetSupported) {
                    return manager.requestPinAppWidget(provider, null, null)
                }
            }
            return false
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val snapshot = VehicleWidgetPrefs.read(context)
            val views = RemoteViews(context.packageName, R.layout.widget_vehicle_control)

            val paint = OfficialCarPaint.fromId(snapshot.paintColorId)
            views.setImageViewResource(R.id.widget_car_thumb, paint.heroDrawableRes)
            views.setTextViewText(R.id.widget_title, "长安 UNI-K iDD")
            views.setTextViewText(R.id.widget_plate_text, "· ${snapshot.plateNumber}")
            views.setTextViewText(R.id.widget_range_value, "${snapshot.totalRangeKm}")
            views.setProgressBar(R.id.widget_ev_progress, 100, snapshot.evBatteryPercent.coerceIn(0, 100), false)
            views.setTextViewText(R.id.widget_ev_percent, "${snapshot.evBatteryPercent}%")

            val colorActive = Color.parseColor("#007AFF")
            val colorInactive = Color.parseColor("#1E293B")
            val colorUnlockedBadge = Color.parseColor("#10B981")

            // Top-right real vehicle status pill & Lock button (locked = active blue, unlocked = inactive slate)
            if (snapshot.locked) {
                views.setTextViewText(R.id.widget_lock_badge, "已落锁")
                views.setTextColor(R.id.widget_lock_badge, colorActive)
                views.setInt(R.id.widget_lock_badge, "setBackgroundResource", R.drawable.widget_badge_bg)
                views.setImageViewResource(R.id.img_widget_lock_icon, R.drawable.ic_widget_lock)
                views.setTextViewText(R.id.txt_widget_lock_label, "已落锁")
                views.setTextColor(R.id.txt_widget_lock_label, colorActive)
                views.setInt(R.id.btn_widget_lock, "setBackgroundResource", R.drawable.widget_btn_active_bg)
            } else {
                views.setTextViewText(R.id.widget_lock_badge, "已解锁")
                views.setTextColor(R.id.widget_lock_badge, colorUnlockedBadge)
                views.setInt(R.id.widget_lock_badge, "setBackgroundResource", R.drawable.widget_badge_unlocked_bg)
                views.setImageViewResource(R.id.img_widget_lock_icon, R.drawable.ic_widget_unlock)
                views.setTextViewText(R.id.txt_widget_lock_label, "落锁")
                views.setTextColor(R.id.txt_widget_lock_label, colorInactive)
                views.setInt(R.id.btn_widget_lock, "setBackgroundResource", R.drawable.widget_btn_bg)
            }

            // Climate button
            if (snapshot.climateOn) {
                views.setImageViewResource(R.id.img_widget_climate_icon, R.drawable.ic_widget_ac_active)
                views.setTextViewText(R.id.txt_widget_climate_label, "${snapshot.targetTempC}°C")
                views.setTextColor(R.id.txt_widget_climate_label, colorActive)
                views.setInt(R.id.btn_widget_climate, "setBackgroundResource", R.drawable.widget_btn_active_bg)
            } else {
                views.setImageViewResource(R.id.img_widget_climate_icon, R.drawable.ic_widget_ac)
                views.setTextViewText(R.id.txt_widget_climate_label, "空调")
                views.setTextColor(R.id.txt_widget_climate_label, colorInactive)
                views.setInt(R.id.btn_widget_climate, "setBackgroundResource", R.drawable.widget_btn_bg)
            }

            // Trunk button (unified hatchback open-tailgate icon)
            if (snapshot.trunkOpen) {
                views.setImageViewResource(R.id.img_widget_trunk_icon, R.drawable.ic_widget_trunk_active)
                views.setTextViewText(R.id.txt_widget_trunk_label, "关尾门")
                views.setTextColor(R.id.txt_widget_trunk_label, colorActive)
                views.setInt(R.id.btn_widget_trunk, "setBackgroundResource", R.drawable.widget_btn_active_bg)
            } else {
                views.setImageViewResource(R.id.img_widget_trunk_icon, R.drawable.ic_widget_trunk)
                views.setTextViewText(R.id.txt_widget_trunk_label, "尾门")
                views.setTextColor(R.id.txt_widget_trunk_label, colorInactive)
                views.setInt(R.id.btn_widget_trunk, "setBackgroundResource", R.drawable.widget_btn_bg)
            }

            // Find Car button (inactive slate #1E293B on clean white #FFFFFF, no jarring orange)
            views.setImageViewResource(R.id.img_widget_find_icon, R.drawable.ic_widget_find)
            views.setTextViewText(R.id.txt_widget_find_label, "寻车")
            views.setTextColor(R.id.txt_widget_find_label, colorInactive)
            views.setInt(R.id.btn_widget_find, "setBackgroundResource", R.drawable.widget_btn_bg)

            // Launch app on header tap
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val launchPending = PendingIntent.getActivity(
                context,
                100,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_header, launchPending)

            // Quick control button PendingIntents
            views.setOnClickPendingIntent(R.id.btn_widget_lock, actionPendingIntent(context, ACTION_TOGGLE_LOCK, 201))
            views.setOnClickPendingIntent(R.id.btn_widget_climate, actionPendingIntent(context, ACTION_TOGGLE_CLIMATE, 202))
            views.setOnClickPendingIntent(R.id.btn_widget_trunk, actionPendingIntent(context, ACTION_TOGGLE_TRUNK, 203))
            views.setOnClickPendingIntent(R.id.btn_widget_find, actionPendingIntent(context, ACTION_FIND_CAR, 204))

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun actionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, VehicleWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
