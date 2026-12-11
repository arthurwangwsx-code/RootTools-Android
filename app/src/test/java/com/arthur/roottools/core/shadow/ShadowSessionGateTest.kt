package com.arthur.roottools.core.shadow

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class ShadowSessionGateTest {
    private val first = "11111111-1111-4111-8111-111111111111"
    private val second = "22222222-2222-4222-8222-222222222222"

    @Test fun staleOrMalformedIdentityCannotDispatchAnOperation() = runBlocking {
        val gate = ShadowSessionGate()
        for (expected in listOf(second, "bad", "", first + "\n")) {
            var dispatched = false
            val error = runCatching { gate.execute(expected, { first }) { dispatched = true } }.exceptionOrNull()
            assertNotNull(error); assertFalse(dispatched)
        }
    }

    @Test fun queuedOperationChecksIdentityAfterTheOtherOperationCompletes() = runBlocking {
        val gate = ShadowSessionGate(); var current = first
        val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        val a = async { gate.execute(first, { current }) { entered.complete(Unit); release.await(); current = second } }
        entered.await(); var dispatched = false
        val b = async { runCatching { gate.execute(first, { current }) { dispatched = true } } }
        yield(); assertFalse(dispatched); release.complete(Unit); a.await()
        assertTrue(b.await().isFailure); assertFalse(dispatched)
    }

    @Test fun matchingIdentityWorksAndLegacyLocalCallsKeepTheirExistingRoute() = runBlocking {
        val gate = ShadowSessionGate()
        assertEquals(7, gate.execute(first, { first }) { 7 })
        assertEquals(8, gate.execute(null, { null }) { 8 })
        var dispatched = false
        assertTrue(runCatching { gate.execute(first, { null }) { dispatched = true } }.isFailure)
        assertFalse(dispatched)
    }
}
