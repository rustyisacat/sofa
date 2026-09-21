package com.rusty.sofa.ui.ambient

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientArtTest {
    private val minute = 60_000L

    @Test
    fun `art shows until the timeout then hides`() {
        assertTrue(shouldShowArt(0, 25))
        assertTrue(shouldShowArt(24 * minute + 59_000, 25))
        assertFalse(shouldShowArt(25 * minute, 25))
        assertFalse(shouldShowArt(3 * 60 * minute, 25))
    }

    @Test
    fun `zero means never hide`() {
        assertTrue(shouldShowArt(100 * 60 * minute, 0))
    }
}
