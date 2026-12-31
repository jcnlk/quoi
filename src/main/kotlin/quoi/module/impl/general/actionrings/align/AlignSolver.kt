package quoi.module.impl.general.actionrings.align

import net.minecraft.util.Mth
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToLong

/**
 * modified BlackAddons (PolyForm Strict 1.0.0, used with permission)
 * copyright (c) 2026, BlackAddons Team
 * original: https://github.com/BlackAddons/mod/blob/main/addons/cheat/core/src/main/kotlin/org/blackaddons/cheat/actions/AlignSolver.kt
 */
object AlignSolver {
    /**
     * Vanilla zeroes x/z velocity below this squared speed
     */
    const val CUTOFF_SQR = 9.0E-6

    private const val DEG_TO_RAD = 0.017453292f

    /**
     * Smallest yaw change that still moves the sine table index
     */
    private const val TABLE_STEP = 360f / 65536f
    private const val SEARCH_RADIUS = 4
    private const val CUTOFF_PASSES = 4
    private const val SETTLE_LIMIT = 400

    /**
     * [turn] is how far the look is turned from the movement direction
     */
    enum class Key(val turn: Float) {
        FORWARD(0f),
        LEFT(90f),
        RIGHT(-90f),
        BACKWARD(180f),
    }

    data class Push(val yaw: Float, val key: Key)

    data class Model(val accel: Double, val speedFactor: Double, val drag: Double) {
        val keep: Double get() = speedFactor * drag
    }

    /**
     * [step] 0 allows any yaw. [turnKeys] lets strafe and back keys move so the look turns less
     */
    data class Grid(val from: Float, val step: Float, val turnKeys: Boolean)

    data class Plan(val first: Push, val second: Push?, val error: Double)

    class Body(var x: Double, var z: Double, var vx: Double, var vz: Double) {
        val speedSqr: Double get() = vx * vx + vz * vz

        fun tick(push: Push?, model: Model) {
            if (speedSqr < CUTOFF_SQR) {
                vx = 0.0
                vz = 0.0
            }
            if (push != null) {
                vx += pushX(push, model.accel)
                vz += pushZ(push, model.accel)
            }
            x += vx
            z += vz
            vx = vx * model.speedFactor * model.drag
            vz = vz * model.speedFactor * model.drag
        }

        fun settle(model: Model): Body {
            var ticks = 0
            while (speedSqr >= CUTOFF_SQR && ticks++ < SETTLE_LIMIT) tick(null, model)
            return this
        }

        fun copy() = Body(x, z, vx, vz)
    }

    fun restPoint(body: Body, model: Model): Pair<Double, Double> {
        val rest = body.copy().settle(model)
        return rest.x to rest.z
    }

    fun landing(body: Body, model: Model, first: Push?, second: Push?): Pair<Double, Double> {
        val sim = body.copy()
        sim.tick(first, model)
        if (second != null) sim.tick(second, model)
        sim.settle(model)
        return sim.x to sim.z
    }

    /**
     * Without the cutoff the rest point is `position + (velocity + accel * sum(units)) / (1 - keep)`
     */
    fun owed(body: Body, aimX: Double, aimZ: Double, model: Model): Pair<Double, Double> {
        val moving = body.speedSqr >= CUTOFF_SQR
        val vx = if (moving) body.vx else 0.0
        val vz = if (moving) body.vz else 0.0
        val k = 1.0 - model.keep
        return ((aimX - body.x) * k - vx) / model.accel to ((aimZ - body.z) * k - vz) / model.accel
    }

    fun solve(body: Body, tx: Double, tz: Double, model: Model, grid: Grid): Plan {
        val single = solveSingle(body, tx, tz, model, grid)
        val pair = listOf(1, -1).map { solvePair(body, tx, tz, model, grid, it) }.minBy { it.error }
        return if (single.error <= pair.error) single else pair
    }

    fun correctSecond(body: Body, tx: Double, tz: Double, model: Model, planned: Push, grid: Grid): Push {
        val corrected = solveSingle(body, tx, tz, model, grid)
        val plannedError = error(body, model, planned, null, tx, tz)
        return if (corrected.error < plannedError) corrected.first else planned
    }

    fun heading(moveYaw: Float, grid: Grid): Push {
        val keys = if (grid.turnKeys) Key.entries else listOf(Key.FORWARD)
        val key = keys.minBy { abs(Mth.wrapDegrees(moveYaw + it.turn - grid.from)) }
        val look = grid.from + Mth.wrapDegrees(moveYaw + key.turn - grid.from)
        return Push(onGrid(look, grid), key)
    }

