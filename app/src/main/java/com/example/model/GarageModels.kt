package com.example.model

import androidx.annotation.DrawableRes
import com.example.R

enum class OfficialCarPaint(
    val id: String,
    val labelZh: String,
    val finishLabelZh: String,
    val swatchPrimaryHex: Long,
    val swatchHighlightHex: Long,
    @DrawableRes val heroDrawableRes: Int,
    @DrawableRes val topViewDrawableRes: Int,
    val topViewRotationDeg: Float
) {
    AZURE_BLUE(
        id = "azure_blue",
        labelZh = "碧空蓝",
        finishLabelZh = "金属珠光漆",
        swatchPrimaryHex = 0xFF7BB4E3,
        swatchHighlightHex = 0xFFCDE7FA,
        heroDrawableRes = R.drawable.img_unik_studio_hero_blue_1796214207417,
        topViewDrawableRes = R.drawable.img_unik_light_topview_1796201927369,
        topViewRotationDeg = 180f
    ),
    ATOMIC_GREY(
        id = "atomic_grey",
        labelZh = "原子灰",
        finishLabelZh = "质感水泥灰",
        swatchPrimaryHex = 0xFF9EA4AC,
        swatchHighlightHex = 0xFFD9DEE4,
        heroDrawableRes = R.drawable.img_unik_studio_atomic_grey_1796219760171,
        topViewDrawableRes = R.drawable.img_unik_light_topview_1796201927369,
        topViewRotationDeg = 180f
    ),
    INTERSTELLAR_GREY(
        id = "interstellar_grey",
        labelZh = "星际灰",
        finishLabelZh = "深空金属漆",
        swatchPrimaryHex = 0xFF535B66,
        swatchHighlightHex = 0xFF9AA3B0,
        heroDrawableRes = R.drawable.img_unik_studio_interstellar_grey_1796219761080,
        topViewDrawableRes = R.drawable.img_unik_light_topview_1796201927369,
        topViewRotationDeg = 180f
    ),
    STAR_WHITE(
        id = "star_white",
        labelZh = "星辰白",
        finishLabelZh = "星辰珠光漆",
        swatchPrimaryHex = 0xFFE5EBF0,
        swatchHighlightHex = 0xFFFFFFFF,
        heroDrawableRes = R.drawable.img_unik_studio_star_white_1796219760785,
        topViewDrawableRes = R.drawable.img_unik_light_topview_1796201927369,
        topViewRotationDeg = 180f
    ),
    DIAMOND_BLACK(
        id = "diamond_black",
        labelZh = "星钻黑",
        finishLabelZh = "曜石镜面黑",
        swatchPrimaryHex = 0xFF1F252E,
        swatchHighlightHex = 0xFF647080,
        heroDrawableRes = R.drawable.img_unik_studio_diamond_black_1796219762285,
        topViewDrawableRes = R.drawable.img_unik_light_topview_1796201927369,
        topViewRotationDeg = 180f
    ),
    RADIANT_RED(
        id = "radiant_red",
        labelZh = "耀动红",
        finishLabelZh = "魅影金属红",
        swatchPrimaryHex = 0xFF9E1F2E,
        swatchHighlightHex = 0xFFE65C6E,
        heroDrawableRes = R.drawable.img_unik_studio_radiant_red_1796219762914,
        topViewDrawableRes = R.drawable.img_unik_light_topview_1796201927369,
        topViewRotationDeg = 180f
    );

    companion object {
        fun fromId(id: String): OfficialCarPaint =
            entries.firstOrNull { it.id == id } ?: AZURE_BLUE
    }
}

enum class DriveMode(val labelZh: String, val shortLabel: String) {
    EV("纯电 EV", "纯电"),
    HEV("智能混动", "混动"),
    SAVE("i-X 保电", "保电");

    companion object {
        fun fromRaw(raw: String): DriveMode =
            entries.firstOrNull { it.name == raw } ?: HEV
    }
}

enum class UnlockActionType(val labelZh: String) {
    BLE_AUTO_UNLOCK("蓝牙近场解锁"),
    BLE_AUTO_LOCK("离车自动落锁"),
    REMOTE_LOCK("远程落锁"),
    REMOTE_UNLOCK("远程解锁"),
    CLIMATE_TOGGLE("极速空调"),
    TRUNK_TOGGLE("电动尾门"),
    FIND_CAR("闪灯寻车"),
    DIAGNOSTIC_SCAN("全车体检");

