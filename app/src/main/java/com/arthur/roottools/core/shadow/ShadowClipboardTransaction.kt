package com.arthur.roottools.core.shadow

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Serializes a complete paste transaction. External clipboard owners are never knowingly restored over. */
class ShadowClipboardTransaction {
    private val mutex = Mutex()

    suspend fun <T, R> run(
        read: () -> T,
        publish: () -> Unit,
        stillOwned: () -> Boolean,
        restore: (T) -> Unit,
        action: suspend () -> R,
    ): R = mutex.withLock {
        val previous = read()
        try {
            publish()
            action()
        } finally {
            // Android has no clipboard compare-and-set. This is an ownership check,
            // not a guarantee against another application's simultaneous clipboard write.
            runCatching { if (stillOwned()) restore(previous) }
        }
    }
}

/** A null Android clipboard result in a background caller may mean read denied, not empty. */
object ShadowClipboardReadPolicy {
    fun canPublish(hasReadablePreviousClip: Boolean, hasFocusedWindow: Boolean): Boolean =
        hasReadablePreviousClip || hasFocusedWindow
}
