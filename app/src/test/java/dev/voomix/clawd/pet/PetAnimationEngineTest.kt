package dev.voomix.clawd.pet

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PetAnimationEngineTest {
    @Test
    fun blinkOpensAndClosesWithinItsShortAnimationWindow() {
        val engine = PetAnimationEngine(Random(1))

        engine.poseAt(0)
        assertEquals(0f, engine.poseAt(1_199).blink, 0f)
        assertTrue(engine.poseAt(1_250).blink > 0f)
        assertTrue(engine.poseAt(1_295).blink > 0.9f)
        assertEquals(0f, engine.poseAt(1_400).blink, 0f)
    }

    @Test
    fun autonomousBehaviorStartsAfterAnIdlePeriod() {
        val engine = PetAnimationEngine(Random(2))

        assertEquals(PetAction.RESTING, engine.poseAt(0).action)
        assertEquals(PetAction.RESTING, engine.poseAt(4_999).action)
        assertTrue(engine.poseAt(5_000).action != PetAction.RESTING)
    }

    @Test
    fun eyeTrackingIsClampedToTheCharacterBounds() {
        val engine = PetAnimationEngine(Random(3))
        engine.lookAt(2f, -2f, 0)

        val pose = engine.poseAt(100)

        assertEquals(0.8f, pose.gazeX, 0f)
        assertEquals(-0.8f, pose.gazeY, 0f)
    }

    @Test
    fun githubActivityTriggersCelebration() {
        val engine = PetAnimationEngine(Random(4))
        engine.celebrate(10_000)

        val pose = engine.poseAt(10_000)

        assertEquals(PetAction.CELEBRATING, pose.action)
        assertEquals(0f, pose.hop, 0f)
        assertTrue(engine.poseAt(10_200).hop > 0f)
    }
}
