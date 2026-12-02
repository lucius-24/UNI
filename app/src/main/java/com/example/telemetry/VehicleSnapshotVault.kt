package com.example.telemetry

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyStore
import javax.crypto.SecretKey
import org.json.JSONObject

internal data class VehicleSnapshot(
    val vehicleId: String,
    val base: Reading<TelemetryReport>,
    val energy: Reading<EnergyReport>,
    val soc: Reading<String> = Reading(),
    val socSource: SocSource? = null
)

internal class VehicleSnapshotVault(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "vehicle-readings-v1.bin"))
    private val aad = "unikidd-garage/vehicle-readings/v1".toByteArray(Charsets.UTF_8)

    fun load(): VehicleSnapshot? {
        val encrypted = try {
            file.openRead().use { input ->
                require(file.baseFile.length() in 1..32768)
                input.readBytes()
            }
        } catch (missing: FileNotFoundException) {
            if (file.baseFile.exists()) throw missing
            return null
        }
        val plain = VaultRecord.decrypt(sessionKey(), encrypted, aad)
        try {
            val record = JSONObject(plain.toString(Charsets.UTF_8))
            val vehicleId = record.getString("vehicle")
            require(vehicleId.isNotBlank() && vehicleId.length <= 256)
            val base = record.optJSONObject("base")?.let(TelemetryReport::fromCache)
            val miles = record.optString("range").removeSuffix(" km")
            val energy = if (miles.isBlank()) null else EnergyReport.parse(JSONObject().put("remainedPowerMile", miles))
                .takeIf { it.hasEnergyData() }
            val savedSoc = record.optJSONObject("reportedSoc")
            val soc = savedSoc?.let { saved ->
                val percent = EnergyReport.validatedSocPercent(saved.optString("percent"))
                snapshotReading(percent, saved.optLong("receivedAt"))
            } ?: Reading()
            val source = if (soc.value != null) {
                SocSource.entries.firstOrNull { it.name == savedSoc?.optString("source") } ?: SocSource.ENERGY
            } else null
            return VehicleSnapshot(
                vehicleId,
                snapshotReading(base, record.optLong("baseTime")),
                snapshotReading(energy, record.optLong("energyTime")),
                soc, source
            )
        } finally {
            plain.fill(0)
        }
    }

    fun save(snapshot: VehicleSnapshot) {
        val record = JSONObject().put("vehicle", snapshot.vehicleId)
        snapshot.base.value?.let {
            record.put("base", it.cacheFields()).put("baseTime", snapshot.base.receivedAt)
        }
        snapshot.energy.value?.pureElectricRange()?.takeUnless { it == "—" }?.let {
            record.put("range", it).put("energyTime", snapshot.energy.receivedAt)
        }
        snapshot.soc.value?.let {
            record.put("reportedSoc", JSONObject().put("percent", it).put("receivedAt", snapshot.soc.receivedAt)
                .put("source", snapshot.socSource?.name ?: SocSource.ENERGY.name))
        }
        val plain = record.toString().toByteArray(Charsets.UTF_8)
        val encrypted = try {
            VaultRecord.encrypt(sessionKey(), plain, aad)
        } finally {
            plain.fill(0)
        }
        val stream = file.startWrite()
        try {
            stream.write(encrypted)
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    fun clear() {
        file.delete()
        val base = file.baseFile
        check(!base.exists() && !File("$base.bak").exists() && !File("$base.new").exists())
    }

    private fun sessionKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey(AndroidCredentialVault.VEHICLE_SESSION_KEY, null) as? SecretKey
            ?: error("Vehicle session key unavailable")
    }

    private fun <T> snapshotReading(report: T?, time: Long): Reading<T> =
        if (report == null || time <= 0) Reading() else Reading(report, time, restored = true)
}
