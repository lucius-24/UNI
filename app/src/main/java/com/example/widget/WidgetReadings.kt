package com.example.widget

import com.example.telemetry.VehicleDataState
import com.example.ui.screens.asQuantity
import com.example.ui.screens.energyMetrics
import com.example.ui.screens.lockReading
import com.example.ui.screens.openingReading

internal fun VehicleDataState.widgetSnapshot() = LiveWidgetSnapshot(
    electric = energy.value?.pureElectricRange() ?: "—",
    fuel = base.value?.dashboardValue("remainedOilMile") ?: "—",
    baseTime = base.receivedAt,
    energyTime = energy.receivedAt,
    baseRetained = base.problem != null || base.restored,
    energyRetained = energy.problem != null || energy.restored,
    fuelLeftover = base.value?.dashboardValue("fuelLeftover"),
    bodyStatus = base.value?.let { lockReading(false) + " · " + openingReading("sunroof", "天窗", false) }
)

internal class WidgetReadings(snapshot: LiveWidgetSnapshot?) {
    private val metrics = energyMetrics(snapshot?.electric, snapshot?.fuel, snapshot?.fuelLeftover)
    val rangeLabel = when {
        metrics.combinedKm != null -> "综合续航"
        metrics.electricKm != null -> "纯电侧续航"
        metrics.fuelKm != null -> "燃油侧续航"
        else -> "续航"
    }
    val range = metrics.displayRangeKm.withKm()
    val electric = metrics.electricKm.withKm()
    val fuel = metrics.fuelKm.withKm()
    val electricProgress = metrics.electricProgress
    val fuelProgress = metrics.fuelProgress
    val bodyStatus = snapshot?.bodyStatus ?: "门锁待同步 · 天窗待同步"

    private fun Double?.withKm() = if (this == null) "—" else asQuantity() + " km"
}
