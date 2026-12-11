package com.arthur.roottools.core.shadow

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Shared by every Controller instance, including local UI and Automation callers. */
class ShadowSessionGate {
    private val mutex = Mutex()

    suspend fun <T> execute(
        expectedSessionId: String?,
        currentSessionId: suspend () -> String?,
        operation: suspend () -> T,
    ): T = mutex.withLock {
        require(expectedSessionId == null || validSessionId(expectedSessionId)) { "Invalid shadow session identity" }
        check(expectedSessionId == null || expectedSessionId == currentSessionId()) { "Shadow session changed" }
        operation()
    }

    companion object {
        fun validSessionId(value: String): Boolean =
            Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}").matches(value)
    }
}
