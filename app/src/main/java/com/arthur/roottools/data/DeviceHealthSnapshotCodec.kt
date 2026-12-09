package com.arthur.roottools.data

import com.arthur.roottools.model.BoundedDeviceHealthSnapshot
import com.arthur.roottools.model.DeviceDurabilityMetrics
import com.arthur.roottools.model.UfsLifetimeEstimate
import org.json.JSONArray
import org.json.JSONObject

internal object DeviceHealthSnapshotCodec {
    fun encode(snapshot: BoundedDeviceHealthSnapshot): JSONObject = obj(
        "schemaVersion" to 1,
        "owner" to "roottools",
        "sourcePackage" to "com.arthur.roottools",
        "observedAtMs" to snapshot.observedAtMs,
        "elapsedRealtimeMs" to snapshot.elapsedRealtimeMs,
        "bootId" to snapshot.metrics.bootId,
        "sampleDurationMs" to snapshot.sampleDurationMs,
        "maxAgeMs" to BoundedDeviceHealthSnapshot.MAX_AGE_MS,
        "status" to snapshot.status,
        "reason" to snapshot.reason,
        "metrics" to metrics(snapshot.metrics),
    )

    fun metrics(metrics: DeviceDurabilityMetrics): JSONObject {
        val data = metrics.storage.primary
        val blocks = metrics.storage.blockDevices
        val readBytes = blocks.map { multiply(it.sectorsRead, 512) }
        val writtenBytes = blocks.map { multiply(it.sectorsWritten, 512) }
        val devices = JSONArray()
        blocks.forEachIndexed { index, block ->
            devices.put(obj("name" to block.name, "readBytes" to readBytes[index], "writtenBytes" to writtenBytes[index]))
        }
        return obj(
            "storage" to obj(
                "data" to data?.let { obj("totalBytes" to multiply(it.totalKb, 1024),
                    "usedBytes" to multiply(it.usedKb, 1024), "availableBytes" to multiply(it.availableKb, 1024)) },
                "io" to obj("scope" to "current_boot", "sectorBytes" to 512, "devices" to devices,
                    "readBytes" to sum(readBytes), "writtenBytes" to sum(writtenBytes)),
            ),
            "ufs" to obj("preEolCode" to metrics.ufs.preEolCode, "preEolStatus" to metrics.ufs.preEolStatus,
                "lifeA" to life(metrics.ufs.lifeA), "lifeB" to life(metrics.ufs.lifeB)),
            "battery" to metrics.battery.let { obj(
                "cycleCount" to it.cycleCount, "chargeFullMicroAh" to it.chargeFullMicroAh,
                "chargeFullDesignMicroAh" to it.chargeFullDesignMicroAh, "estimatedCapacityPercent" to it.estimatedCapacityPercent,
                "levelPercent" to it.levelPercent, "temperatureC" to it.temperatureC, "status" to it.status,
            ) },
            "power" to obj("usbInputWatts" to metrics.power.usbInputWatts,
                "batterySignedWatts" to metrics.power.batterySignedWatts,
                "scope" to "instantaneous", "batterySignConvention" to "device_dependent"),
            "thermal" to obj("status" to metrics.thermal.status, "apC" to metrics.thermal.apC,
                "skinC" to metrics.thermal.skinC, "batteryC" to metrics.thermal.batteryC,
                "source" to "thermalservice", "sensorTimestampVerified" to false),
        )
    }

    private fun life(value: UfsLifetimeEstimate) = obj("code" to value.code,
        "consumedMinPercent" to value.consumedMinPercent, "consumedMaxPercent" to value.consumedMaxPercent, "state" to value.state)
    private fun obj(vararg pairs: Pair<String, Any?>) = JSONObject().apply {
        pairs.forEach { (key, value) -> put(key, value ?: JSONObject.NULL) }
    }
    private fun multiply(value: Long, factor: Long): Long? = try {
        if (value < 0) null else Math.multiplyExact(value, factor)
    } catch (_: ArithmeticException) { null }
    private fun sum(values: List<Long?>): Long? {
        if (values.isEmpty() || values.any { it == null }) return null
        return try { values.fold(0L) { acc, value -> Math.addExact(acc, value!!) } }
        catch (_: ArithmeticException) { null }
    }
}
