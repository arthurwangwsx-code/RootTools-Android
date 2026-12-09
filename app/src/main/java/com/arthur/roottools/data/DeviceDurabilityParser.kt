package com.arthur.roottools.data

import com.arthur.roottools.model.BatteryDurability
import com.arthur.roottools.model.DeviceDurabilityMetrics
import com.arthur.roottools.model.DurabilityThermal
import com.arthur.roottools.model.PowerObservation
import com.arthur.roottools.model.StorageSnapshot
import com.arthur.roottools.model.UfsDurability
import com.arthur.roottools.model.UfsLifetimeEstimate

/** Pure interpretation of bounded, RootTools-owned probe output. */
internal object DeviceDurabilityParser {
    fun parse(raw: String, storage: StorageSnapshot): DeviceDurabilityMetrics {
        val sections = linkedMapOf<String, MutableList<String>>()
        var section: MutableList<String>? = null
        raw.lineSequence().take(512).forEach { line ->
            if (line.startsWith("__") && line.endsWith("__")) {
                section = sections.getOrPut(line.removeSurrounding("__")) { mutableListOf() }
            } else section?.add(line.take(1024))
        }
        fun values(name: String): Map<String, String> = sections[name].orEmpty().mapNotNull {
            val separator = it.indexOf('=')
            if (separator <= 0) null else it.substring(0, separator) to it.substring(separator + 1).trim()
        }.toMap()
        val battery = values("DURABILITY_BATTERY")
        val usb = values("DURABILITY_USB")
        val ufs = values("DURABILITY_UFS")
        val full = battery.positive("charge_full")
        val design = battery.positive("charge_full_design")
        val thermalLines = sections["DURABILITY_THERMAL"].orEmpty()
        val thermal = ThermalProbeParser.parse(thermalLines)
        val status = thermalLines.firstOrNull { it.contains("Thermal Status:") }
            ?.substringAfter("Thermal Status:")?.trim()?.toIntOrNull()?.takeIf { it in 0..6 }
        val bootId = values("DURABILITY_SYSTEM")["boot_id"]
            ?.takeIf { it.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) }
        return DeviceDurabilityMetrics(
            bootId = bootId,
            storage = storage.copy(blockDevices = storage.blockDevices.filter {
                it.name.matches(Regex("sd[a-z]+|mmcblk[0-9]+|nvme[0-9]+n[0-9]+"))
            }),
            ufs = UfsDurability(
                preEolCode = code(ufs["eol"]),
                lifeA = UfsLifetimeEstimate.fromCode(code(ufs["life_a"])),
                lifeB = UfsLifetimeEstimate.fromCode(code(ufs["life_b"])),
            ),
            battery = BatteryDurability(
                cycleCount = battery["cycle_count"]?.toLongOrNull()?.takeIf { it >= 0 },
                chargeFullMicroAh = full,
                chargeFullDesignMicroAh = design,
                estimatedCapacityPercent = if (full != null && design != null) full.toDouble() * 100.0 / design else null,
                levelPercent = battery["capacity"]?.toIntOrNull()?.takeIf { it in 0..100 },
                temperatureC = battery["temp"]?.toDoubleOrNull()?.takeIf { it.isFinite() && it in -1000.0..2000.0 }?.div(10.0),
                status = battery["status"]?.takeIf { it in setOf("Unknown", "Charging", "Discharging", "Not charging", "Full") },
            ),
            power = PowerObservation(
                usbInputWatts = powerWatts(usb.positive("voltage_now"), usb["current_now"]?.toLongOrNull()?.takeIf { it >= 0 }),
                batterySignedWatts = powerWatts(battery.positive("voltage_now"), battery["current_now"]?.toLongOrNull()),
            ),
            thermal = DurabilityThermal(
                status = status,
                apC = thermal.apC.validTemperature(),
                skinC = thermal.skinC.validTemperature(),
                batteryC = thermal.batteryC.validTemperature(),
            ),
        )
    }

    private fun Map<String, String>.positive(key: String): Long? = this[key]?.toLongOrNull()?.takeIf { it > 0 }
    private fun Float?.validTemperature(): Float? = this?.takeIf { it.isFinite() && it in -100f..250f }
    private fun code(raw: String?): Int? {
        val value = raw?.trim() ?: return null
        return (if (value.startsWith("0x", true)) value.substring(2).toIntOrNull(16) else value.toIntOrNull())
            ?.takeIf { it in 0..255 }
    }
    private fun powerWatts(voltageUv: Long?, currentUa: Long?): Double? {
        if (voltageUv == null || currentUa == null) return null
        return (voltageUv.toDouble() * currentUa.toDouble() / 1_000_000_000_000.0)
            .takeIf { it.isFinite() && it in -1000.0..1000.0 }
    }
}
