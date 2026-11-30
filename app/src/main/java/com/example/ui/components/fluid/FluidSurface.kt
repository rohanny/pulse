package com.example.ui.components.fluid

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Turns the particle cloud of a [FluidSimulation] into a smooth liquid outline (metaballs).
 *
 * Each particle splats a soft kernel into a scalar field on a regular grid; the liquid is the
 * region where the field exceeds [THRESHOLD]. The iso-contour is traced with marching squares
 * (linear interpolation along cell edges), which gives a crisp, smooth surface on every API level.
 * Isolated particles show up as droplets, while dense regions merge into one body of water.
 *
 * Output goes to a [ContourSink] in container coordinates (unit disk, +y down), so this class
 * stays free of Android dependencies.
 */
class FluidSurface(
    /** Number of grid cells across the container's diameter. */
    val resolution: Int = 80,
) {
    interface ContourSink {
        /** A run of grid cells that are completely inside the liquid. */
        fun rect(left: Float, top: Float, right: Float, bottom: Float)

        /** A convex polygon covering the liquid part of a boundary cell. */
        fun polygon(xs: FloatArray, ys: FloatArray, size: Int)

        /** A piece of the free surface (liquid/air boundary) away from the container wall. */
        fun surfaceSegment(x0: Float, y0: Float, x1: Float, y1: Float)
    }

    private val extent = EXTENT
    private val nodes = resolution + 1
    private val cell = 2f * extent / resolution
    private val field = FloatArray(nodes * nodes)

    private val polyX = FloatArray(8)
    private val polyY = FloatArray(8)
    private val polyEdge = BooleanArray(8)

    /** Rebuilds the scalar field from the simulation's current particle positions. */
    fun update(sim: FluidSimulation) {
        field.fill(0f)
        val radius = sim.spacing * SPLAT_SCALE
        val rSq = radius * radius
        val invRSq = 1f / rSq
        val reach = ceil(radius / cell).toInt()
        for (p in 0 until sim.count) {
            val px = sim.x[p]
            val py = sim.y[p]
            val ci = floor((px + extent) / cell).toInt()
            val cj = floor((py + extent) / cell).toInt()
            val i0 = (ci - reach + 1).coerceAtLeast(0)
            val i1 = (ci + reach).coerceAtMost(nodes - 1)
            val j0 = (cj - reach + 1).coerceAtLeast(0)
            val j1 = (cj + reach).coerceAtMost(nodes - 1)
            for (j in j0..j1) {
                val dy = -extent + j * cell - py
                val dySq = dy * dy
                if (dySq >= rSq) continue
                val row = j * nodes
                for (i in i0..i1) {
                    val dx = -extent + i * cell - px
                    val dSq = dx * dx + dySq
                    if (dSq < rSq) {
                        val a = 1f - dSq * invRSq
                        field[row + i] += a * a * a
                    }
                }
            }
        }
    }

    /** Field value at a container-space point (bilinear); handy for tests and probes. */
    fun sample(px: Float, py: Float): Float {
        val fx = ((px + extent) / cell).coerceIn(0f, resolution - 1e-4f)
        val fy = ((py + extent) / cell).coerceIn(0f, resolution - 1e-4f)
        val i = fx.toInt()
        val j = fy.toInt()
        val tx = fx - i
        val ty = fy - j
        val a = field[j * nodes + i]
        val b = field[j * nodes + i + 1]
        val c = field[(j + 1) * nodes + i]
        val d = field[(j + 1) * nodes + i + 1]
        return (a + (b - a) * tx) + ((c + (d - c) * tx) - (a + (b - a) * tx)) * ty
    }

    /**
     * Fraction of the container (unit disk) covered by liquid, estimated from grid nodes.
     * Independent of where the water is, so it measures volume even while it sloshes.
     */
    fun coveredFraction(): Float {
        var inside = 0
        var total = 0
        for (j in 0 until nodes) {
            val py = -extent + j * cell
            for (i in 0 until nodes) {
                val px = -extent + i * cell
                if (px * px + py * py <= 1f) {
                    total++
                    if (field[j * nodes + i] >= THRESHOLD) inside++
                }
            }
        }
        return if (total == 0) 0f else inside.toFloat() / total
    }

    /**
     * Emits the liquid region to [sink]. Surface segments closer to the wall than
     * [wallMargin] (container radii) are skipped so only the free surface is highlighted.
     */
    fun trace(sink: ContourSink, wallMargin: Float = 0.06f) {
        val t = THRESHOLD
        val wallLimit = 1f - wallMargin
        val wallLimitSq = wallLimit * wallLimit
        for (j in 0 until resolution) {
            val top = -extent + j * cell
            val bottom = top + cell
            var runStart = -1
            for (i in 0 until resolution) {
                val v0 = field[j * nodes + i]
                val v1 = field[j * nodes + i + 1]
                val v2 = field[(j + 1) * nodes + i + 1]
                val v3 = field[(j + 1) * nodes + i]
                val in0 = v0 >= t
                val in1 = v1 >= t
                val in2 = v2 >= t
                val in3 = v3 >= t
                val left = -extent + i * cell
                val right = left + cell

                if (in0 && in1 && in2 && in3) {
                    if (runStart < 0) runStart = i
                    continue
                }
                if (runStart >= 0) {
                    sink.rect(-extent + runStart * cell, top, left, bottom)
                    runStart = -1
                }
                if (!in0 && !in1 && !in2 && !in3) continue

                // Walk the cell's corners clockwise (TL, TR, BR, BL), inserting edge crossings.
                var n = 0
                if (in0) n = put(n, left, top, false)
                if (in0 != in1) n = put(n, left + cell * lerpT(v0, v1, t), top, true)
                if (in1) n = put(n, right, top, false)
                if (in1 != in2) n = put(n, right, top + cell * lerpT(v1, v2, t), true)
                if (in2) n = put(n, right, bottom, false)
                if (in2 != in3) n = put(n, right - cell * lerpT(v2, v3, t), bottom, true)
                if (in3) n = put(n, left, bottom, false)
                if (in3 != in0) n = put(n, left, bottom - cell * lerpT(v3, v0, t), true)

                sink.polygon(polyX, polyY, n)

                // Consecutive edge crossings in the walk are pieces of the liquid outline.
                for (k in 0 until n) {
                    val k2 = (k + 1) % n
                    if (polyEdge[k] && polyEdge[k2]) {
                        val mx = (polyX[k] + polyX[k2]) * 0.5f
                        val my = (polyY[k] + polyY[k2]) * 0.5f
                        if (mx * mx + my * my < wallLimitSq) {
                            sink.surfaceSegment(polyX[k], polyY[k], polyX[k2], polyY[k2])
                        }
                    }
                }
            }
            if (runStart >= 0) {
                sink.rect(-extent + runStart * cell, top, -extent + resolution * cell, bottom)
            }
        }
    }

    private fun put(n: Int, px: Float, py: Float, edge: Boolean): Int {
        polyX[n] = px
        polyY[n] = py
        polyEdge[n] = edge
        return n + 1
    }

    private fun lerpT(a: Float, b: Float, t: Float): Float {
        val d = b - a
        return if (d == 0f) 0.5f else ((t - a) / d).coerceIn(0f, 1f)
    }

    companion object {
        /** The grid spans slightly beyond the unit disk so the contour can reach past the wall. */
        const val EXTENT = 1.1f

        /** Splat radius as a multiple of particle spacing. */
        const val SPLAT_SCALE = 1.9f

        /** Iso-level of the liquid surface; an isolated particle renders as a drop ~0.75 spacing in radius. */
        const val THRESHOLD = 0.6f
    }
}
