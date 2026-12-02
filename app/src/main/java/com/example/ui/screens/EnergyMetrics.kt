package com.example.ui.screens

import com.example.telemetry.VehicleDataState
import java.math.BigDecimal
import java.util.Locale
import kotlin.math.roundToInt

internal const val TANK_LITERS = 53
internal const val NEDC_ELECTRIC_KM = 130
internal const val NOMINAL_BATTERY_KWH = 30.74

internal data class EnergyMetrics(
    val electricKm: Double?,
    val fuelKm: Double?,
    val fuelLiters: Double?
) {
    val electricRatio get() = electricKm?.div(NEDC_ELECTRIC_KM)
    val fuelRatio get() = fuelLiters?.div(TANK_LITERS)
    val estimatedElectricKwh get() = electricRatio?.takeIf { it <= 1.0 }?.times(NOMINAL_BATTERY_KWH)
    val combinedKm get() = electricKm?.let { electric -> fuelKm?.plus(electric) }
    val displayRangeKm get() = combinedKm ?: electricKm ?: fuelKm

    val electricProgress get() = electricRatio?.coerceIn(0.0, 1.0)?.toFloat() ?: 0f
    val fuelProgress get() = fuelRatio?.toFloat() ?: 0f
    val electricShareText get() = "续航占比 ${electricRatio.percentLabel()}"
    val fuelShareText get() = "油量估算 ${fuelRatio.percentLabel()}"

    val electricCapacityText get() = estimatedElectricKwh?.let {
        "约 ${String.format(Locale.ROOT, "%.1f", it)} / $NOMINAL_BATTERY_KWH kWh"
    } ?: "标称 $NOMINAL_BATTERY_KWH kWh"
    val fuelTankText get() = "${fuelLiters.asQuantity()} / $TANK_LITERS L"
}

internal fun VehicleDataState.energyMetrics(): EnergyMetrics = energyMetrics(
    energy.value?.pureElectricRange(),
    base.value?.dashboardValue("remainedOilMile"),
    base.value?.dashboardValue("fuelLeftover")
)

internal fun energyMetrics(electric: String?, fuel: String?, fuelLeftover: String?): EnergyMetrics = EnergyMetrics(
    electricKm = electric.readingNumber("km"),
    fuelKm = fuel.readingNumber("km"),
    fuelLiters = fuelLeftover.readingNumber("L")?.takeIf { it <= TANK_LITERS }
)

internal fun Double?.asQuantity(): String =
    this?.let { BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() } ?: "—"

private fun Double?.percentLabel(): String = this?.let { "${(it * 100).roundToInt()}%" } ?: "—"

private fun String?.readingNumber(unit: String): Double? {
    if (this == null || !endsWith(unit, ignoreCase = true)) return null
    return dropLast(unit.length).trim().toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
}
