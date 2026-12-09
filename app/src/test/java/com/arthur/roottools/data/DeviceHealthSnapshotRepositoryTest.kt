package com.arthur.roottools.data

import com.arthur.roottools.model.DeviceDurabilityMetrics
import com.arthur.roottools.model.DurabilityThermal
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DeviceHealthSnapshotRepositoryTest {
    private val measured = DeviceDurabilityMetrics(
        bootId = "77aff9f9-86aa-49ad-99b8-0dbe9d52345b",
        thermal = DurabilityThermal(status = 0),
    )

    @Test fun suspendOverrunDiscardsOtherwiseUsableMeasurements() = runBlocking {
        var elapsed = 100L
        val repository = DeviceHealthSnapshotRepository(
            collect = { elapsed += 16_330L; measured },
            wallClock = { 100_000L + elapsed },
            monotonicClock = { elapsed },
        )
        val result = repository.snapshot()
        assertEquals(16_330L, result.sampleDurationMs)
        assertEquals("unavailable", result.status)
        assertEquals("probe_timeout", result.reason)
        assertEquals(DeviceDurabilityMetrics(), result.metrics)
        val json = DeviceHealthSnapshotCodec.encode(result)
        assertTrue(json.isNull("bootId"))
        assertTrue(json.getJSONObject("metrics").getJSONObject("thermal").isNull("status"))
    }

    @Test fun completeSampleWindowMustFitFixedBudget() = runBlocking {
        for (duration in listOf(5_000L, 5_001L)) {
            var elapsed = 100L
            val repository = DeviceHealthSnapshotRepository(
                collect = { elapsed += duration; measured },
                wallClock = { elapsed },
                monotonicClock = { elapsed },
            )
            val result = repository.snapshot()
            assertEquals(duration, result.sampleDurationMs)
            if (duration == 5_000L) {
                assertEquals("partial", result.status)
                assertNull(result.reason)
            } else {
                assertEquals("probe_timeout", result.reason)
                assertEquals(DeviceDurabilityMetrics(), result.metrics)
            }
        }
    }

    @Test fun cachedObservationExpiresFromCollectionStartWithoutTimestampRefresh() = runBlocking {
        var elapsed = 100L
        var calls = 0
        val repository = DeviceHealthSnapshotRepository(
            collect = { calls++; elapsed += if (calls == 1) 4_405L else 100L; measured },
            wallClock = { 100_000L + elapsed },
            monotonicClock = { elapsed },
        )
        val first = repository.snapshot()
        val observed = first.observedAtMs
        elapsed += 595L
        assertSame(first, repository.snapshot())
        assertEquals(observed, first.observedAtMs)
        assertEquals(1, calls)
        elapsed += 1L
        val next = repository.snapshot()
        assertNotSame(first, next)
        assertEquals(2, calls)
        assertEquals(100L, next.sampleDurationMs)
        assertEquals(observed, first.observedAtMs)
    }

    @Test fun suspendTimeoutCacheContainsOnlyFailureAndRetainsOriginalWindow() = runBlocking {
        var elapsed = 100L
        var calls = 0
        val repository = DeviceHealthSnapshotRepository(
            collect = { calls++; if (calls == 1) elapsed += 16_330L; measured },
            wallClock = { 100_000L + elapsed },
            monotonicClock = { elapsed },
        )
        val failure = repository.snapshot()
        elapsed += 5_000L
        assertSame(failure, repository.snapshot())
        assertEquals("unavailable", failure.status)
        assertEquals(16_330L, failure.sampleDurationMs)
        assertEquals(16_430L, failure.elapsedRealtimeMs)
        elapsed += 1L
        val recovered = repository.snapshot()
        assertEquals(2, calls)
        assertEquals("partial", recovered.status)
        assertNull(recovered.reason)
        assertEquals(0L, recovered.sampleDurationMs)
    }

    @Test fun clockRollbackDuringCollectionIsUnknownAndNotCached() = runBlocking {
        var elapsed = 100L
        var calls = 0
        val repository = DeviceHealthSnapshotRepository(
            collect = { calls++; if (calls == 1) elapsed = 99L; measured },
            wallClock = { 100_000L + elapsed },
            monotonicClock = { elapsed },
        )
        val failure = repository.snapshot()
        assertEquals("probe_clock_invalid", failure.reason)
        assertEquals("unavailable", failure.status)
        assertEquals(DeviceDurabilityMetrics(), failure.metrics)
        elapsed = 200L
        assertEquals("partial", repository.snapshot().status)
        assertEquals(2, calls)
    }

    @Test fun invalidNegativeElapsedClockCannotYieldUsableMeasurements() = runBlocking {
        var elapsed = -1L
        val repository = DeviceHealthSnapshotRepository(
            collect = { elapsed = 50L; measured },
            wallClock = { 100_000L },
            monotonicClock = { elapsed },
        )
        val result = repository.snapshot()
        assertEquals("probe_clock_invalid", result.reason)
        assertEquals(DeviceDurabilityMetrics(), result.metrics)
    }

    @Test fun wallClockChangeCannotExtendTheMonotonicCacheBudget() = runBlocking {
        var elapsed = 100L
        var wall = 100_000L
        var calls = 0
        val repository = DeviceHealthSnapshotRepository(
            collect = { calls++; elapsed += 4_405L; measured },
            wallClock = { wall },
            monotonicClock = { elapsed },
        )
        val first = repository.snapshot()
        wall -= 60_000L
        elapsed += 600L
        assertNotSame(first, repository.snapshot())
        assertEquals(2, calls)
        assertEquals(100_000L, first.observedAtMs)
    }
}