    companion object {
        fun fromRaw(raw: String): UnlockActionType =
            entries.firstOrNull { it.name == raw } ?: REMOTE_LOCK
    }
}

data class VehicleState(
    val id: String = DEFAULT_VEHICLE_ID,
    val modelName: String = "长安 UNI-K iDD 2022款",
    val plateNumber: String = "渝A·D8862",
    val paintColorId: String = OfficialCarPaint.AZURE_BLUE.id,
    val locked: Boolean = true,
    val climateOn: Boolean = false,
    val targetTempC: Long = 22L,
    val cabinTempC: Long = 24L,
    val trunkOpen: Boolean = false,
    val windowsClosed: Boolean = true,
    val sunroofClosed: Boolean = true,
    val chargingActive: Boolean = false,
    val chargeLimitPercent: Long = 90L,
    val evBatteryPercent: Long = 86L,
    val evRangeKm: Long = 112L,
    val fuelPercent: Long = 74L,
    val totalRangeKm: Long = 886L,
    val driveMode: String = DriveMode.HEV.name,
    val odometerKm: Long = 26480L,
    val batteryHealthPercent: Int = 97,
    val oilLifePercent: Int = 78,
    val battery12vVolts: Float = 12.7f,
    val healthScore: Long = 98L,
    val bleAutoUnlockEnabled: Boolean = true,
    val bleAutoLockEnabled: Boolean = true,
    val bleWelcomeLightEnabled: Boolean = true,
    val bleUnlockRssiThreshold: Long = -62L,
    val boundBleDeviceName: String = "",
    val boundBleDeviceAddress: String = ""
) {
    val fuelRangeKm: Long
        get() = (totalRangeKm - evRangeKm).coerceAtLeast(0L)

    companion object {
        const val DEFAULT_VEHICLE_ID = "unik_idd_2022"
    }
}

data class UnlockLog(
    val id: String = "",
    val actionType: String = UnlockActionType.REMOTE_LOCK.name,
    val summary: String = "",
    val rssiDbm: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
)

internal const val TIRE_REMINDER_MIN_KPA = 230
internal const val TIRE_REMINDER_MAX_KPA = 280
internal val tireReminderRange = "App 提示 ${TIRE_REMINDER_MIN_KPA / 100.0}–${TIRE_REMINDER_MAX_KPA / 100.0} bar"

data class TireStatus(
    val positionLabel: String,
    val pressureBar: Float,
    val tempC: Int
) {
    val isHigh: Boolean get() = pressureBar > TIRE_REMINDER_MAX_KPA / 100f
    val isLow: Boolean get() = pressureBar < TIRE_REMINDER_MIN_KPA / 100f
    val healthy: Boolean get() = !isHigh && !isLow
}

enum class DiagnosticStatus(val labelZh: String) {
    NORMAL("正常"),
    HIGH("偏高"),
    WARNING("异常"),
    UNKNOWN("待读取"),
    OBSERVED("有读数")
}

data class DiagnosticItem(
    val name: String,
    val detail: String,
    val status: DiagnosticStatus = DiagnosticStatus.NORMAL
) {
    val healthy: Boolean get() = status == DiagnosticStatus.NORMAL
}

data class ScannedBleDevice(
    val name: String,
    val address: String,
    val rssiDbm: Int,
    val estimatedMeters: Double,
    val lastSeenMs: Long
)

enum class BleProximityZone(val labelZh: String) {
    IDLE("未开启扫描"),
    NO_HARDWARE("无可用蓝牙硬件"),
    PERMISSION_REQUIRED("需要蓝牙权限"),
    BLUETOOTH_OFF("系统蓝牙未开启"),
    SEARCHING("正在搜寻车辆信标"),
    OUT_OF_RANGE("已超出近场范围"),
    WELCOME_ZONE("迎宾唤醒区"),
    UNLOCK_ZONE("近场自动解锁区")
}

data class BleScannerState(
    val hardwareAvailable: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val permissionGranted: Boolean = false,
    val scanning: Boolean = false,
    val zone: BleProximityZone = BleProximityZone.IDLE,
    val boundDeviceRssi: Int? = null,
    val boundDeviceMeters: Double? = null,
    val discoveredDevices: List<ScannedBleDevice> = emptyList(),
    val statusMessage: String = "等待蓝牙权限与连接状态检查"
)
