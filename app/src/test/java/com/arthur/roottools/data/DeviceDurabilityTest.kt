package com.arthur.roottools.data

import com.arthur.roottools.model.DeviceDurabilityMetrics
import com.arthur.roottools.model.UfsLifetimeEstimate
import com.arthur.roottools.root.RootShell
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking

class DeviceDurabilityTest {
    private val storage = StorageRepository(RootShell())

    @Test fun ufsUsesBucketsRatherThanExactRemainingLife() {
        assertEquals(0, UfsLifetimeEstimate.fromCode(1).consumedMinPercent)
        assertEquals(10, UfsLifetimeEstimate.fromCode(1).consumedMaxPercent)
        assertEquals(90, UfsLifetimeEstimate.fromCode(10).consumedMinPercent)
        assertEquals(100, UfsLifetimeEstimate.fromCode(10).consumedMaxPercent)
        assertEquals("exceeded", UfsLifetimeEstimate.fromCode(11).state)
        assertNull(UfsLifetimeEstimate.fromCode(11).consumedMaxPercent)
        for (code in listOf(null, -1, 0, 12, 255)) {
            assertEquals("unknown", UfsLifetimeEstimate.fromCode(code).state)
            assertNull(UfsLifetimeEstimate.fromCode(code).consumedMinPercent)
        }
    }

    @Test fun physicalIoHasBootScopeAndNoStackedOrPartitionDoubleCounting() {
        val raw = """
            __DATA__
            Filesystem 1K-blocks Used Available Use% Mounted on
            /dev/block/dm-47 1000 400 600 40% /data
            __BLOCK__
            sda 1 0 20 0 2 0 30 0 0 1 0
            sdb 1 0 10 0 2 0 20 0 0 1 0
            dm-47 1 0 100 0 2 0 200 0 0 1 0
            zram0 1 0 100 0 2 0 200 0 0 1 0
            sda1 1 0 100 0 2 0 200 0 0 1 0
            __DURABILITY_UFS__
            eol=0x01
            life_a=0x01
            life_b=0x0b
            __DURABILITY_BATTERY__
            cycle_count=639
            charge_full=4118000
            charge_full_design=4610000
            temp=278
            capacity=100
            voltage_now=4200000
            current_now=-200000
            status=Charging
            __DURABILITY_USB__
            voltage_now=5017000
            current_now=472000
        """.trimIndent()
        val metrics = DeviceDurabilityParser.parse(raw, storage.parse(raw))
        val json = DeviceHealthSnapshotCodec.metrics(metrics)
        assertEquals(1024000L, json.getJSONObject("storage").getJSONObject("data").getLong("totalBytes"))
        val io = json.getJSONObject("storage").getJSONObject("io")
        assertEquals("current_boot", io.getString("scope"))
        assertEquals(15360L, io.getLong("readBytes"))
        assertEquals(25600L, io.getLong("writtenBytes"))
        assertEquals(2, io.getJSONArray("devices").length())
        assertEquals(89.3275, metrics.battery.estimatedCapacityPercent!!, 0.001)
        assertEquals(27.8, metrics.battery.temperatureC!!, 0.001)
        assertEquals(2.368024, metrics.power.usbInputWatts!!, 0.00001)
        assertEquals(-0.84, metrics.power.batterySignedWatts!!, 0.00001)
    }

    @Test fun absentInvalidAndOverflowMeasurementsRemainNull() {
        val raw = """
            __DATA__
            /dev/block/dm-47 nope 1 1 1% /data
            __BLOCK__
            sda 1 0 9223372036854775807 0 2 0 20 0 0 1 0
            __DURABILITY_BATTERY__
            charge_full=4
            charge_full_design=0
            temp=NaN
            cycle_count=-1
            __DURABILITY_USB__
            voltage_now=0
            current_now=12
        """.trimIndent()
        val metrics = DeviceDurabilityParser.parse(raw, storage.parse(raw))
        val json = DeviceHealthSnapshotCodec.metrics(metrics)
        assertTrue(json.getJSONObject("storage").isNull("data"))
        assertTrue(json.getJSONObject("storage").getJSONObject("io").isNull("readBytes"))
        assertNull(metrics.battery.estimatedCapacityPercent)
        assertNull(metrics.battery.temperatureC)
        assertNull(metrics.battery.cycleCount)
        assertNull(metrics.power.usbInputWatts)
        assertNull(metrics.thermal.status)
        val empty = DeviceHealthSnapshotCodec.metrics(DeviceDurabilityMetrics())
        assertTrue(empty.getJSONObject("storage").getJSONObject("io").isNull("writtenBytes"))
        assertFalse(empty.getJSONObject("thermal").getBoolean("sensorTimestampVerified"))
    }

    @Test fun repositoryCachesAndSerializesColdProbeWithoutRepeatingCollection() = runBlocking {
        var calls = 0
        var now = 100L
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val repository = DeviceHealthSnapshotRepository(
            collect = { calls++; entered.complete(Unit); release.await(); DeviceDurabilityMetrics() },
            wallClock = { 1000L + now },
            monotonicClock = { now },
        )
        val first = async { repository.snapshot() }
        entered.await()
        assertEquals("probe_busy", repository.snapshot().reason)
        release.complete(Unit)
        val result = first.await()
        assertSame(result, repository.snapshot())
        assertEquals(1, calls)
        now += 5001L
        repository.snapshot()
        assertEquals(2, calls)
        now = 1L // A monotonic discontinuity must not reuse a future observation.
        repository.snapshot()
        assertEquals(3, calls)
    }

    @Test fun probeFailuresAreExplicitAndCached() = runBlocking {
        var calls = 0
        val repository = DeviceHealthSnapshotRepository(
            collect = { calls++; null }, wallClock = { 12L }, monotonicClock = { 10L },
        )
        val result = repository.snapshot()
        assertEquals("unavailable", result.status)
        assertEquals("probe_unavailable", result.reason)
        assertEquals(1, DeviceHealthSnapshotCodec.encode(result).getInt("schemaVersion"))
        assertTrue(DeviceHealthSnapshotCodec.encode(result).isNull("bootId"))
        repository.snapshot()
        assertEquals(1, calls)
    }
}
