package com.attendx.nova

import com.attendx.nova.data.FacultyDistributionCalculator
import com.attendx.nova.model.Faculty
import com.attendx.nova.model.Period
import com.attendx.nova.ui.components.MotionPolicy
import com.attendx.nova.ui.components.RevealRegistry
import com.attendx.nova.ui.theme.AnimationMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionAndChartStateTest {

    @Test
    fun resolveEffectiveMode_respectsSystemReducedMotion() {
        assertEquals(AnimationMode.OFF, MotionPolicy.resolveEffectiveMode(AnimationMode.HIGH, 0f))
        assertEquals(AnimationMode.OFF, MotionPolicy.resolveEffectiveMode(AnimationMode.BALANCED, -1f))
        assertEquals(AnimationMode.HIGH, MotionPolicy.resolveEffectiveMode(AnimationMode.HIGH, 1f))
        assertEquals(AnimationMode.BALANCED, MotionPolicy.resolveEffectiveMode(AnimationMode.BALANCED, 0.5f))
        assertEquals(AnimationMode.OFF, MotionPolicy.resolveEffectiveMode(AnimationMode.OFF, 1f))
    }

    @Test
    fun supportsBlurReveal_onlyEnabledOnApi31PlusAndHighMode() {
        assertFalse(MotionPolicy.supportsBlurReveal(sdkInt = 28, mode = AnimationMode.HIGH))
        assertFalse(MotionPolicy.supportsBlurReveal(sdkInt = 30, mode = AnimationMode.HIGH))
        assertTrue(MotionPolicy.supportsBlurReveal(sdkInt = 31, mode = AnimationMode.HIGH))
        assertTrue(MotionPolicy.supportsBlurReveal(sdkInt = 36, mode = AnimationMode.HIGH))
        assertFalse(MotionPolicy.supportsBlurReveal(sdkInt = 36, mode = AnimationMode.BALANCED))
        assertFalse(MotionPolicy.supportsBlurReveal(sdkInt = 36, mode = AnimationMode.OFF))
    }

    @Test
    fun durationsAndStaggers_scaleProperlyAndClamp() {
        assertEquals(0, MotionPolicy.revealDurationMs(AnimationMode.OFF))
        assertTrue(MotionPolicy.revealDurationMs(AnimationMode.BALANCED) in 1..MotionPolicy.revealDurationMs(AnimationMode.HIGH))

        assertEquals(0L, MotionPolicy.staggerDelayMs(index = 10, mode = AnimationMode.OFF))
        assertEquals(
            MotionPolicy.staggerDelayMs(index = 4, mode = AnimationMode.BALANCED),
            MotionPolicy.staggerDelayMs(index = 99, mode = AnimationMode.BALANCED)
        )
        assertEquals(
            MotionPolicy.staggerDelayMs(index = 6, mode = AnimationMode.HIGH),
            MotionPolicy.staggerDelayMs(index = 25, mode = AnimationMode.HIGH)
        )
        assertEquals(0, MotionPolicy.chartFillDurationMs(AnimationMode.OFF))
        assertTrue(MotionPolicy.chartFillDurationMs(AnimationMode.HIGH) > MotionPolicy.chartFillDurationMs(AnimationMode.BALANCED))
    }

    @Test
    fun shouldTriggerHaptic_requiresBothSettingAndHardware() {
        assertTrue(MotionPolicy.shouldTriggerHaptic(hapticsEnabled = true, hasVibrator = true))
        assertFalse(MotionPolicy.shouldTriggerHaptic(hapticsEnabled = false, hasVibrator = true))
        assertFalse(MotionPolicy.shouldTriggerHaptic(hapticsEnabled = true, hasVibrator = false))
        assertFalse(MotionPolicy.shouldTriggerHaptic(hapticsEnabled = false, hasVibrator = false))
    }

    @Test
    fun revealRegistry_marksKeysOnceUntilReset() {
        val registry = RevealRegistry()
        assertFalse(registry.hasRevealed("home_header"))
        registry.markRevealed("home_header")
        assertTrue(registry.hasRevealed("home_header"))
        assertFalse(registry.hasRevealed("home_donut"))

        registry.reset()
        assertFalse(registry.hasRevealed("home_header"))
    }

    @Test
    fun facultyDistribution_handlesEmptyAndUnassignedPeriods() {
        val emptyResult = FacultyDistributionCalculator.compute(emptyList(), emptyList())
        assertTrue(emptyResult.slices.isEmpty())
        assertEquals(0, emptyResult.totalAssignedPeriods)
        assertEquals(0, emptyResult.unassignedPeriodCount)

        val unassignedOnly = listOf(
            Period(id = "p1", label = "P1", subject = "Math", startMinutes = 540, endMinutes = 600),
            Period(id = "b1", label = "BRK", subject = "Break", startMinutes = 600, endMinutes = 615, isBreak = true)
        )
        val result = FacultyDistributionCalculator.compute(unassignedOnly, emptyList())
        assertTrue(result.slices.isEmpty())
        assertEquals(0, result.totalAssignedPeriods)
        assertEquals(1, result.unassignedPeriodCount)
    }

    @Test
    fun facultyDistribution_singleAndMultipleFacultiesSumTo100Percent() {
        val f1 = Faculty(id = "f1", name = "Dr. A", department = "CS")
        val f2 = Faculty(id = "f2", name = "Prof. B", department = "CS")
        val f3 = Faculty(id = "f3", name = "Dr. C", department = "Math")

        val singlePeriods = listOf(
            Period(id = "p1", label = "P1", subject = "DSA", facultyId = "f1", facultyName = "Dr. A", startMinutes = 540, endMinutes = 600)
        )
        val singleResult = FacultyDistributionCalculator.compute(singlePeriods, listOf(f1))
        assertEquals(1, singleResult.slices.size)
        assertEquals(100, singleResult.slices.first().roundedPercent)

        val multiPeriods = listOf(
            Period(id = "p1", label = "P1", subject = "DSA", facultyId = "f1", startMinutes = 540, endMinutes = 600),
            Period(id = "p2", label = "P2", subject = "OS", facultyId = "f2", startMinutes = 600, endMinutes = 660),
            Period(id = "p3", label = "P3", subject = "Calc", facultyId = "f3", startMinutes = 660, endMinutes = 720)
        )
        val multiResult = FacultyDistributionCalculator.compute(multiPeriods, listOf(f1, f2, f3))
        assertEquals(3, multiResult.slices.size)
        assertEquals(3, multiResult.totalAssignedPeriods)
        assertEquals(100, multiResult.slices.sumOf { it.roundedPercent })
    }
}
