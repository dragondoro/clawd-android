package dev.voomix.clawd.pet

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PetPhysicsTest {
    @Test
    fun dragClampsThePetToTheAvailableScreen() {
        val physics = PetPhysics(10f, 10f, density = 1f)
        physics.beginDrag()
        physics.dragTo(-30f, 240f, maxX = 100f, maxY = 200f)

        assertEquals(0f, physics.x, 0f)
        assertEquals(200f, physics.y, 0f)
        assertTrue(physics.isDragging)
    }

    @Test
    fun flingBouncesAtTheHorizontalEdge() {
        val physics = PetPhysics(20f, 50f, density = 1f)
        physics.fling(1_000f, 0f)

        physics.advance(0.05f, maxX = 100f, maxY = 100f)
        physics.advance(0.05f, maxX = 100f, maxY = 100f)

        assertEquals(100f, physics.x, 0f)
        assertTrue(physics.velocityX < 0f)
    }

    @Test
    fun flingSpeedIsBounded() {
        val physics = PetPhysics(0f, 0f, density = 1f)
        physics.fling(10_000f, 10_000f)

        assertTrue(hypot(physics.velocityX.toDouble(), physics.velocityY.toDouble()) <= 2_400.1)
    }

    @Test
    fun cancellingADragLeavesThePetStationary() {
        val physics = PetPhysics(10f, 10f, density = 1f)
        physics.beginDrag()
        physics.dragTo(40f, 70f, maxX = 100f, maxY = 100f)
        physics.stopDrag()

        assertEquals(40f, physics.x, 0f)
        assertEquals(70f, physics.y, 0f)
        assertTrue(!physics.isDragging)
        assertTrue(!physics.isMoving)
    }
}
