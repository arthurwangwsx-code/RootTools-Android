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
        cached?.takeIf { canReuse(it, now) }?.let { return it }
        if (!inFlight.tryLock()) return unavailable("probe_busy", now)
        try {
            cached?.takeIf { canReuse(it, monotonicClock()) }?.let { return it }
            val started = monotonicClock()
            var timedOut = true
            val metrics = try {
                withTimeoutOrNull(BoundedDeviceHealthSnapshot.MAX_AGE_MS) {
                    collect().also { timedOut = false }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                timedOut = false
                null
            }
            val finished = monotonicClock()
            // Coroutine/process timers may pause during suspend. The Android elapsed clock
            // includes suspend, so only this complete window can establish usable freshness.
            val validClock = started >= 0 && finished >= started
            val duration = if (validClock) finished - started else 0L
            val reason = when {
                !validClock -> "probe_clock_invalid"
                timedOut || duration > BoundedDeviceHealthSnapshot.MAX_AGE_MS -> "probe_timeout"
                metrics == null || metrics.status == "unavailable" -> "probe_unavailable"
                else -> null
            }
            return BoundedDeviceHealthSnapshot(
                observedAtMs = wallClock(),
                elapsedRealtimeMs = finished,
                sampleDurationMs = duration,
                metrics = metrics.takeIf { reason == null } ?: DeviceDurabilityMetrics(),
                reason = reason,
            ).also { cached = it.takeIf { validClock } }
        } finally {
            inFlight.unlock()
        }
    }

    private fun canReuse(snapshot: BoundedDeviceHealthSnapshot, now: Long): Boolean {
        if (snapshot.elapsedRealtimeMs < 0 || now < snapshot.elapsedRealtimeMs) return false
        // Unavailable results use a short failure cooldown only. Their original timestamps
        // and diagnostic duration remain unchanged; they never contain usable measurements.
        val remaining = if (snapshot.reason != null) {
            BoundedDeviceHealthSnapshot.MAX_AGE_MS
        } else {
            if (snapshot.sampleDurationMs !in 0..BoundedDeviceHealthSnapshot.MAX_AGE_MS) return false
            BoundedDeviceHealthSnapshot.MAX_AGE_MS - snapshot.sampleDurationMs
        }
        return now - snapshot.elapsedRealtimeMs <= remaining
    }

    private fun unavailable(reason: String, now: Long) =
        BoundedDeviceHealthSnapshot(wallClock(), now, 0, reason = reason)
}
