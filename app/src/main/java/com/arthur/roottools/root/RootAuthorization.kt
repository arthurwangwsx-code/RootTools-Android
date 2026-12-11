package com.arthur.roottools.root

import android.util.Log
import com.arthur.roottools.core.privilege.RootCommandResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RootAuthorizationStatus {
    UNKNOWN,
    REQUESTING,
    GRANTED,
    DENIED_OR_TIMEOUT,
}

enum class RootAuthorizationIssue {
    NONE,
    SU_VISIBILITY_BLOCKED,
    MAGISK_DAEMON_UNAVAILABLE,
    OTHER,
}

data class RootAuthorizationSnapshot(
    val status: RootAuthorizationStatus = RootAuthorizationStatus.UNKNOWN,
    val detail: String = "",
    val issue: RootAuthorizationIssue = RootAuthorizationIssue.NONE,
) {
    val granted: Boolean get() = status == RootAuthorizationStatus.GRANTED
}

internal object RootAuthorizationPolicy {
    fun fromProbe(result: RootCommandResult): RootAuthorizationSnapshot {
        val uid = result.output.trim()
        val diagnostic = listOf(result.output, result.errorOutput)
            .joinToString("\n")
            .lowercase()
        return when {
            result.success && uid == "0" -> RootAuthorizationSnapshot(RootAuthorizationStatus.GRANTED)
            result.timedOut -> RootAuthorizationSnapshot(
                RootAuthorizationStatus.DENIED_OR_TIMEOUT,
                "Root authorization timed out",
                RootAuthorizationIssue.OTHER,
            )
            diagnostic.contains("cannot run program \"su\"") &&
                (diagnostic.contains("permission denied") || diagnostic.contains("error=13")) ->
                RootAuthorizationSnapshot(
                    RootAuthorizationStatus.DENIED_OR_TIMEOUT,
                    result.errorOutput.ifBlank { result.output }.take(240),
                    RootAuthorizationIssue.SU_VISIBILITY_BLOCKED,
                )
            diagnostic.contains("cannot connect to daemon") ||
                diagnostic.contains("connection refused") -> RootAuthorizationSnapshot(
                RootAuthorizationStatus.DENIED_OR_TIMEOUT,
                result.errorOutput.ifBlank { result.output }.take(240),
                RootAuthorizationIssue.MAGISK_DAEMON_UNAVAILABLE,
            )
            result.output.isNotBlank() -> RootAuthorizationSnapshot(
                RootAuthorizationStatus.DENIED_OR_TIMEOUT,
                result.output.take(240),
                RootAuthorizationIssue.OTHER,
            )
            result.errorOutput.isNotBlank() -> RootAuthorizationSnapshot(
                RootAuthorizationStatus.DENIED_OR_TIMEOUT,
                result.errorOutput.take(240),
                RootAuthorizationIssue.OTHER,
            )
            else -> RootAuthorizationSnapshot(
                RootAuthorizationStatus.DENIED_OR_TIMEOUT,
                "Root authorization was not granted",
                RootAuthorizationIssue.OTHER,
            )
        }
    }
}

/**
 * Owns the one explicit Magisk/SU authorization flow for the app process.
 *
 * Background collectors must keep their probes short. Only this explicit flow is allowed to hold
 * a pending su request long enough for the user to act on Magisk's confirmation UI.
 */
class RootAuthorizationManager(private val shell: RootShell) {
    private val _state = MutableStateFlow(RootAuthorizationSnapshot())
    val state: StateFlow<RootAuthorizationSnapshot> = _state.asStateFlow()

    suspend fun request(timeoutSeconds: Long = 60): RootAuthorizationSnapshot {
        _state.value = RootAuthorizationSnapshot(RootAuthorizationStatus.REQUESTING)
        val probe = shell.execute("id -u", timeoutSeconds = timeoutSeconds.coerceIn(10, 120))
        Log.i(
            LOG_TAG,
            "probe exit=${probe.exitCode} timedOut=${probe.timedOut} output=${probe.output.trim().take(80)} error=${probe.errorOutput.trim().take(80)}",
        )
        val snapshot = RootAuthorizationPolicy.fromProbe(probe)
        _state.value = snapshot
        return snapshot
    }

    private companion object {
        const val LOG_TAG = "RootToolsRootAuth"
    }
}