    /**
     * Forward at yaw y moves along (-sin y, cos y)
     */
    fun yawOf(x: Double, z: Double): Float = Math.toDegrees(atan2(-x, z)).toFloat()

    /**
     * Same operation order as Entity.getInputVector
     */
    fun pushX(push: Push, accel: Double): Double {
        val sin = Mth.sin((push.yaw * DEG_TO_RAD).toDouble()).toDouble()
        val cos = Mth.cos((push.yaw * DEG_TO_RAD).toDouble()).toDouble()
        return when (push.key) {
            Key.FORWARD -> 0.0 * cos - accel * sin
            Key.BACKWARD -> 0.0 * cos - -accel * sin
            Key.LEFT -> accel * cos - 0.0 * sin
            Key.RIGHT -> -accel * cos - 0.0 * sin
        }
    }

    fun pushZ(push: Push, accel: Double): Double {
        val sin = Mth.sin((push.yaw * DEG_TO_RAD).toDouble()).toDouble()
        val cos = Mth.cos((push.yaw * DEG_TO_RAD).toDouble()).toDouble()
        return when (push.key) {
            Key.FORWARD -> accel * cos + 0.0 * sin
            Key.BACKWARD -> -accel * cos + 0.0 * sin
            Key.LEFT -> 0.0 * cos + accel * sin
            Key.RIGHT -> 0.0 * cos + -accel * sin
        }
    }

    private fun solveSingle(body: Body, tx: Double, tz: Double, model: Model, grid: Grid): Plan {
        var push = heading(0f, grid)
        var aimX = tx
        var aimZ = tz
        repeat(CUTOFF_PASSES) {
            val (rx, rz) = owed(body, aimX, aimZ, model)
            push = heading(yawOf(rx, rz), grid)
            val (lx, lz) = landing(body, model, push, null)
            aimX += tx - lx
            aimZ += tz - lz
        }

        var best = Plan(push, null, Double.MAX_VALUE)
        for (i in -SEARCH_RADIUS..SEARCH_RADIUS) {
            val candidate = shifted(push, i, grid)
            val err = error(body, model, candidate, null, tx, tz)
            if (err < best.error) best = Plan(candidate, null, err)
        }
        return best
    }

    // two unit pushes that add up to the owed vector R sit at angle(R) +- acos(|R| / 2); sign picks the mirror
    private fun solvePair(body: Body, tx: Double, tz: Double, model: Model, grid: Grid, sign: Int): Plan {
        var first = heading(0f, grid)
        var second = first
        var aimX = tx
        var aimZ = tz
        repeat(CUTOFF_PASSES) {
            val (rx, rz) = owed(body, aimX, aimZ, model)
            val toward = yawOf(rx, rz)
            val spread = sign * Math.toDegrees(acos((hypot(rx, rz) / 2.0).coerceAtMost(1.0))).toFloat()
            first = heading(toward + spread, grid)
            second = heading(toward - spread, grid.copy(from = first.yaw))
            val (lx, lz) = landing(body, model, first, second)
            aimX += tx - lx
            aimZ += tz - lz
        }

        var best = Plan(first, second, Double.MAX_VALUE)
        for (i in -SEARCH_RADIUS..SEARCH_RADIUS) {
            val push1 = shifted(first, i, grid)
            // the second look is sent after the first one, so its grid starts there
            val secondGrid = grid.copy(from = push1.yaw)
            val base2 = Push(onGrid(second.yaw, secondGrid), second.key)
            for (j in -SEARCH_RADIUS..SEARCH_RADIUS) {
                val push2 = shifted(base2, j, secondGrid)
                val err = error(body, model, push1, push2, tx, tz)
                if (err < best.error) best = Plan(push1, push2, err)
            }
        }
        return best
    }

    private fun error(body: Body, model: Model, first: Push?, second: Push?, tx: Double, tz: Double): Double {
        val (x, z) = landing(body, model, first, second)
        return hypot(x - tx, z - tz)
    }

    private fun shifted(push: Push, steps: Int, grid: Grid): Push {
        val step = if (grid.step > 0f) grid.step else TABLE_STEP
        return Push(onGrid(push.yaw + steps * step, grid), push.key)
    }

    private fun onGrid(yaw: Float, grid: Grid): Float {
        if (grid.step <= 0f) return yaw
        return (grid.from + ((yaw - grid.from) / grid.step).roundToLong() * grid.step.toDouble()).toFloat()
    }
}
