package com.example.ui.components.fluid

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 2D particle-based liquid inside a circular container.
 *
 * Every particle is an individual body: it integrates gravity (and the device's own motion) on its
 * own, and only interacts with its immediate neighbours. Incompressibility, cohesion and the
 * free surface emerge from pairwise "double density relaxation" (Clavet, Beaudoin & Poulin 2005,
 * "Particle-based Viscoelastic Fluid Simulation"), so the water can slosh, splash, break into
 * droplets and merge back together instead of moving as one rigid lump.
 *
 * Coordinate space: the container is the unit disk centred at the origin, +x right, +y down
 * (screen space). Gravity is expressed in multiples of g along those axes.
 *
 * This class has no Android dependencies so it can be unit-tested on the JVM.
 */
class FluidSimulation(
    /** Distance between neighbouring particles at rest, in container radii. */
    val spacing: Float = DEFAULT_SPACING,
    seed: Int = 7,
) {
    /** Radius within which particles interact. */
    val interactionRadius: Float = spacing * KERNEL_SCALE

    /** Particle centres are kept inside this radius so the rendered surface meets the wall. */
    val boundaryRadius: Float = 1f - spacing * 0.5f

    private val random = Random(seed)

    /** Area one settled particle occupies (hexagonal cell, loosened by the measured packing). */
    private val particleArea: Float = SQRT3 / 2f * spacing * spacing * REST_PACKING

    /** Number of particles that fill the whole container at rest. */
    val fullCount: Int = particlesForLevel(1f)

    /** Array capacity; a little head-room above [fullCount] so a full container can still be poured into. */
    val capacity: Int = fullCount + fullCount / 8 + 8

    val x = FloatArray(capacity)
    val y = FloatArray(capacity)
    val vx = FloatArray(capacity)
    val vy = FloatArray(capacity)
    private val prevX = FloatArray(capacity)
    private val prevY = FloatArray(capacity)
    private val density = FloatArray(capacity)
    private val nearDensity = FloatArray(capacity)
    private val pressure = FloatArray(capacity)
    private val nearPressure = FloatArray(capacity)

    /** Number of live particles. Only indices `0 until count` are meaningful. */
    var count: Int = 0
        private set

    /** Effective acceleration acting on the liquid, in g, screen axes (+y is down the screen). */
    var gravityX: Float = 0f
    var gravityY: Float = 1f

    /** Number of particles the simulation is pouring in (or draining) towards. */
    val targetCount: Int
        get() = (pourTarget + volumeCorrection).coerceIn(if (pourTarget > 0) 1 else 0, capacity)

    /** Requested resting level as a fraction of the diameter. */
    var fillLevel: Float = 0f
        private set

    /** Particle count predicted for [fillLevel] by the packing model. */
    private var pourTarget = 0

    /** Closed-loop correction on top of [pourTarget], learned from the rendered volume. */
    private var volumeCorrection = 0

    /** Particles still to be added (+) or removed (−) silently inside the body of water. */
    private var silentPending = 0
    private var stepIndex = 0L

    private val restDensity: Float = computeRestDensity()

    private var accumulator = 0f
    private var flowBudget = 0f

    // Uniform grid for neighbour search; cell size == interaction radius.
    private val gridOrigin = -1f - interactionRadius
    private val gridDim = ceil((2f + 2f * interactionRadius) / interactionRadius).toInt() + 1
    private val cellHead = IntArray(gridDim * gridDim)
    private val cellNext = IntArray(capacity)

    // Neighbour pairs (i < j) found in the current step.
    private var pairCount = 0
    private var pairI = IntArray(capacity * 12)
    private var pairJ = IntArray(capacity * 12)
    private var pairQ = FloatArray(capacity * 12)
    private var pairNx = FloatArray(capacity * 12)
    private var pairNy = FloatArray(capacity * 12)

    /**
     * Fraction (0..1) of the container's diameter the water should rise to when at rest.
     * Changing it pours new particles in from the top or drains them from the surface.
     */
    fun setFillLevel(level: Float) {
        val newTarget = particlesForLevel(level)
        // The learned correction is roughly proportional to the amount of water.
        volumeCorrection = if (pourTarget > 0) (volumeCorrection.toLong() * newTarget / pourTarget).toInt() else 0
        fillLevel = level.coerceIn(0f, 1f)
        pourTarget = newTarget
    }

    /** Places particles at rest for [level] immediately (no pouring) and lets them settle. */
    fun fillInstantly(level: Float, settleSeconds: Float = 0.6f) {
        fillLevel = level.coerceIn(0f, 1f)
        pourTarget = particlesForLevel(level)
        volumeCorrection = 0
        silentPending = 0
        sleeping = false
        restSeconds = 0f
        val (lx, ly) = buildLattice(gravityX, gravityY, spacing)
        val n = targetCount.coerceAtMost(lx.size)
        for (i in 0 until n) {
            // Tiny jitter breaks perfect lattice symmetry so the liquid relaxes naturally.
            x[i] = lx[i] + (random.nextFloat() - 0.5f) * spacing * 0.05f
            y[i] = ly[i] + (random.nextFloat() - 0.5f) * spacing * 0.05f
            vx[i] = 0f
            vy[i] = 0f
        }
        count = n
        accumulator = 0f
        var t = 0f
        while (t < settleSeconds) {
            substep()
            t += DT
        }
        for (i in 0 until count) {
            vx[i] = 0f
            vy[i] = 0f
        }
    }

    /**
     * Keeps the visible amount of water true to [fillLevel]. Call periodically with the fraction
     * of the container the rendered liquid covers (see [FluidSurface.coveredFraction]). While the
     * water is calm, any mismatch is corrected by adding or removing particles deep inside the
     * body of water, which is invisible, unlike pouring.
     */
    fun calibrateVolume(coveredFraction: Float) {
        // A (nearly) full glass is already exact from the model; the last sliver of coverage at
        // the rim is not reachable, and chasing it would only over-pressurise the water.
        if (fillLevel <= 0f || fillLevel >= CALIBRATION_MAX_LEVEL) return
        if (count != targetCount || silentPending != 0) return
        if (meanSpeed() > CALM_SPEED) return
        val error = segmentAreaFraction(fillLevel) - coveredFraction
        if (abs(error) < CALIBRATION_TOLERANCE) return
        val maxStep = (fullCount * 0.03f).roundToInt().coerceAtLeast(1)
        var delta = (error * fullCount * CALIBRATION_GAIN).roundToInt().coerceIn(-maxStep, maxStep)
        if (delta == 0) delta = if (error > 0f) 1 else -1
        val limit = (fullCount * 0.2f).roundToInt()
        val newCorrection = (volumeCorrection + delta).coerceIn(-limit, limit)
        silentPending += newCorrection - volumeCorrection
        volumeCorrection = newCorrection
    }

    /** Mean particle speed, in container radii per second. */
    fun meanSpeed(): Float {
        if (count == 0) return 0f
        var sum = 0f
        for (i in 0 until count) sum += sqrt(vx[i] * vx[i] + vy[i] * vy[i])
        return sum / count
    }

    /**
     * Advances the simulation by [frameSeconds] of wall-clock time using a fixed internal step.
     *
     * Returns false while the water is asleep (completely still, with steady gravity), in which
     * case nothing moved and there is nothing new to draw.
     */
    fun step(frameSeconds: Float): Boolean {
        if (sleeping) {
            val dgx = gravityX - sleepGravityX
            val dgy = gravityY - sleepGravityY
            val disturbed = dgx * dgx + dgy * dgy > WAKE_GRAVITY_DELTA * WAKE_GRAVITY_DELTA ||
                count != targetCount || silentPending != 0 ||
                pendingShakeX * pendingShakeX + pendingShakeY * pendingShakeY > WAKE_GRAVITY_DELTA * WAKE_GRAVITY_DELTA
            if (!disturbed) return false
            sleeping = false
            // Preserve a short flick that ended before the sleeping gauge next requested a frame.
            if (dgx * dgx + dgy * dgy <= WAKE_GRAVITY_DELTA * WAKE_GRAVITY_DELTA) {
                for (i in 0 until count) {
                    vx[i] += pendingShakeX * GRAVITY_UNITS * 0.025f
                    vy[i] += pendingShakeY * GRAVITY_UNITS * 0.025f
                }
            }
            pendingShakeX = 0f
            pendingShakeY = 0f
            restSeconds = 0f
            accumulator = 0f
        }
        val frame = frameSeconds.coerceIn(0f, MAX_FRAME)
        accumulator = (accumulator + frame).coerceAtMost(MAX_FRAME)
        while (accumulator >= DT) {
            substep()
            accumulator -= DT
        }
        val atRest = count == targetCount && silentPending == 0 && meanSpeed() < SLEEP_SPEED
        restSeconds = if (atRest) restSeconds + frame else 0f
        if (restSeconds >= SLEEP_AFTER_SECONDS) {
            sleeping = true
            sleepGravityX = gravityX
            sleepGravityY = gravityY
            vx.fill(0f)
            vy.fill(0f)
        }
        return true
    }

    /** True while the water is completely still and the simulation is skipping work. */
    var sleeping: Boolean = false
        private set
    private var restSeconds = 0f
    private var pendingShakeX = 0f
    private var pendingShakeY = 0f

    fun updateGravity(x: Float, y: Float) {
        gravityX = x
        gravityY = y
        if (!sleeping) return
        val dx = x - sleepGravityX
        val dy = y - sleepGravityY
        if (dx * dx + dy * dy > pendingShakeX * pendingShakeX + pendingShakeY * pendingShakeY) {
            pendingShakeX = dx
            pendingShakeY = dy
        }
    }

    private var sleepGravityX = 0f
    private var sleepGravityY = 0f

    /**
     * Number of particles needed so the resting surface sits at [level] of the diameter.
     *
     * The rendered water is the particles' packed area plus a thin particle-free skin: the gap
     * between the outermost centres and the glass, and the margin above the top layer. So the
     * count is (segment area − skin) / area per particle.
     */
    fun particlesForLevel(level: Float): Int {
        val l = level.coerceIn(0f, 1f)
        if (l <= 0f) return 0
        val d = 1f - 2f * l // signed distance from centre to the surface chord
        val halfAngle = acos(d)
        val chord = 2f * sqrt((1f - d * d).coerceAtLeast(0f))
        val segmentArea = halfAngle - d * chord * 0.5f
        val skin = (1f - boundaryRadius) * 2f * halfAngle + spacing * SURFACE_OFFSET * chord
        return ((segmentArea - skin) / particleArea).roundToInt().coerceAtLeast(1)
    }

    private fun substep() {
        manageParticleCount()
        if (count == 0) return

        val gx = gravityX * GRAVITY_UNITS
        val gy = gravityY * GRAVITY_UNITS
        val drag = 1f - DRAG * DT

        // 1. Each particle feels the body force on its own and moves ballistically.
        for (i in 0 until count) {
            var nvx = (vx[i] + gx * DT) * drag
            var nvy = (vy[i] + gy * DT) * drag
            val speedSq = nvx * nvx + nvy * nvy
            if (speedSq > MAX_SPEED * MAX_SPEED) {
                val s = MAX_SPEED / sqrt(speedSq)
                nvx *= s
                nvy *= s
            }
            vx[i] = nvx
            vy[i] = nvy
            prevX[i] = x[i]
            prevY[i] = y[i]
            x[i] += nvx * DT
            y[i] += nvy * DT
        }

        // 2. Neighbour interactions keep the liquid incompressible and cohesive.
        findPairs()
        relaxDensity()

        // 3. The glass wall.
        collideWithContainer()

        // 4. Velocities follow from the corrected positions.
        val invDt = 1f / DT
        for (i in 0 until count) {
            vx[i] = (x[i] - prevX[i]) * invDt
            vy[i] = (y[i] - prevY[i]) * invDt
        }
        applyViscosity()
    }

    private fun manageParticleCount() {
        stepIndex++
        if (silentPending != 0) {
            if (stepIndex % SILENT_INTERVAL_STEPS == 0L) {
                val applied = if (silentPending > 0) insertInside() else removeInside()
                if (applied) {
                    silentPending -= silentPending.coerceIn(-1, 1)
                } else {
                    // Too little water to hide the change in (or no room left): fall back to
                    // pouring/draining at the surface, which is natural for a few drops.
                    silentPending = 0
                }
            }
            return
        }
        if (count == targetCount) {
            flowBudget = 0f
            return
        }
        // Pour/drain at a fixed volume rate so the speed doesn't depend on particle resolution.
        flowBudget = (flowBudget + fullCount * FLOW_RATE * DT).coerceAtMost(MAX_FLOW_BUDGET)
        while (flowBudget >= 1f) {
            val moved = when {
                count < targetCount && count < capacity -> spawnAtTop()
                count > targetCount -> { removeTopmost(); true }
                else -> false
            }
            if (!moved) break
            flowBudget -= 1f
        }
    }

    /**
     * Pours a new particle in from the side of the container opposite to gravity. Returns false
     * when the inlet is still occupied by the previous drops, so the stream never over-packs.
     */
    private fun spawnAtTop(): Boolean {
        val (gx, gy) = gravityDirection()
        val tx = -gy
        val ty = gx
        val lateral = ((count % 7) - 3) * 0.055f
        val inset = boundaryRadius - spacing
        val sx = -gx * inset + tx * lateral
        val sy = -gy * inset + ty * lateral
        val minDistSq = spacing * spacing * 0.8f
        for (k in (count - RECENT_SPAWN_CHECK).coerceAtLeast(0) until count) {
            val dx = x[k] - sx
            val dy = y[k] - sy
            if (dx * dx + dy * dy < minDistSq) return false
        }
        val i = count
        x[i] = sx
        y[i] = sy
        vx[i] = gx * 2.2f
        vy[i] = gy * 2.2f
        count++
        return true
    }

    /** A random particle well inside the liquid: the densest of a few random picks, or -1. */
    private fun randomSubmergedParticle(): Int {
        if (count < 8) return -1
        var best = -1
        var bestDensity = 0f
        repeat(SUBMERGED_SAMPLES) {
            val i = random.nextInt(count)
            if (density[i] > bestDensity) {
                bestDensity = density[i]
                best = i
            }
        }
        return best
    }

    /** Adds a particle next to a submerged one; the surrounding liquid absorbs it unseen. */
    private fun insertInside(): Boolean {
        if (count >= capacity) return false
        val j = randomSubmergedParticle()
        if (j < 0) return false
        val angle = random.nextFloat() * 6.2831855f
        val i = count
        x[i] = x[j] + kotlin.math.cos(angle) * spacing * 0.5f
        y[i] = y[j] + kotlin.math.sin(angle) * spacing * 0.5f
        vx[i] = vx[j]
        vy[i] = vy[j]
        density[i] = density[j]
        count++
        return true
    }

    /** Removes a submerged particle; its neighbours close the gap unseen. */
    private fun removeInside(): Boolean {
        val i = randomSubmergedParticle()
        if (i < 0) return false
        removeAt(i)
        return true
    }

    private fun removeAt(index: Int) {
        val last = count - 1
        x[index] = x[last]
        y[index] = y[last]
        vx[index] = vx[last]
        vy[index] = vy[last]
        density[index] = density[last]
        count = last
    }

    /** Removes the particle highest against gravity, i.e. drains from the surface. */
    private fun removeTopmost() {
        if (count == 0) return
        val (gx, gy) = gravityDirection()
        var best = 0
        var bestDepth = Float.MAX_VALUE
        for (i in 0 until count) {
            val depth = x[i] * gx + y[i] * gy
            if (depth < bestDepth) {
                bestDepth = depth
                best = i
            }
        }
        removeAt(best)
    }

    private fun findPairs() {
        cellHead.fill(-1)
        val inv = 1f / interactionRadius
        for (i in 0 until count) {
            val c = cellIndex(x[i], y[i], inv)
            cellNext[i] = cellHead[c]
            cellHead[c] = i
        }

        pairCount = 0
        val h = interactionRadius
        val hSq = h * h
        for (i in 0 until count) {
            val xi = x[i]
            val yi = y[i]
            val cx = cellCoord(xi, inv)
            val cy = cellCoord(yi, inv)
            for (oy in -1..1) {
                val ny = cy + oy
                if (ny < 0 || ny >= gridDim) continue
                for (ox in -1..1) {
                    val nx = cx + ox
                    if (nx < 0 || nx >= gridDim) continue
                    var j = cellHead[ny * gridDim + nx]
                    while (j != -1) {
                        if (j > i) {
                            var dx = x[j] - xi
                            var dy = y[j] - yi
                            var dSq = dx * dx + dy * dy
                            if (dSq < hSq) {
                                if (dSq < 1e-12f) {
                                    // Coincident particles: pick an arbitrary separation direction.
                                    dx = (random.nextFloat() - 0.5f) * 1e-3f
                                    dy = (random.nextFloat() - 0.5f) * 1e-3f
                                    dSq = dx * dx + dy * dy
                                }
                                val d = sqrt(dSq)
                                addPair(i, j, d / h, dx / d, dy / d)
                            }
                        }
                        j = cellNext[j]
                    }
                }
            }
        }
    }

    private fun addPair(i: Int, j: Int, q: Float, nx: Float, ny: Float) {
        if (pairCount == pairI.size) {
            val newSize = pairI.size * 2
            pairI = pairI.copyOf(newSize)
            pairJ = pairJ.copyOf(newSize)
            pairQ = pairQ.copyOf(newSize)
            pairNx = pairNx.copyOf(newSize)
            pairNy = pairNy.copyOf(newSize)
        }
        pairI[pairCount] = i
        pairJ[pairCount] = j
        pairQ[pairCount] = q
        pairNx[pairCount] = nx
        pairNy[pairCount] = ny
        pairCount++
    }

    private fun relaxDensity() {
        for (i in 0 until count) {
            density[i] = 0f
            nearDensity[i] = 0f
        }
        for (p in 0 until pairCount) {
            val a = 1f - pairQ[p]
            val a2 = a * a
            val a3 = a2 * a
            density[pairI[p]] += a2
            density[pairJ[p]] += a2
            nearDensity[pairI[p]] += a3
            nearDensity[pairJ[p]] += a3
        }
        for (i in 0 until count) {
            val p = STIFFNESS * (density[i] - restDensity)
            // Under-dense particles (surface, spray) only pull weakly: enough cohesion to form
            // droplets and a tidy surface, but not so much that the water behaves like jelly.
            pressure[i] = if (p < 0f) p * COHESION else p
            nearPressure[i] = NEAR_STIFFNESS * nearDensity[i]
        }
        val h = interactionRadius
        for (p in 0 until pairCount) {
            val i = pairI[p]
            val j = pairJ[p]
            val a = 1f - pairQ[p]
            val pr = (pressure[i] + pressure[j]) * 0.5f
            val npr = (nearPressure[i] + nearPressure[j]) * 0.5f
            val d = h * (pr * a + npr * a * a) * 0.5f
            val dx = pairNx[p] * d
            val dy = pairNy[p] * d
            x[i] -= dx
            y[i] -= dy
            x[j] += dx
            y[j] += dy
        }
    }

    private fun collideWithContainer() {
        val r = boundaryRadius
        val rSq = r * r
        for (i in 0 until count) {
            val px = x[i]
            val py = y[i]
            val dSq = px * px + py * py
            if (dSq > rSq) {
                val d = sqrt(dSq)
                val nx = px / d
                val ny = py / d
                x[i] = nx * r
                y[i] = ny * r
                // Wall friction: bleed a little of the tangential motion this step.
                val mx = x[i] - prevX[i]
                val my = y[i] - prevY[i]
                val normal = mx * nx + my * ny
                val tx = mx - normal * nx
                val ty = my - normal * ny
                x[i] -= tx * WALL_FRICTION
                y[i] -= ty * WALL_FRICTION
            }
        }
    }

    /** Damps relative motion of approaching neighbours (Clavet's linear + quadratic viscosity). */
    private fun applyViscosity() {
        for (p in 0 until pairCount) {
            val i = pairI[p]
            val j = pairJ[p]
            val nx = pairNx[p]
            val ny = pairNy[p]
            val u = (vx[i] - vx[j]) * nx + (vy[i] - vy[j]) * ny
            if (u > 0f) {
                val impulse = DT * (1f - pairQ[p]) * (VISCOSITY_LINEAR * u + VISCOSITY_QUADRATIC * u * u) * 0.5f
                val ix = nx * impulse
                val iy = ny * impulse
                vx[i] -= ix
                vy[i] -= iy
                vx[j] += ix
                vy[j] += iy
            }
        }
    }

    private fun gravityDirection(): Pair<Float, Float> {
        val len = sqrt(gravityX * gravityX + gravityY * gravityY)
        return if (len < 1e-4f) 0f to 1f else (gravityX / len) to (gravityY / len)
    }

    private fun cellCoord(v: Float, inv: Float): Int =
        floor((v - gridOrigin) * inv).toInt().coerceIn(0, gridDim - 1)

    private fun cellIndex(px: Float, py: Float, inv: Float): Int =
        cellCoord(py, inv) * gridDim + cellCoord(px, inv)

    /**
     * Hexagonal lattice of rest positions inside the container, sorted deepest-first along the
     * given gravity direction.
     */
    private fun buildLattice(gx: Float, gy: Float, spacing: Float): Pair<FloatArray, FloatArray> {
        val len = sqrt(gx * gx + gy * gy)
        val dx = if (len < 1e-4f) 0f else gx / len
        val dy = if (len < 1e-4f) 1f else gy / len
        // Build rows perpendicular to gravity in a local frame, then rotate into screen space.
        val rowStep = spacing * SQRT3 / 2f
        val r = boundaryRadius
        val rows = ceil(r / rowStep).toInt()
        val cols = ceil(r / spacing).toInt() + 1
        val points = ArrayList<FloatArray>()
        for (row in -rows..rows) {
            val v = row * rowStep // along gravity
            val offset = if (row and 1 == 0) 0f else spacing * 0.5f
            for (col in -cols..cols) {
                val u = col * spacing + offset // along the surface
                if (u * u + v * v <= r * r) {
                    // u along tangent (-dy, dx), v along gravity (dx, dy)
                    points.add(floatArrayOf(-dy * u + dx * v, dx * u + dy * v, v))
                }
            }
        }
        points.sortByDescending { it[2] }
        val xs = FloatArray(points.size) { points[it][0] }
        val ys = FloatArray(points.size) { points[it][1] }
        return xs to ys
    }

    /** Density a particle sees in a perfect hexagonal lattice at [spacing]. */
    private fun computeRestDensity(): Float {
        val h = interactionRadius
        val rowStep = spacing * SQRT3 / 2f
        val range = ceil(h / rowStep).toInt() + 1
        var sum = 0f
        for (row in -range..range) {
            val v = row * rowStep
            val offset = if (row and 1 == 0) 0f else spacing * 0.5f
            for (col in -range * 2..range * 2) {
                val u = col * spacing + offset
                val d = sqrt(u * u + v * v)
                if (d > 1e-6f && d < h) {
                    val a = 1f - d / h
                    sum += a * a
                }
            }
        }
        return sum
    }

    companion object {
        const val DEFAULT_SPACING = 0.08f

        /** Fixed simulation step (seconds). */
        const val DT = 1f / 240f
        private const val MAX_FRAME = 1f / 20f

        private const val KERNEL_SCALE = 2.1f
        private const val SQRT3 = 1.7320508f

        /** Container radii per second² for 1 g. Tuned for a ~3.5 cm on-screen glass. */
        const val GRAVITY_UNITS = 16f
        private const val MAX_SPEED = 9f

        private const val STIFFNESS = 0.1f
        private const val NEAR_STIFFNESS = 0.18f
        private const val COHESION = 0.25f
        private const val VISCOSITY_LINEAR = 2f
        private const val VISCOSITY_QUADRATIC = 0.3f
        private const val WALL_FRICTION = 0.01f

        /** Linear drag (1/s): the slow energy loss of a small glass that lets sloshing die out. */
        private const val DRAG = 0.7f

        /** Area a settled particle occupies relative to a perfect hexagonal lattice (measured). */
        private const val REST_PACKING = 1.12f

        /** Thickness (in spacings) of the particle-free skin above the top layer of particles. */
        private const val SURFACE_OFFSET = 0.3f

        /** Volume calibration only runs when the water is this calm (radii per second). */
        private const val CALM_SPEED = 0.06f
        private const val CALIBRATION_TOLERANCE = 0.006f
        private const val CALIBRATION_GAIN = 0.6f
        private const val CALIBRATION_MAX_LEVEL = 0.97f
        private const val SILENT_INTERVAL_STEPS = 6L
        private const val SUBMERGED_SAMPLES = 12

        /** Sleep once the mean speed has stayed below this (radii/s) for a while. */
        private const val SLEEP_SPEED = 0.01f
        private const val SLEEP_AFTER_SECONDS = 1f

        /** Change in gravity (in g) that wakes a sleeping glass. */
        private const val WAKE_GRAVITY_DELTA = 0.02f

        /** Fraction of a full container poured in (or drained) per second, at most. */
        private const val FLOW_RATE = 0.35f
        private const val MAX_FLOW_BUDGET = 3f
        private const val RECENT_SPAWN_CHECK = 8

        /** Fraction of the unit disk below a horizontal chord at [level] of the diameter. */
        fun segmentAreaFraction(level: Float): Float {
            val d = 1f - 2f * level.coerceIn(0f, 1f)
            val area = acos(d) - d * sqrt((1f - d * d).coerceAtLeast(0f))
            return (area / PI).toFloat()
        }
    }
}
