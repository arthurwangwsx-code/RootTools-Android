package com.arthur.roottools.data

import com.arthur.roottools.model.BoundedDeviceHealthSnapshot
import com.arthur.roottools.model.DeviceDurabilityMetrics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull

/** Query-driven cache only; no background work, device writes or duplicated policy. */
internal class DeviceHealthSnapshotRepository(
    private val collect: suspend () -> DeviceDurabilityMetrics?,
    private val wallClock: () -> Long,
    private val monotonicClock: () -> Long,
) {
    private val inFlight = Mutex()
    @Volatile private var cached: BoundedDeviceHealthSnapshot? = null

    suspend fun snapshot(): BoundedDeviceHealthSnapshot {
        val now = monotonicClock()
        cached?.takeIf { isFresh(it, now) }?.let { return it }
        if (!inFlight.tryLock()) return unavailable("probe_busy", now)
        try {
            cached?.takeIf { isFresh(it, monotonicClock()) }?.let { return it }
            val started = monotonicClock()
            var timedOut = true
            val metrics = try {
                withTimeoutOrNull(8_000L) {
                    collect().also { timedOut = false }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                timedOut = false
                null
            }
            val finished = monotonicClock()
            return BoundedDeviceHealthSnapshot(
                observedAtMs = wallClock(),
                elapsedRealtimeMs = finished,
                sampleDurationMs = (finished - started).coerceAtLeast(0),
                metrics = metrics ?: DeviceDurabilityMetrics(),
                reason = when {
                    timedOut -> "probe_timeout"
                    metrics == null || metrics.status == "unavailable" -> "probe_unavailable"
                    else -> null
                },
            ).also { cached = it }
        } finally {
            inFlight.unlock()
        }
    }

    private fun isFresh(snapshot: BoundedDeviceHealthSnapshot, now: Long): Boolean =
        now >= snapshot.elapsedRealtimeMs && now - snapshot.elapsedRealtimeMs <= BoundedDeviceHealthSnapshot.MAX_AGE_MS

    private fun unavailable(reason: String, now: Long) =
        BoundedDeviceHealthSnapshot(wallClock(), now, 0, reason = reason)
}
