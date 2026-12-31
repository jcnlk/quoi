package quoi.module.impl.general.actionrings.align

import net.minecraft.client.player.LocalPlayer
import net.minecraft.util.Mth
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec2
import quoi.QuoiMod.mc
import quoi.api.input.MutableInput
import quoi.api.world.Direction
import quoi.module.impl.general.actionrings.align.AlignSolver.Body
import quoi.module.impl.general.actionrings.align.AlignSolver.Grid
import quoi.module.impl.general.actionrings.align.AlignSolver.Key
import quoi.module.impl.general.actionrings.align.AlignSolver.Model
import quoi.module.impl.general.actionrings.align.AlignSolver.Push
import quoi.utils.skyblock.player.RotationUtils
import kotlin.math.abs
import kotlin.math.min

/**
 * Runs in the movement input event so the yaw and keys apply in the same tick
 */
class AlignController(
    targetX: Double,
    targetZ: Double,
    tolerance: Double,
    private val timeoutTicks: Int,
    private val silent: Boolean,
    private val lookAfter: Direction?,
) {
    enum class Result { RUNNING, DONE, FAILED }

    private val planner = AlignPlanner(targetX, targetZ, tolerance)
    private var ticks = 0
    private var sentYaw: Float? = null

    var failReason: String? = null
        private set

    fun tick(player: LocalPlayer, input: MutableInput): Result {
        input.stop()
        input.jump = false
        input.shift = false
        input.sprint = false

        if (++ticks > timeoutTicks) return fail("timed out")
        if (player.isPassenger || player.isFallFlying || player.abilities.flying) return fail("not walking")
        if (player.isInWater || player.isInLava || player.onClimbable()) return fail("not on solid ground")
        if (player.isUsingItem) return fail("using an item")

        holdDirection(player)

        if (!player.onGround()) return Result.RUNNING
        if (player.isSprinting) player.isSprinting = false
        // crouching slows the push; release sneak and wait for the pose to change
        if (player.isMovingSlowly) return Result.RUNNING

        val body = Body(player.x, player.z, player.deltaMovement.x, player.deltaMovement.z)
        return when (val step = planner.next(body, groundModel(player), grid(player))) {
            is AlignPlanner.Step.Move -> {
                apply(player, input, step.push)
                Result.RUNNING
            }

            AlignPlanner.Step.Wait -> Result.RUNNING
            AlignPlanner.Step.Done -> finish(player)
            is AlignPlanner.Step.Fail -> fail(step.reason)
        }
    }

    fun release() {
        sentYaw = null
    }

    private fun finish(player: LocalPlayer): Result {
        lookAfter?.let {
            player.yRot = it.yaw
            player.yHeadRot = it.yaw
            player.xRot = it.pitch
        }
        return Result.DONE
    }

    private fun fail(reason: String): Result {
        failReason = reason
        return Result.FAILED
    }

    private fun apply(player: LocalPlayer, input: MutableInput, push: Push) {
        when (push.key) {
            Key.FORWARD -> input.forward = true
            Key.BACKWARD -> input.backward = true
            Key.LEFT -> input.left = true
            Key.RIGHT -> input.right = true
        }
        sentYaw = push.yaw
        holdDirection(player)
    }

    // movement uses this yaw in the same tick: silently through RotationUtils, otherwise by turning the camera
    private fun holdDirection(player: LocalPlayer) {
        val yaw = sentYaw ?: return
        if (silent) {
            RotationUtils.serverDirection = Direction(yaw, player.xRot)
        } else {
            player.yRot = yaw
            player.yHeadRot = yaw
        }
    }

    private fun grid(player: LocalPlayer): Grid {
        val from = sentYaw ?: player.yRot
        return Grid(from, Direction.mouseStep().toFloat(), turnKeys = silent)
    }

    companion object {

        /**
         * Same as LocalPlayer.modifyInput
         */
        val keyImpulse: Float by lazy {
            val scaled = Vec2(0f, 1f).normalized().scale(0.98f)
            val length = scaled.length()
            val unit = scaled.scale(1f / length)
            val ax = abs(unit.x)
            val ay = abs(unit.y)
            val ratio = if (ay > ax) ax / ay else ay / ax
            val toSquare = Mth.sqrt(1f + ratio * ratio)
            unit.scale(min(length * toSquare, 1f)).y
        }

        /**
         * Same values as travelInAir
         */
        fun groundModel(player: LocalPlayer): Model {
            val level = player.level()
            val below = player.blockPosBelowThatAffectsMyMovement
            val blockFriction = level.getBlockState(below).block.friction
            val frictionModifier = player.getAttributeValue(Attributes.FRICTION_MODIFIER).toFloat()
            val friction = modifiedFriction(blockFriction, frictionModifier)
            val airDrag = modifiedFriction(0.91f, player.getAttributeValue(Attributes.AIR_DRAG_MODIFIER).toFloat())
            val drag = friction * airDrag

            val speed = player.speed
            val frictionSpeed = if (friction > 0.6f) speed * (0.21600002f / (friction * friction * friction)) else speed
            val accel = keyImpulse.toDouble() * frictionSpeed.toDouble()

            return Model(accel, blockSpeedFactor(player).toDouble(), drag.toDouble())
        }

        private fun modifiedFriction(friction: Float, modifier: Float): Float =
            (1f - (1f - friction) * modifier).coerceIn(0f, 1f)

        private fun blockSpeedFactor(player: LocalPlayer): Float {
            val level = player.level()
            val inside = level.getBlockState(player.blockPosition())
            val insideFactor = inside.block.speedFactor
            val inFluidColumn = inside.`is`(Blocks.WATER) || inside.`is`(Blocks.BUBBLE_COLUMN)
            val raw = if (!inFluidColumn && insideFactor.toDouble() == 1.0) {
                level.getBlockState(player.blockPosBelowThatAffectsMyMovement).block.speedFactor
            } else insideFactor
            val efficiency = player.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY).toFloat()
            return Mth.lerp(efficiency, raw, 1f)
        }
    }
}
