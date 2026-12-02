package com.example.telemetry

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.widget.LiveWidgetPrefs
import com.example.widget.VehicleWidgetProvider
import com.example.widget.widgetSnapshot
import java.net.SocketTimeoutException
import java.util.function.BooleanSupplier
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class Reading<T>(
    val value: T? = null,
    val receivedAt: Long = 0,
    val problem: String? = null,
    val restored: Boolean = false
) {
    internal fun merge(result: ReadOnlyApi.SourceResult<T>?): Reading<T> = when {
        result == null -> copy(problem = "本次未读取")
        result.failure() != null -> copy(problem = problemText(result.failure()))
        else -> Reading(result.report(), result.receivedAt())
    }
}

enum class SocSource { ENERGY, MQTT, TLV }

data class VehicleDataState(
    val busy: Boolean = true,
    val restoring: Boolean = true,
    val connected: Boolean = false,
    val saved: Boolean = false,
    val desktopReadings: Boolean = false,
    val canRenew: Boolean = false,
    val paused: Boolean = false,
    val vehicleCount: Int = 0,
    val selected: Int = -1,
    val base: Reading<TelemetryReport> = Reading(),
    val energy: Reading<EnergyReport> = Reading(),
    val soc: Reading<String> = Reading(),
    val socSource: SocSource? = null,
    val notice: String? = null
)

class VehicleDataViewModel(application: Application) : AndroidViewModel(application) {
    private val mutableState = MutableStateFlow(VehicleDataState())
    val state = mutableState.asStateFlow()
    private val transport = ReadOnlyApi.PlatformTransport()
    private val api = ReadOnlyApi(transport)
    private val vault = AndroidCredentialVault.get(application)
    private val snapshotVault = VehicleSnapshotVault(application)
    private val gate = RequestGate()
    private var credentials: Credentials? = null
    private var vehicles = emptyList<ReadOnlyApi.Vehicle>()
    private var snapshotVehicleId: String? = null
    @Volatile private var closed = false
    private val active = BooleanSupplier { !closed }

