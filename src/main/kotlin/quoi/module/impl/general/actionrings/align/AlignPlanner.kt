package quoi.module.impl.general.actionrings.align

import quoi.module.impl.general.actionrings.align.AlignSolver.Body
import quoi.module.impl.general.actionrings.align.AlignSolver.Grid
import quoi.module.impl.general.actionrings.align.AlignSolver.Model
import quoi.module.impl.general.actionrings.align.AlignSolver.Plan
import quoi.module.impl.general.actionrings.align.AlignSolver.Push
import kotlin.math.hypot

/**
 * Has no game state so it can be tested
 */
class AlignPlanner(private val targetX: Double, private val targetZ: Double, private val tolerance: Double) {
    sealed interface Step {
        data class Move(val push: Push) : Step
        data object Wait : Step
        data object Done : Step
        data class Fail(val reason: String) : Step
    }

    private var plan: Plan? = null
    private var stage = 0
    private var settleTicks = 0
    private var attempts = 0

    fun next(body: Body, model: Model, grid: Grid): Step {
        plan?.let { return runPlan(body, model, grid, it) }

        val (restX, restZ) = AlignSolver.restPoint(body, model)
        if (hypot(targetX - restX, targetZ - restZ) <= tolerance) {
            return if (body.speedSqr < AlignSolver.CUTOFF_SQR) Step.Done else Step.Wait
        }

        val (rx, rz) = AlignSolver.owed(body, targetX, targetZ, model)
        val reach = hypot(rx, rz)
        val solution = if (reach <= 2.0) AlignSolver.solve(body, targetX, targetZ, model, grid) else null

        // out of reach for two ticks, or the plan misses while still far: one more step towards the target
        if (solution == null || (solution.error > tolerance && reach > 1.0)) {
            val toward = AlignSolver.yawOf(targetX - restX, targetZ - restZ)
            return Step.Move(AlignSolver.heading(toward, grid))
        }

        if (attempts++ >= MAX_ATTEMPTS) return Step.Fail("could not reach the target")
        plan = solution
        stage = 0
        return runPlan(body, model, grid, solution)
    }

    private fun runPlan(body: Body, model: Model, grid: Grid, current: Plan): Step {
        when (stage) {
            0 -> {
                stage = if (current.second != null) 1 else 2
                settleTicks = 0
                return Step.Move(current.first)
            }

            1 -> {
                stage = 2
                // re-plan the second push from the real state, so a small drift after the first one is absorbed
                return Step.Move(AlignSolver.correctSecond(body, targetX, targetZ, model, current.second!!, grid))
            }

            else -> {
                if (body.speedSqr >= AlignSolver.CUTOFF_SQR && ++settleTicks < SETTLE_TICKS) return Step.Wait
                plan = null
                if (hypot(targetX - body.x, targetZ - body.z) <= tolerance) return Step.Done
                // knockback, lag or a collision moved the player: plan again from here
                return next(body, model, grid)
            }
        }
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
        const val SETTLE_TICKS = 40
    }
}
