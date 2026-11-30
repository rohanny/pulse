package com.example

import com.example.ui.components.fluid.FluidSimulation
import com.example.ui.components.fluid.FluidSurface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FluidSurfaceTest {

    private class CountingSink : FluidSurface.ContourSink {
        var rects = 0
        var polygons = 0
        var segments = 0
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE

        override fun rect(left: Float, top: Float, right: Float, bottom: Float) {
            rects++
            minX = minOf(minX, left)
            maxX = maxOf(maxX, right)
        }

        override fun polygon(xs: FloatArray, ys: FloatArray, size: Int) {
            assertTrue("polygon needs at least 3 vertices", size >= 3)
            polygons++
            for (k in 0 until size) {
                minX = minOf(minX, xs[k])
                maxX = maxOf(maxX, xs[k])
            }
        }

        override fun surfaceSegment(x0: Float, y0: Float, x1: Float, y1: Float) {
            segments++
        }
    }

    @Test
    fun `an empty glass draws nothing`() {
        val surface = FluidSurface()
        surface.update(FluidSimulation())
        val sink = CountingSink()
        surface.trace(sink)
        assertEquals(0, sink.rects + sink.polygons + sink.segments)
        assertEquals(0f, surface.coveredFraction(), 0f)
    }

    @Test
    fun `a full glass is covered edge to edge`() {
        val sim = FluidSimulation()
        sim.fillInstantly(1f)
        val surface = FluidSurface()
        surface.update(sim)
        assertTrue(surface.coveredFraction() > 0.97f)
    }

    @Test
    fun `resting water has a highlighted free surface`() {
        val sim = FluidSimulation()
        sim.fillInstantly(0.5f)
        val surface = FluidSurface()
        surface.update(sim)
        val sink = CountingSink()
        surface.trace(sink)
        assertTrue(sink.rects > 0)
        assertTrue(sink.polygons > 0)
        assertTrue("the water line should be highlighted", sink.segments > 10)
        // The liquid reaches the glass on both sides.
        assertTrue(sink.minX < -0.95f && sink.maxX > 0.95f)
    }
}
