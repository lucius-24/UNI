package com.example.ui.screens

import com.example.model.TIRE_REMINDER_MAX_KPA
import com.example.model.TIRE_REMINDER_MIN_KPA
import com.example.model.TireStatus
import com.example.telemetry.TelemetryReport
import com.example.telemetry.VehicleDataState
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AmberFuel
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary

private val pressureKeys = listOf("lfTyrePressure", "rfTyrePressure", "lrTyrePressure", "rrTyrePressure")
private val minimumTirePressure = BigDecimal.valueOf(TIRE_REMINDER_MIN_KPA.toLong(), 2)
private val maximumTirePressure = BigDecimal.valueOf(TIRE_REMINDER_MAX_KPA.toLong(), 2)
internal const val sample12VVoltage = "13.8 V"

internal enum class TirePressureStatus { NORMAL, HIGH, LOW, UNKNOWN }

internal data class TireReading(
    val positionLabel: String,
    val pressureBar: BigDecimal?,
    val tempC: Int?
) {
    val pressureText: String get() = pressureBar.asBarText()
    val status: TirePressureStatus get() = pressureBar.pressureStatus()
}

private fun BigDecimal?.pressureStatus(): TirePressureStatus = when {
    this == null -> TirePressureStatus.UNKNOWN
    this > maximumTirePressure -> TirePressureStatus.HIGH
    this < minimumTirePressure -> TirePressureStatus.LOW
    else -> TirePressureStatus.NORMAL
}

private fun TirePressureStatus.color(): Color = when (this) {
    TirePressureStatus.HIGH -> AmberFuel
    TirePressureStatus.LOW -> CrimsonAlert
    TirePressureStatus.NORMAL -> InkPrimary
    TirePressureStatus.UNKNOWN -> InkSecondary
}

internal fun TireReading.pressureColor(): Color = status.color()

private fun BigDecimal?.asBarText(): String =
    this?.setScale(1, RoundingMode.HALF_UP)?.toPlainString()?.plus(" bar") ?: "—"

private fun TelemetryReport.pressureBar(key: String): BigDecimal? =
    dashboardValue(key).substringBefore(' ').toBigDecimalOrNull()?.movePointLeft(2)

internal fun TelemetryReport.detailReading(key: String): String =
    if (key in pressureKeys) pressureBar(key).asBarText() else dashboardValue(key)

internal fun TelemetryReport.detailReadingColor(key: String): Color =
    if (key in pressureKeys) pressureBar(key).pressureStatus().color() else InkPrimary

internal fun VehicleDataState.tireReadings(tires: List<TireStatus>): List<TireReading> =
    tires.take(pressureKeys.size).mapIndexed { index, tire ->
        TireReading(
            positionLabel = tire.positionLabel,
            pressureBar = base.value?.pressureBar(pressureKeys[index])
                ?: tire.pressureBar.toString().toBigDecimalOrNull().takeIf { showSampleReadings },
            tempC = tire.tempC.takeIf { showSampleReadings }
        )
    }

internal val VehicleDataState.showSampleReadings: Boolean get() = !connected && !restoring

internal fun VehicleDataState.baseReading(key: String, sample: String): String =
    base.value?.dashboardValue(key) ?: if (showSampleReadings) sample else "—"

internal fun VehicleDataState.electricRange(sample: Long): String =
    energy.value?.pureElectricRange() ?: if (showSampleReadings) "$sample km" else "—"

internal fun VehicleDataState.lockReading(sample: Boolean): String {
    val report = base.value ?: return if (!showSampleReadings) "门锁未知" else
        if (sample) "已落锁" else "已解锁"
    val locks = listOf("leftFront", "rightFront", "leftRear", "rightRear")
        .map { report.dashboardValue("${it}DoorLock") }
    return when {
        locks.any { it == "已解锁" } -> "有车门已解锁"
        locks.all { it == "已闭锁" } -> "四门已锁"
        else -> "门锁状态不完整"
    }
}

internal fun VehicleDataState.openingReading(key: String, label: String, sampleClosed: Boolean): String {
    val report = base.value ?: return if (!showSampleReadings) "${label}未知" else
        "$label${if (sampleClosed) "关闭" else "开启"}"
    return when (report.dashboardValue(key)) {
        "关闭" -> "${label}关闭"
        "开启" -> "${label}开启"
        else -> "${label}未知"
    }
}

internal fun VehicleDataState.windowsStatus(sampleClosed: Boolean): String {
    val report = base.value ?: return if (!showSampleReadings) "车窗状态未知"
        else if (sampleClosed) "全车已关" else "透气开启"
    val windows = listOf("diverWindow", "passengerWindow", "leftRearWindow", "rightRearWindow", "sunroof")
        .map(report::dashboardValue)
    return when {
        windows.any { it == "开启" } -> "有车窗或天窗开启"
        windows.all { it == "关闭" } -> "车窗天窗均关闭"
        else -> "车窗状态不完整"
    }
}

internal fun VehicleDataState.syncStatusLabel(): String {
    val time = maxOf(base.receivedAt, energy.receivedAt).takeIf { it > 0 }
        ?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it)) }
    return when {
        restoring -> "恢复车况中"
        busy -> "正在同步"
        vehicleCount > 1 && selected < 0 -> "请选择车辆"
        paused -> "同步暂缓"
        !connected -> "尚未连接实车"
        time == null && (notice != null || base.problem != null || energy.problem != null) -> "同步未完成"
        time == null -> "尚未同步"
        base.problem != null && energy.problem != null -> "$time 保留上次车况"
        base.problem != null || energy.problem != null || base.value == null || energy.value == null -> "$time 部分同步"
        base.restored && energy.restored -> "$time 上次同步"
        base.restored || energy.restored -> "$time 部分同步"
        else -> "$time 已同步"
    }
}
