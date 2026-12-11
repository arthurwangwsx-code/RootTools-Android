package com.arthur.roottools.core.shadow

import java.nio.ByteBuffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ShadowFrameBufferTest {
    @Test
    fun repeatedStaticFrameCapture_readsCompletePixelsWithoutConsumingTheImage() {
        val pixels = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        val image = ByteBuffer.allocateDirect(pixels.size).put(pixels)
        image.flip()

        val first = ByteArray(pixels.size)
        ShadowFrameBuffer.readableView(image).get(first)
        val second = ByteArray(pixels.size)
        ShadowFrameBuffer.readableView(image).get(second)

        assertArrayEquals(pixels, first)
        assertArrayEquals(pixels, second)
        assertEquals(0, image.position())
    }

    @Test
    fun previouslyConsumedReadOnlyPlane_rewindsOnlyTheViewAndPreservesItsLimit() {
        val image = ByteBuffer.wrap(byteArrayOf(1, 2, 3, 4, 99)).asReadOnlyBuffer()
        image.limit(4)
        image.position(4)

        val view = ShadowFrameBuffer.readableView(image)
        val pixels = ByteArray(4)
        view.get(pixels)

        assertArrayEquals(byteArrayOf(1, 2, 3, 4), pixels)
        assertEquals(4, image.position())
        assertEquals(4, image.limit())
    }
}
