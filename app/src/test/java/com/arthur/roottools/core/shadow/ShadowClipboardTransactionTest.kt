package com.arthur.roottools.core.shadow

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadowClipboardTransactionTest {
    @Test fun competingInputsCannotPublishUntilTheFirstPasteAndRestoreFinish() = runBlocking {
        val transaction = ShadowClipboardTransaction()
        var clipboard = "original"
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var secondPublished = false
        val first = async {
            transaction.run(read = { clipboard }, publish = { clipboard = "first" },
                stillOwned = { clipboard == "first" }, restore = { clipboard = it }) {
                entered.complete(Unit); release.await(); assertEquals("first", clipboard)
            }
        }
        entered.await()
        val second = async {
            transaction.run(read = { clipboard }, publish = { secondPublished = true; clipboard = "second" },
                stillOwned = { clipboard == "second" }, restore = { clipboard = it }) {
                assertEquals("second", clipboard)
            }
        }
        yield(); assertFalse(secondPublished); release.complete(Unit)
        first.await(); second.await(); assertTrue(secondPublished); assertEquals("original", clipboard)
    }

    @Test fun externalClipboardReplacementIsPreserved() = runBlocking {
        val transaction = ShadowClipboardTransaction(); var clipboard = "original"
        transaction.run(read = { clipboard }, publish = { clipboard = "ours" },
            stillOwned = { clipboard == "ours" }, restore = { clipboard = it }) { clipboard = "user-copy" }
        assertEquals("user-copy", clipboard)
    }

    @Test fun cancellationRestoresOwnedClipboardAndReleasesTheNextInput() = runBlocking {
        val transaction = ShadowClipboardTransaction(); var clipboard = "original"
        val entered = CompletableDeferred<Unit>()
        val first = launch {
            transaction.run(read = { clipboard }, publish = { clipboard = "ours" },
                stillOwned = { clipboard == "ours" }, restore = { clipboard = it }) {
                entered.complete(Unit); CompletableDeferred<Unit>().await()
            }
        }
        entered.await(); first.cancelAndJoin(); assertTrue(first.isCancelled); assertEquals("original", clipboard)
        transaction.run(read = { clipboard }, publish = { clipboard = "next" },
            stillOwned = { clipboard == "next" }, restore = { clipboard = it }) { assertEquals("next", clipboard) }
        assertEquals("original", clipboard)
    }

    @Test fun unreadableOrAmbiguousBackgroundClipboardCausesNoWrite() = runBlocking {
        assertFalse(ShadowClipboardReadPolicy.canPublish(false, false))
        assertTrue(ShadowClipboardReadPolicy.canPublish(false, true))
        assertTrue(ShadowClipboardReadPolicy.canPublish(true, false))
        val transaction = ShadowClipboardTransaction(); var published = false
        assertTrue(runCatching {
            transaction.run(read = { throw SecurityException("read denied") }, publish = { published = true },
                stillOwned = { true }, restore = { _: Nothing -> error("must not restore") }) { Unit }
        }.isFailure)
        assertFalse(published)
    }
}
