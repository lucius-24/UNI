package com.example.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.BleProximityZone
import com.example.model.BleScannerState
import com.example.model.ScannedBleDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.pow

class BleProximityManager(
    private val context: Context,
    private val onAutoUnlockTriggered: (rssiDbm: Int, deviceName: String) -> Unit,
    private val onAutoLockTriggered: (rssiDbm: Int, deviceName: String) -> Unit
) {
    private val bluetoothManager: BluetoothManager? =
        context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _state = MutableStateFlow(BleScannerState())
    val state: StateFlow<BleScannerState> = _state.asStateFlow()

    private val discoveredMap = ConcurrentHashMap<String, ScannedBleDevice>()
    private var activeCallback: ScanCallback? = null

    @Volatile
    private var boundAddress: String = ""

    @Volatile
    private var boundName: String = ""

    @Volatile
    private var autoUnlockEnabled: Boolean = true

    @Volatile
    private var autoLockEnabled: Boolean = true

    @Volatile
    private var unlockRssiThreshold: Int = -62

    @Volatile
    private var currentlyLocked: Boolean = true

    private var smoothedBoundRssi: Double? = null
    private var lastTriggerMs: Long = 0L

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun hasPermissions(): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun updateVehicleConfig(
        boundDeviceAddress: String,
        boundDeviceName: String,
        autoUnlock: Boolean,
        autoLock: Boolean,
        rssiThreshold: Int,
        vehicleLocked: Boolean
    ) {
        if (this.boundAddress != boundDeviceAddress) {
            smoothedBoundRssi = null
        }
        this.boundAddress = boundDeviceAddress
        this.boundName = boundDeviceName
        this.autoUnlockEnabled = autoUnlock
        this.autoLockEnabled = autoLock
        this.unlockRssiThreshold = rssiThreshold
        this.currentlyLocked = vehicleLocked
    }

    fun refreshEnvironmentStatus() {
        val adapter = bluetoothAdapter
        val hasHardware = adapter != null &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
        val granted = hasPermissions()
        val enabled = try {
            adapter?.isEnabled == true
        } catch (_: SecurityException) {
            false
        }

        val zone = when {
            !hasHardware -> BleProximityZone.NO_HARDWARE
            !granted -> BleProximityZone.PERMISSION_REQUIRED
            !enabled -> BleProximityZone.BLUETOOTH_OFF
            _state.value.scanning -> _state.value.zone
            else -> BleProximityZone.IDLE
        }

        val msg = when (zone) {
            BleProximityZone.NO_HARDWARE -> "当前设备无低功耗蓝牙(BLE)硬件，近场扫描需在支持BLE的手机上运行"
            BleProximityZone.PERMISSION_REQUIRED -> "请授予附近蓝牙设备权限以开启 UNI-K iDD 近场无感解锁"
            BleProximityZone.BLUETOOTH_OFF -> "请开启手机系统蓝牙以连接车辆 BLE 钥匙信标"
            BleProximityZone.IDLE -> if (boundAddress.isNotEmpty()) {
                "已绑定车辆信标 $boundName，点击开启近场监测"
            } else {
                "点击开始扫描以发现并绑定车辆蓝牙模块"
            }
            else -> _state.value.statusMessage
        }

        _state.update {
            it.copy(
                hardwareAvailable = hasHardware,
                bluetoothEnabled = enabled,
                permissionGranted = granted,
                zone = zone,
                statusMessage = msg
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startScanning() {
        refreshEnvironmentStatus()
        val current = _state.value
        if (!current.hardwareAvailable || !current.permissionGranted || !current.bluetoothEnabled) {
            return
        }
        if (activeCallback != null) return

        val scanner = try {
            bluetoothAdapter?.bluetoothLeScanner
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing BLE scan permission", e)
            null
        }
        if (scanner == null) {
            _state.update {
                it.copy(
                    scanning = false,
                    zone = BleProximityZone.BLUETOOTH_OFF,
                    statusMessage = "无法获取 BLE 扫描器，请确认系统蓝牙已开启"
                )
            }
            return
        }

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                handleScanResult(result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { handleScanResult(it) }
            }

            override fun onScanFailed(errorCode: Int) {
                Log.e(TAG, "BLE scan failed with code=$errorCode")
                activeCallback = null
                _state.update {
                    it.copy(
                        scanning = false,
                        zone = BleProximityZone.IDLE,
                        statusMessage = "BLE 扫描异常 (错误码 $errorCode)，请重试"
                    )
                }
            }
        }

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        try {
            scanner.startScan(null, settings, callback)
            activeCallback = callback
            _state.update {
                it.copy(
                    scanning = true,
                    zone = BleProximityZone.SEARCHING,
                    statusMessage = if (boundAddress.isNotEmpty()) {
                        "正在低功耗监听车辆蓝牙信标 ($boundName)…"
                    } else {
                        "正在扫描附近 BLE 蓝牙设备，请选择绑定您的车辆模块"
                    }
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "BLE startScan security exception", e)
            refreshEnvironmentStatus()
        } catch (e: Exception) {
            Log.e(TAG, "BLE startScan failed", e)
            _state.update {
                it.copy(
                    scanning = false,
                    statusMessage = "启动蓝牙扫描失败：${e.localizedMessage ?: "未知错误"}"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScanning() {
        val cb = activeCallback ?: return
        activeCallback = null
        try {
            if (hasPermissions()) {
                bluetoothAdapter?.bluetoothLeScanner?.stopScan(cb)
            }
        } catch (e: Exception) {
            Log.w(TAG, "BLE stopScan failed: ${e.message}")
        }
        _state.update {
            it.copy(
                scanning = false,
                zone = BleProximityZone.IDLE,
                statusMessage = "蓝牙近场扫描已暂停"
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleScanResult(result: ScanResult) {
        val device = result.device ?: return
        val address = device.address ?: return
        val rssi = result.rssi
        val now = System.currentTimeMillis()
        val rawName = try {
            result.scanRecord?.deviceName ?: device.name
        } catch (_: SecurityException) {
            null
        }
        val displayName = rawName?.takeIf { it.isNotBlank() } ?: "BLE 设备 (${address.takeLast(5)})"
        val meters = estimateDistanceMeters(rssi)

        discoveredMap[address] = ScannedBleDevice(
            name = displayName,
            address = address,
            rssiDbm = rssi,
            estimatedMeters = meters,
            lastSeenMs = now
        )

        // Evict stale entries older than 15s
        val cutoff = now - 15_000L
        discoveredMap.entries.removeIf { it.value.lastSeenMs < cutoff }

        val sortedDevices = discoveredMap.values
            .sortedByDescending { it.rssiDbm }
            .take(12)

        if (boundAddress.isNotEmpty() && address.equals(boundAddress, ignoreCase = true)) {
            val prev = smoothedBoundRssi
            val ema = if (prev == null) rssi.toDouble() else (prev * 0.65 + rssi * 0.35)
            smoothedBoundRssi = ema
            val emaInt = ema.toInt()
            val emaMeters = estimateDistanceMeters(emaInt)

            val welcomeThreshold = unlockRssiThreshold - 10
            val walkAwayThreshold = unlockRssiThreshold - 16

            val zone = when {
                emaInt >= unlockRssiThreshold -> BleProximityZone.UNLOCK_ZONE
                emaInt >= welcomeThreshold -> BleProximityZone.WELCOME_ZONE
                else -> BleProximityZone.OUT_OF_RANGE
            }

            val zoneMsg = when (zone) {
                BleProximityZone.UNLOCK_ZONE -> "已进入近场自动解锁区 (${String.format("%.1f", emaMeters)}m · $emaInt dBm)"
                BleProximityZone.WELCOME_ZONE -> "已进入迎宾唤醒区 (${String.format("%.1f", emaMeters)}m · $emaInt dBm)"
                else -> "车辆蓝牙在远处 (${String.format("%.1f", emaMeters)}m · $emaInt dBm)"
            }

            // Evaluate auto-unlock / walk-away auto-lock with cooldown
            if (now - lastTriggerMs >= TRIGGER_COOLDOWN_MS) {
                if (autoUnlockEnabled && currentlyLocked && emaInt >= unlockRssiThreshold) {
                    lastTriggerMs = now
                    currentlyLocked = false
                    onAutoUnlockTriggered(emaInt, boundName.ifEmpty { displayName })
                } else if (autoLockEnabled && !currentlyLocked && emaInt <= walkAwayThreshold) {
                    lastTriggerMs = now
                    currentlyLocked = true
                    onAutoLockTriggered(emaInt, boundName.ifEmpty { displayName })
                }
            }

            _state.update {
                it.copy(
                    zone = zone,
                    boundDeviceRssi = emaInt,
                    boundDeviceMeters = emaMeters,
                    discoveredDevices = sortedDevices,
                    statusMessage = zoneMsg
                )
            }
        } else {
            _state.update {
                it.copy(discoveredDevices = sortedDevices)
            }
        }
    }

    companion object {
        private const val TAG = "BleProximityManager"
        private const val TX_POWER_1M = -59.0
        private const val PATH_LOSS_EXPONENT = 2.2
        private const val TRIGGER_COOLDOWN_MS = 12_000L

        fun estimateDistanceMeters(rssiDbm: Int): Double {
            if (rssiDbm >= 0) return 0.1
            val exponent = (TX_POWER_1M - rssiDbm) / (10.0 * PATH_LOSS_EXPONENT)
            return 10.0.pow(exponent).coerceIn(0.2, 30.0)
        }
    }
}