    init {
        execute(initial = true) {
            val saved = try {
                withContext(Dispatchers.IO) { vault.load(vault.ticket(), active) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                setDesktopReadings(false)
                throw error
            }
            if (saved == null) {
                setDesktopReadings(false)
                withContext(Dispatchers.IO) { snapshotVault.clear() }
            }
            else {
                credentials = saved
                val snapshot = try {
                    withContext(Dispatchers.IO) { snapshotVault.load() }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    update { it.copy(notice = "上次车况无法恢复，登录状态已恢复") }
                    null
                }
                snapshotVehicleId = snapshot?.vehicleId
                update {
                    it.copy(
                        connected = true, saved = true, canRenew = saved.canRefresh(),
                        desktopReadings = LiveWidgetPrefs.enabled(getApplication()),
                        base = snapshot?.base ?: Reading(),
                        energy = snapshot?.energy ?: Reading(),
                        soc = snapshot?.soc ?: Reading(),
                        socSource = snapshot?.socSource
                    )
                }
                publishDesktopReadings()
            }
        }
    }

    fun sendCode(phone: String) {
        if (credentials != null) return
        execute(network = true) {
            withContext(Dispatchers.IO) {
                requireAttempt(ReadOnlyPolicy.Operation.SMS)
                api.sendCode(phone, active)
            }
            update { it.copy(notice = "验证码已发送") }
        }
    }

    fun connect(phone: String, code: String) {
        if (credentials != null) return
        execute(network = true) {
            val session = withContext(Dispatchers.IO) {
                requireAttempt(ReadOnlyPolicy.Operation.LOGIN)
                api.loginCredentials(phone, code, active)
            }
            acceptSession(session, "已授权，点「刷新车况」开始读取")
        }
    }

    fun renew() {
        val old = credentials?.takeIf { it.canRefresh() } ?: return
        execute(network = true) {
            val session = withContext(Dispatchers.IO) {
                requireAttempt(ReadOnlyPolicy.Operation.REFRESH)
                api.refresh(old, active)
            }
            acceptSession(session, "已续期，点「刷新车况」读取")
        }
    }

    private suspend fun acceptSession(session: Credentials, message: String) {
        val saved = withContext(Dispatchers.IO) {
            try {
                vault.save(session, vault.beginWrite(), active)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                false
            }
        }
        credentials = session
        if (!saved) setDesktopReadings(false)
        update {
            it.copy(
                connected = true, saved = saved, canRenew = session.canRefresh(),
                notice = if (saved) message else "已授权。加密保存失败，本次会话仅在当前进程有效"
            )
        }
    }

    fun refresh() {
        val currentSession = credentials ?: return
        execute(network = true) {
            val session = if (!currentSession.expired(System.currentTimeMillis())) currentSession else {
                if (!currentSession.canRefresh()) {
                    update { it.copy(notice = "会话已过期，请重新授权。上次车况仍可查看。") }
                    return@execute
                }
                val renewed = withContext(Dispatchers.IO) {
                    requireAttempt(ReadOnlyPolicy.Operation.REFRESH)
                    api.refresh(currentSession, active)
                }
                acceptSession(renewed, "会话已续期")
                renewed
            }
            val previous = mutableState.value
            val cached = vehicles
            val result = withContext(Dispatchers.IO) {
                if (cached.isEmpty()) requireAttempt(ReadOnlyPolicy.Operation.CARS)
                api.readOverview(
                    session.access, cached, previous.selected, snapshotVehicleId, active,
                    { requireAttempt(ReadOnlyPolicy.Operation.CAR_DATA) },
                    { requireAttempt(ReadOnlyPolicy.Operation.ENERGY_DATA) }
                )
            }
            vehicles = result.vehicles()
            val base = result.base()
            val energy = result.energy()
            val limited = base?.rateLimited() == true || energy?.rateLimited() == true
            if (limited) gate.pause()
            if (result.selected() < 0) {
                snapshotVehicleId = null
                val cleared = persistSnapshot(null, Reading(), Reading())
                update {
                    it.copy(vehicleCount = vehicles.size, selected = -1, base = Reading(), energy = Reading(),
                        soc = Reading(), socSource = null,
                        notice = if (cleared) "请选择要读取的车辆" else "请选择车辆。本机缓存清理未完成")
                }
                publishDesktopReadings()
                return@execute
            }
            val vehicle = vehicles[result.selected()]
            val vehicleId = vehicle.vehicleId()
            val sameVehicle = vehicleId == snapshotVehicleId
            val newBase = (if (sameVehicle) previous.base else Reading()).merge(base)
            val priorEnergy = if (sameVehicle) previous.energy else Reading()
            val newEnergy = if (energy?.report()?.pureElectricRange() == "—") {
                priorEnergy.copy(problem = "本次未返回纯电续航")
            } else priorEnergy.merge(energy)
            val previousSoc = if (sameVehicle) previous.soc else Reading()
            val reportedSoc = energy?.report()?.reportedSocPercent()
            val socResult = when {
                reportedSoc != null -> Reading(reportedSoc, energy.receivedAt()) to SocSource.ENERGY
                !limited && energy?.report() != null -> lookupVehicleSoc(session, vehicle, previousSoc)
                else -> previousSoc.copy(problem = "本次未更新") to null
            }
            val newSoc = socResult.first
            val source = socResult.second ?: previous.socSource.takeIf { sameVehicle }
            val persisted = persistSnapshot(vehicleId, newBase, newEnergy, newSoc, source)
            snapshotVehicleId = vehicleId
            update {
                it.copy(
                    vehicleCount = vehicles.size, selected = result.selected(), paused = gate.paused(),
                    base = newBase, energy = newEnergy,
                    soc = newSoc, socSource = source,
                    notice = when {
                        gate.paused() -> "服务端已限流，本进程暂停联网。请勿连续重试"
                        !persisted -> "本次读数未能保存在本机"
                        !it.saved -> "当前会话仅在本进程有效"
                        else -> null
                    }
                )
            }
            publishDesktopReadings()
        }
    }

    private suspend fun lookupVehicleSoc(
        session: Credentials,
        vehicle: ReadOnlyApi.Vehicle,
        previous: Reading<String>
    ): Pair<Reading<String>, SocSource?> = withContext(Dispatchers.IO) {
        try {
            val protocol = vehicle.cachedProtocol() ?: run {
                requireAttempt(ReadOnlyPolicy.Operation.VEHICLE_PROTOCOL)
                api.readVehicleProtocol(session.access, vehicle, active)
            }
            when (protocol) {
                ReadOnlyApi.Protocol.TLV -> {
                    requireAttempt(ReadOnlyPolicy.Operation.TLV_CONDITION)
                    val percent = api.readTlvSoc(session.access, vehicle, active)
                    if (percent != null) Reading(percent, System.currentTimeMillis()) to SocSource.TLV
                    else previous.copy(problem = "引力域 TLV 车况未返回有效 SOC") to null
                }
                ReadOnlyApi.Protocol.UNKNOWN -> previous.copy(problem = "车辆协议未识别") to null
                ReadOnlyApi.Protocol.MQTT -> {
                    if (!vehicle.hasVin()) return@withContext previous.copy(problem = "车辆列表缺少可核对的 VIN") to null
                    requireAttempt(ReadOnlyPolicy.Operation.MQTT_CONDITION)
                    val percent = api.readMqttSoc(session.access, vehicle, active)
                    if (percent != null) Reading(percent, System.currentTimeMillis()) to SocSource.MQTT
                    else previous.copy(problem = "MQTT 车况未返回有效 SOC") to null
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (error is ReadOnlyApi.ApiFailure && error.rateLimited) gate.pause()
            previous.copy(problem = problemText(error)) to null
        }
    }

    fun selectVehicle(index: Int) {
        if (mutableState.value.busy || index !in vehicles.indices) return
        if (mutableState.value.selected == index) return
        execute {
            val vehicleId = vehicles[index].vehicleId()
            val persisted = persistSnapshot(vehicleId, Reading(), Reading())
            snapshotVehicleId = vehicleId
            update {
                it.copy(selected = index, base = Reading(), energy = Reading(),
                    soc = Reading(), socSource = null,
                    notice = if (persisted) null else "本机车辆选择未能保存")
            }
            publishDesktopReadings()
        }
    }

    private suspend fun persistSnapshot(
        vehicleId: String?,
        base: Reading<TelemetryReport>,
        energy: Reading<EnergyReport>,
        soc: Reading<String> = Reading(),
        source: SocSource? = null
    ): Boolean {
        if (!mutableState.value.saved) return true
        return withContext(Dispatchers.IO) {
            try {
                if (vehicleId == null) snapshotVault.clear()
                else snapshotVault.save(VehicleSnapshot(vehicleId, base, energy, soc, source))
                true
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                false
            }
        }
    }

    fun setDesktopReadings(enabled: Boolean) {
        if (enabled && !mutableState.value.saved) return
        val context = getApplication<Application>()
        LiveWidgetPrefs.setEnabled(context, enabled)
        update { it.copy(desktopReadings = enabled) }
        if (enabled) publishDesktopReadings() else VehicleWidgetProvider.updateAllWidgets(context)
    }

    private fun publishDesktopReadings() {
        val current = mutableState.value
        if (!current.desktopReadings) return
        val context = getApplication<Application>()
        LiveWidgetPrefs.write(context, current.widgetSnapshot())
        VehicleWidgetProvider.updateAllWidgets(context)
    }

    fun disconnect() = execute {
        credentials = null
        vehicles = emptyList()
        snapshotVehicleId = null
        setDesktopReadings(false)
        update {
            it.copy(
                connected = false, saved = false, canRenew = false, vehicleCount = 0, selected = -1,
                base = Reading(), energy = Reading(), soc = Reading(), socSource = null
            )
        }
        withContext(Dispatchers.IO) {
            try {
                try {
                    vault.revoke()
                } finally {
                    vault.purge(vault.ticket())
                }
            } finally {
                snapshotVault.clear()
            }
        }
        update { it.copy(notice = "已清除本机车况会话") }
    }

    private fun execute(initial: Boolean = false, network: Boolean = false, block: suspend () -> Unit) {
        val current = mutableState.value
        if (current.busy && !initial || network && gate.paused()) return
        update { it.copy(busy = true, notice = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error is ReadOnlyApi.ApiFailure && error.rateLimited) gate.pause()
                val message = if (initial) "本机保存的会话无法恢复，请重新授权" else problemText(error)
                update { it.copy(notice = message, paused = gate.paused()) }
            } finally {
                update { it.copy(busy = false, restoring = false) }
            }
        }
    }

    private fun requireAttempt(operation: ReadOnlyPolicy.Operation) {
        gate.require(operation, SystemClock.elapsedRealtime())
    }

    private inline fun update(change: (VehicleDataState) -> VehicleDataState) {
        mutableState.value = change(mutableState.value)
    }

    override fun onCleared() {
        closed = true
        transport.cancel()
        super.onCleared()
    }
}

private fun problemText(error: Exception): String = when (error) {
    is ReadOnlyApi.ApiFailure -> when {
        error.rateLimited -> "服务端已限流，本进程暂停联网"
        error.status == 401 || error.status == 403 -> "授权未通过，请检查会话或尝试续期"
        else -> "读取未通过（${error.operation} · HTTP ${error.status} · ${error.code}）"
    }
    is RequestGate.Cooldown -> if (error.seconds < 0) "读取已暂停" else "请等待约 ${error.seconds} 秒再试"
    is SSLException -> "安全连接校验未通过"
    is SocketTimeoutException -> "网络超时，请稍后手动重试"
    else -> "操作未完成，请检查网络或本机存储后重试"
}
