package com.example

import com.example.ui.components.fluid.FluidSimulation
import com.example.ui.components.fluid.FluidSurface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class FluidSimulationTest {

    private val frame = 1f / 60f

    private fun FluidSimulation.run(seconds: Float, surface: FluidSurface? = null) {
        var t = 0f
        var frames = 0
        while (t < seconds) {
            step(frame)
            t += frame
            if (surface != null && ++frames % 15 == 0) {
                surface.update(this)
                calibrateVolume(surface.coveredFraction())
            }
        }
    }

    private fun FluidSimulation.centreOfMass(): Pair<Float, Float> {
        var sx = 0f
        var sy = 0f
        for (i in 0 until count) {
            sx += x[i]
            sy += y[i]
        }
        return sx / count to sy / count
    }

    /** Converts the area the rendered water covers back into an equivalent resting level. */
    private fun renderedLevel(sim: FluidSimulation): Float {
        val surface = FluidSurface()
        surface.update(sim)
        val covered = surface.coveredFraction()
        var lo = 0f
        var hi = 1f
        repeat(40) {
            val mid = (lo + hi) / 2f
            val d = 1f - 2f * mid
            val area = (acos(d) - d * sqrt(1f - d * d)) / Math.PI.toFloat()
            if (area < covered) lo = mid else hi = mid
        }
        return lo
    }

    @Test
    fun `particles never leave the glass or blow up while being shaken`() {
        val sim = FluidSimulation()
        sim.fillInstantly(0.6f)
        val random = Random(42)
        repeat(240) {
            // Violent random shaking: up to 4 g in any direction, changing every frame.
            sim.gravityX = (random.nextFloat() - 0.5f) * 8f
            sim.gravityY = (random.nextFloat() - 0.5f) * 8f
            sim.step(frame)
            for (i in 0 until sim.count) {
                assertFalse("NaN position", sim.x[i].isNaN() || sim.y[i].isNaN())
                val r = sqrt(sim.x[i] * sim.x[i] + sim.y[i] * sim.y[i])
                assertTrue("particle $i escaped: r=$r", r <= sim.boundaryRadius + 1e-4f)
            }
        }
    }

    @Test
    fun `water settles at the requested level`() {
        for (level in listOf(0.25f, 0.5f, 0.75f)) {
            val sim = FluidSimulation()
            sim.fillInstantly(level)
            sim.run(4f, FluidSurface())
            assertEquals("level $level", level, renderedLevel(sim), 0.03f)
        }
    }

    @Test
    fun `level stays true when the glass is held tilted`() {
        val sim = FluidSimulation()
        val angle = Math.toRadians(35.0)
        sim.gravityX = sin(angle).toFloat()
        sim.gravityY = cos(angle).toFloat()
        sim.fillInstantly(0.5f)
        sim.run(4f, FluidSurface())
        assertEquals(0.5f, renderedLevel(sim), 0.03f)
    }

    @Test
    fun `tilting makes the water run downhill`() {
        val sim = FluidSimulation()
        sim.fillInstantly(0.4f)
        val angle = Math.toRadians(45.0)
        sim.gravityX = sin(angle).toFloat()
        sim.gravityY = cos(angle).toFloat()
        sim.run(1.5f)
        val (cx, _) = sim.centreOfMass()
        assertTrue("water should move right, centre x = $cx", cx > 0.25f)
    }

    @Test
    fun `turning the glass upside down drops the water to the other side`() {
        val sim = FluidSimulation()
        sim.fillInstantly(0.4f)
        val (_, before) = sim.centreOfMass()
        sim.gravityX = 0f
        sim.gravityY = -1f
        sim.run(1.5f)
        val (_, after) = sim.centreOfMass()
        assertTrue(before > 0.3f)
        assertTrue("water should fall to the top, centre y = $after", after < -0.3f)
    }

    @Test
    fun `logging water pours particles in gradually`() {
        val sim = FluidSimulation()
        sim.fillInstantly(0.25f)
        val before = sim.count
        sim.setFillLevel(0.5f)
        val target = sim.targetCount
        assertTrue(target > before)

        sim.run(0.1f)
        assertTrue("water is poured, not teleported", sim.count in (before + 1) until target)

        sim.run(3f)
        assertEquals(target, sim.count)
    }

    @Test
    fun `lowering the level drains water`() {
        val sim = FluidSimulation()
        sim.fillInstantly(0.6f)
        sim.setFillLevel(0.2f)
        sim.run(3f)
        assertEquals(sim.targetCount, sim.count)
        assertTrue(sim.count < sim.particlesForLevel(0.6f))
    }

    @Test
    fun `still water sleeps and wakes up when the phone is tilted`() {
        val sim = FluidSimulation()
        sim.fillInstantly(0.5f)
        sim.run(6f)
        assertTrue("still water should go to sleep", sim.sleeping)
        assertFalse("a sleeping glass does no work", sim.step(frame))

        sim.gravityX = 0.5f
        assertTrue("tilting wakes the water", sim.step(frame))
        assertFalse(sim.sleeping)
    }

    @Test
    fun `fill levels map to sensible particle counts`() {
        val sim = FluidSimulation()
        assertEquals(0, sim.particlesForLevel(0f))
        assertEquals(sim.fullCount, sim.particlesForLevel(1f))
        var previous = 0
        for (step in 1..20) {
            val n = sim.particlesForLevel(step / 20f)
            assertTrue("count must grow with level", n >= previous)
            previous = n
        }
        // Half a glass by height is half the disk by area.
        assertEquals(0.5f, FluidSimulation.segmentAreaFraction(0.5f), 1e-4f)
    }

    @Test
    fun `small drinks wake the empty gauge and remain visible`() {
        val sim = FluidSimulation()
        sim.run(2f)
        assertTrue(sim.sleeping)
        sim.setFillLevel(0.02f)
        sim.run(1f)
        assertTrue(sim.count > 0)
    }

    @Test
    fun `a shake wakes the gauge even when gravity returns before the next step`() {
        val sim = FluidSimulation()
        sim.fillInstantly(0.5f)
        sim.run(6f)
        assertTrue(sim.sleeping)
        sim.updateGravity(0.6f, 1f)
        sim.updateGravity(0f, 1f)
        assertTrue(sim.step(frame))
        assertTrue(sim.meanSpeed() > 0f)
    }

}
