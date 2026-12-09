package com.arthur.roottools.model

/** JEDEC's coarse estimate of consumed endurance. It is not a remaining-life prediction. */
data class UfsLifetimeEstimate(
    val code: Int? = null,
    val consumedMinPercent: Int? = null,
    val consumedMaxPercent: Int? = null,
    val state: String = "unknown",
) {
    companion object {
        fun fromCode(code: Int?): UfsLifetimeEstimate = when (code) {
            in 1..10 -> UfsLifetimeEstimate(code, (code!! - 1) * 10, code * 10, "estimated_bucket")
            11 -> UfsLifetimeEstimate(code, 100, null, "exceeded")
            else -> UfsLifetimeEstimate(code)
        }
    }
}

data class UfsDurability(
    val preEolCode: Int? = null,
    val lifeA: UfsLifetimeEstimate = UfsLifetimeEstimate(),
    val lifeB: UfsLifetimeEstimate = UfsLifetimeEstimate(),
) {
    val preEolStatus: String get() = when (preEolCode) {
        1 -> "normal"
        2 -> "warning"
        3 -> "urgent"
        else -> "unknown"
    }
}

data class BatteryDurability(
    val cycleCount: Long? = null,
    val chargeFullMicroAh: Long? = null,
    val chargeFullDesignMicroAh: Long? = null,
    val estimatedCapacityPercent: Double? = null,
    val levelPercent: Int? = null,
    val temperatureC: Double? = null,
    val status: String? = null,
)

data class PowerObservation(
    val usbInputWatts: Double? = null,
    val batterySignedWatts: Double? = null,
)

data class DurabilityThermal(
    val status: Int? = null,
    val apC: Float? = null,
    val skinC: Float? = null,
    val batteryC: Float? = null,
)

data class DeviceDurabilityMetrics(
    val bootId: String? = null,
    val storage: StorageSnapshot = StorageSnapshot(),
    val ufs: UfsDurability = UfsDurability(),
    val battery: BatteryDurability = BatteryDurability(),
    val power: PowerObservation = PowerObservation(),
    val thermal: DurabilityThermal = DurabilityThermal(),
) {
    // Partial means some sections could not be measured; never turn absent readings into healthy 0.
    val status: String get() {
        val groups = listOf(
            storage.primary != null,
            storage.blockDevices.isNotEmpty(),
            ufs.lifeA.state != "unknown" || ufs.lifeB.state != "unknown",
            battery.levelPercent != null || battery.cycleCount != null,
            power.usbInputWatts != null || power.batterySignedWatts != null,
            thermal.status != null || thermal.apC != null || thermal.batteryC != null,
        )
        return when {
            groups.all { it } -> "available"
            groups.any { it } -> "partial"
            else -> "unavailable"
        }
    }
}

data class BoundedDeviceHealthSnapshot(
    val observedAtMs: Long,
    val elapsedRealtimeMs: Long,
    val sampleDurationMs: Long,
    val metrics: DeviceDurabilityMetrics = DeviceDurabilityMetrics(),
    val reason: String? = null,
) {
    val status: String get() = if (reason != null) "unavailable" else metrics.status
    companion object {
        const val MAX_AGE_MS = 5_000L
    }
}
