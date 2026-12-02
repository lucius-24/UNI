package com.example.viewmodel

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ble.BleProximityManager
import com.example.model.BleScannerState
import com.example.model.DiagnosticItem
import com.example.model.DiagnosticStatus
import com.example.model.DriveMode
import com.example.model.OfficialCarPaint
import com.example.model.ScannedBleDevice
import com.example.model.TireStatus
import com.example.model.UnlockActionType
import com.example.model.UnlockLog
import com.example.model.VehicleState
import com.example.widget.VehicleWidgetPrefs
import com.example.widget.VehicleWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class GarageViewModel(
    private val appContext: Context
) : ViewModel() {

    private val _vehicleState = MutableStateFlow(loadInitialVehicleState())
    val vehicleState: StateFlow<VehicleState> = _vehicleState.asStateFlow()

    private val _unlockLogs = MutableStateFlow<List<UnlockLog>>(emptyList())
    val unlockLogs: StateFlow<List<UnlockLog>> = _unlockLogs.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _findCarFlashActive = MutableStateFlow(false)
    val findCarFlashActive: StateFlow<Boolean> = _findCarFlashActive.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _diagnosticScanning = MutableStateFlow(false)
    val diagnosticScanning: StateFlow<Boolean> = _diagnosticScanning.asStateFlow()

    private val _diagnosticProgress = MutableStateFlow(0f)
    val diagnosticProgress: StateFlow<Float> = _diagnosticProgress.asStateFlow()

    val tireStatuses: List<TireStatus> = listOf(
        TireStatus("左前", 2.7f, 31),
        TireStatus("右前", 2.6f, 32),
        TireStatus("左后", 2.6f, 30),
        TireStatus("右后", 2.7f, 30)
    )

    private val _diagnosticItems = MutableStateFlow(buildDiagnosticItems(_vehicleState.value))
    val diagnosticItems: StateFlow<List<DiagnosticItem>> = _diagnosticItems.asStateFlow()

    private val _widgetPinnedOnDesktop = MutableStateFlow(checkWidgetPinned())
    val widgetPinnedOnDesktop: StateFlow<Boolean> = _widgetPinnedOnDesktop.asStateFlow()

    val bleManager: BleProximityManager = BleProximityManager(
        context = appContext,
        onAutoUnlockTriggered = { rssi, deviceName ->
            val summary = "蓝牙近场自动解锁 · $deviceName ($rssi dBm)"
            updateVehicle { it.copy(locked = false) }
            appendLog(UnlockActionType.BLE_AUTO_UNLOCK, summary, rssi)
            showFeedback(summary)
        },
        onAutoLockTriggered = { rssi, deviceName ->
            val summary = "离车蓝牙自动落锁 · $deviceName ($rssi dBm)"
            updateVehicle { it.copy(locked = true) }
            appendLog(UnlockActionType.BLE_AUTO_LOCK, summary, rssi)
            showFeedback(summary)
        }
    )

    val bleState: StateFlow<BleScannerState> = bleManager.state

    init {
        syncSideEffects(_vehicleState.value)
        bleManager.refreshEnvironmentStatus()
    }

    private fun loadInitialVehicleState(): VehicleState {
        val snap = VehicleWidgetPrefs.read(appContext)
        return VehicleState(
            plateNumber = snap.plateNumber,
            paintColorId = snap.paintColorId,
            locked = snap.locked,
            climateOn = snap.climateOn,
            targetTempC = snap.targetTempC.toLong(),
            cabinTempC = if (snap.climateOn) snap.targetTempC.toLong() else 24L,
            trunkOpen = snap.trunkOpen,
            evBatteryPercent = snap.evBatteryPercent.toLong(),
            evRangeKm = snap.evRangeKm.toLong(),
            totalRangeKm = snap.totalRangeKm.toLong()
        )
    }

    private fun checkWidgetPinned(): Boolean {
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(
            ComponentName(appContext, VehicleWidgetProvider::class.java)
        )
        return ids.isNotEmpty()
    }

    fun refreshWidgetPinnedState() {
        _widgetPinnedOnDesktop.value = checkWidgetPinned()
    }

    fun syncFromWidgetPrefs() {
        val snap = VehicleWidgetPrefs.read(appContext)
        _vehicleState.update { current ->
            current.copy(
                plateNumber = snap.plateNumber,
                paintColorId = snap.paintColorId,
                locked = snap.locked,
                climateOn = snap.climateOn,
                targetTempC = snap.targetTempC.toLong(),
                trunkOpen = snap.trunkOpen
            )
        }
        refreshWidgetPinnedState()
    }

    private fun updateVehicle(transform: (VehicleState) -> VehicleState) {
        _vehicleState.update(transform)
        syncSideEffects(_vehicleState.value)
    }

    private fun syncSideEffects(vehicle: VehicleState) {
        bleManager.updateVehicleConfig(
            boundDeviceAddress = vehicle.boundBleDeviceAddress,
            boundDeviceName = vehicle.boundBleDeviceName,
            autoUnlock = vehicle.bleAutoUnlockEnabled,
            autoLock = vehicle.bleAutoLockEnabled,
            rssiThreshold = vehicle.bleUnlockRssiThreshold.toInt(),
            vehicleLocked = vehicle.locked
        )
        VehicleWidgetPrefs.syncFromVehicleState(appContext, vehicle)
        VehicleWidgetProvider.updateAllWidgets(appContext)
    }

    private fun appendLog(actionType: UnlockActionType, summary: String, rssiDbm: Int = 0) {
        val entry = UnlockLog(
            id = UUID.randomUUID().toString(),
            actionType = actionType.name,
            summary = summary,
            rssiDbm = rssiDbm.toLong(),
            createdAtMs = System.currentTimeMillis()
        )
        _unlockLogs.update { (listOf(entry) + it).take(20) }
    }

    fun consumeFeedback() {
        _feedbackMessage.value = null
    }

    private fun showFeedback(msg: String) {
        _feedbackMessage.value = msg
    }

    // --- Remote Vehicle Control Commands ---

    fun updatePlateNumber(rawPlate: String) {
        val cleaned = rawPlate.trim().uppercase().take(12)
        if (cleaned.isEmpty()) {
            showFeedback("车牌号不能为空")
            return
        }
        updateVehicle { it.copy(plateNumber = cleaned) }
        showFeedback("车牌已更新为 $cleaned")
    }

    fun updatePaintColor(paint: OfficialCarPaint) {
        updateVehicle { it.copy(paintColorId = paint.id) }
        showFeedback("官方车漆已切换为 ${paint.labelZh}")
    }

    fun toggleLock() {
        val nextLocked = !_vehicleState.value.locked
        val summary = if (nextLocked) "已落锁" else "已解锁"
        val type = if (nextLocked) UnlockActionType.REMOTE_LOCK else UnlockActionType.REMOTE_UNLOCK
        updateVehicle { it.copy(locked = nextLocked) }
        appendLog(type, "远程$summary")
        showFeedback("车辆$summary")
    }

    fun toggleClimate() {
        val current = _vehicleState.value
        val nextClimate = !current.climateOn
        val nextCabin = if (nextClimate) current.targetTempC else 24L
        val summary = if (nextClimate) "空调已开启 · ${current.targetTempC}°C" else "空调已关闭"
        updateVehicle { it.copy(climateOn = nextClimate, cabinTempC = nextCabin) }
        appendLog(UnlockActionType.CLIMATE_TOGGLE, summary)
        showFeedback(summary)
    }

    fun updateTargetTemp(tempC: Int) {
        val clamped = tempC.coerceIn(16, 30).toLong()
        updateVehicle { it.copy(targetTempC = clamped, climateOn = true, cabinTempC = clamped) }
        showFeedback("空调目标温度 ${clamped}°C")
    }

    fun toggleTrunk() {
        val nextOpen = !_vehicleState.value.trunkOpen
        val summary = if (nextOpen) "电动尾门已开启" else "电动尾门已闭合"
        updateVehicle { it.copy(trunkOpen = nextOpen) }
        appendLog(UnlockActionType.TRUNK_TOGGLE, summary)
        showFeedback(summary)
    }

    fun toggleWindows() {
        val nextClosed = !_vehicleState.value.windowsClosed
        val msg = if (nextClosed) "车窗与天窗已关闭" else "透气模式已开启"
        updateVehicle { it.copy(windowsClosed = nextClosed, sunroofClosed = nextClosed) }
        showFeedback(msg)
    }

    fun toggleCharging() {
        val current = _vehicleState.value
        val nextCharging = !current.chargingActive
        val msg = if (nextCharging) "预约充电已开启（上限 ${current.chargeLimitPercent}%）" else "已停止充电"
        updateVehicle { it.copy(chargingActive = nextCharging) }
        showFeedback(msg)
    }

    fun setDriveMode(mode: DriveMode) {
        updateVehicle { it.copy(driveMode = mode.name) }
        showFeedback("驾驶模式：${mode.labelZh}")
    }

    fun triggerFindCar() {
        viewModelScope.launch {
            _findCarFlashActive.value = true
            appendLog(UnlockActionType.FIND_CAR, "已触发闪灯鸣笛寻车")
            showFeedback("双闪鸣笛寻车已响应")
            delay(2400L)
            _findCarFlashActive.value = false
        }
    }

    fun pinDesktopWidget() {
        val launched = VehicleWidgetProvider.requestPinWidget(appContext)
        if (launched) {
            showFeedback("请在系统弹窗中确认添加桌面小组件")
            viewModelScope.launch {
                delay(1500L)
                refreshWidgetPinnedState()
            }
        } else {
            showFeedback("请在桌面长按空白处 → 添加小组件 → 选择「UNI-K iDD 快捷控车」")
        }
    }

    // --- Vehicle Status Refresh & Diagnostic Scan ---

    fun refreshVehicleStatus() {
        if (_refreshing.value) return
        viewModelScope.launch {
            _refreshing.value = true
            delay(450L)
            val nowLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            updateVehicle { it.copy(lastSyncTimeLabel = nowLabel) }
            _diagnosticItems.value = buildDiagnosticItems(_vehicleState.value)
            bleManager.refreshEnvironmentStatus()
            _refreshing.value = false
            showFeedback("车况已同步（$nowLabel）")
        }
    }

    fun runDiagnosticScan() {
        if (_diagnosticScanning.value) return
        viewModelScope.launch {
            _diagnosticScanning.value = true
            _diagnosticProgress.value = 0f
            val steps = 10
            for (i in 1..steps) {
                delay(150L)
                _diagnosticProgress.value = i / steps.toFloat()
            }
            val items = buildDiagnosticItems(_vehicleState.value)
            _diagnosticItems.value = items
            val hasAlert = items.any { !it.healthy }
            val score = if (hasAlert) 96L else 98L
            updateVehicle { it.copy(healthScore = score) }
            appendLog(UnlockActionType.DIAGNOSTIC_SCAN, "全车 6 大系统体检完成 · ${score}分")
            _diagnosticScanning.value = false
            showFeedback(
                if (hasAlert) "全车体检完成：部分轮胎胎压偏高，建议关注" else "全车体检完成：状态极佳"
            )
        }
    }

    // --- BLE Proximity Controls ---

    fun onBlePermissionsUpdated() {
        bleManager.refreshEnvironmentStatus()
        if (bleManager.hasPermissions() && bleState.value.bluetoothEnabled) {
            bleManager.startScanning()
        }
    }

    fun toggleBleScanning() {
        if (bleState.value.scanning) {
            bleManager.stopScanning()
        } else {
            bleManager.startScanning()
        }
    }

    fun bindBleDevice(device: ScannedBleDevice) {
        updateVehicle {
            it.copy(
                boundBleDeviceName = device.name,
                boundBleDeviceAddress = device.address
            )
        }
        showFeedback("已绑定蓝牙信标：${device.name}")
    }

    fun unbindBleDevice() {
        updateVehicle { it.copy(boundBleDeviceName = "", boundBleDeviceAddress = "") }
        showFeedback("已解绑车辆蓝牙")
    }

    fun setBleAutoUnlock(enabled: Boolean) {
        updateVehicle { it.copy(bleAutoUnlockEnabled = enabled) }
    }

    fun setBleAutoLock(enabled: Boolean) {
        updateVehicle { it.copy(bleAutoLockEnabled = enabled) }
    }

    fun setBleWelcomeLight(enabled: Boolean) {
        updateVehicle { it.copy(bleWelcomeLightEnabled = enabled) }
    }

    fun setBleRssiThreshold(thresholdDbm: Int) {
        val clamped = thresholdDbm.coerceIn(-90, -40).toLong()
        updateVehicle { it.copy(bleUnlockRssiThreshold = clamped) }
    }

    override fun onCleared() {
        super.onCleared()
        bleManager.stopScanning()
    }

    private fun buildDiagnosticItems(vehicle: VehicleState): List<DiagnosticItem> {
        val highTires = tireStatuses.filter { it.isHigh }
        val lowTires = tireStatuses.filter { it.isLow }
        val tpmsStatus = when {
            lowTires.isNotEmpty() -> DiagnosticStatus.WARNING
            highTires.isNotEmpty() -> DiagnosticStatus.HIGH
            else -> DiagnosticStatus.NORMAL
        }
        val tpmsDetail = when {
            lowTires.isNotEmpty() -> {
                val labels = lowTires.joinToString("、") { it.positionLabel }
                "$labels 低于标准 2.3–2.8 bar"
            }
            highTires.isNotEmpty() -> {
                val labels = highTires.joinToString("、") { it.positionLabel }
                "$labels 高于标准 2.3–2.8 bar"
            }
            else -> "四轮胎压处于标准 2.3–2.8 bar 区间"
        }
        val voltageText = String.format(Locale.US, "%.1f", vehicle.battery12vVolts)

        return listOf(
            DiagnosticItem(
                name = "磷酸铁锂动力电池",
                detail = "30.74kWh · 健康度 SOH ${vehicle.batteryHealthPercent}%",
                status = DiagnosticStatus.NORMAL
            ),
            DiagnosticItem(
                name = "蓝鲸三离合电驱",
                detail = "油温与换挡响应正常",
                status = DiagnosticStatus.NORMAL
            ),
            DiagnosticItem(
                name = "NE1.5T 混动发动机",
                detail = "机油寿命 ${vehicle.oilLifePercent}% · 运行平稳",
                status = DiagnosticStatus.NORMAL
            ),
            DiagnosticItem(
                name = "四轮胎压监测",
                detail = tpmsDetail,
                status = tpmsStatus
            ),
            DiagnosticItem(
                name = "ESP 稳定与制动",
                detail = "ABS / EPB 自检通过",
                status = DiagnosticStatus.NORMAL
            ),
            DiagnosticItem(
                name = "12V 蓄电与蓝牙模块",
                detail = "电压 ${voltageText}V · BLE 就绪",
                status = DiagnosticStatus.NORMAL
            )
        )
    }
}
