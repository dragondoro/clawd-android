package dev.voomix.clawd.pet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayLifecycleTest {
    @Test
    fun missingPermissionPreventsStarting() {
        val lifecycle = OverlayLifecycle()

        assertFalse(lifecycle.beginStart(hasOverlayPermission = false))
        assertEquals(OverlayState.STOPPED, lifecycle.state)
    }

    @Test
    fun visibleOverlayCanBeStoppedAndStartedAgain() {
        val lifecycle = OverlayLifecycle()

        assertTrue(lifecycle.beginStart(hasOverlayPermission = true))
        assertEquals(OverlayState.STARTING, lifecycle.state)
        lifecycle.markVisible()
        assertEquals(OverlayState.VISIBLE, lifecycle.state)
        assertTrue(lifecycle.stop())
        assertEquals(OverlayState.STOPPED, lifecycle.state)
        assertTrue(lifecycle.beginStart(hasOverlayPermission = true))
    }

    @Test
    fun duplicateStartDoesNotAttachAnotherOverlay() {
        val lifecycle = OverlayLifecycle()

        assertTrue(lifecycle.beginStart(hasOverlayPermission = true))
        assertFalse(lifecycle.beginStart(hasOverlayPermission = true))
        lifecycle.markVisible()
        assertFalse(lifecycle.beginStart(hasOverlayPermission = true))
    }
}
