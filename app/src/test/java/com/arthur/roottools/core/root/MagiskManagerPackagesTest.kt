package com.arthur.roottools.core.root

import org.junit.Assert.*
import org.junit.Test

class MagiskManagerPackagesTest {
    @Test fun supportedManagerResolutionUsesActualPackagesWithDeterministicPreference() {
        val official = MagiskManagerPackages.OFFICIAL; val alpha = MagiskManagerPackages.ALPHA
        assertEquals(official, MagiskManagerPackages.firstInstalled { it == official })
        assertEquals(alpha, MagiskManagerPackages.firstInstalled { it == alpha })
        assertEquals(official, MagiskManagerPackages.firstInstalled { true })
        assertNull(MagiskManagerPackages.firstInstalled { false })
    }
}
