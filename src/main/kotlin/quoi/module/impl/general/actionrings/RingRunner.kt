package quoi.module.impl.general.actionrings

import kotlinx.coroutines.launch
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.BlockCollisions
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import quoi.api.events.KeyEvent
import quoi.api.input.MutableInput
import quoi.api.world.Direction
import quoi.module.impl.general.actionrings.align.AlignController
import quoi.utils.ChatUtils.modMessage
import quoi.utils.Shortcuts
import quoi.utils.rad
import quoi.utils.skyblock.player.MovementUtils
import quoi.utils.skyblock.player.RotationUtils
import quoi.utils.skyblock.player.RotationUtils.rotateSmoothly
import kotlin.math.cos
import kotlin.math.sin

object RingRunner : Shortcuts {
    private data class Walk(val yaw: Float, val sprint: Boolean, val look: Boolean, val jump: Boolean, var ticks: Int)

    private var align: AlignController? = null
    private var walk: Walk? = null

    private var sneakTicks = 0
    private var edgeSneakTicks = 0
    private var jumpTicks = 0
    private var edgeTicks = 0
    private var edgeSupported = false
    private var brakeTicks = 0
    private var holdTicks = 0
    private var lastKeys = 0

    val busy: Boolean
        get() = align != null || jumpTicks > 0 || brakeTicks > 0 || holdTicks > 0

    val active: Boolean
        get() = busy || walk != null || sneakTicks != 0 || edgeSneakTicks != 0 || edgeTicks > 0

    fun align(x: Double, z: Double, look: Direction?) {
        walk = null
        brakeTicks = 0
        holdTicks = 0
        align = AlignController(x, z, ALIGN_TOLERANCE, ALIGN_TIMEOUT, ActionRings.silent, look)
    }

    fun walk(yaw: Float, sprint: Boolean, look: Boolean, jump: Boolean, ticks: Int) {
        brakeTicks = 0
        holdTicks = 0
        if (look) {
            player.yRot = yaw
            player.yHeadRot = yaw
        }
        walk = Walk(yaw, sprint, look, jump, if (ticks > 0) ticks else HOLD)
    }

    fun turn(yaw: Float, pitch: Float, duration: Float) {
        ActionRings.asyncScope.launch { player.rotateSmoothly(yaw, pitch, duration) }
    }

    fun sneak(ticks: Int) {
        sneakTicks = if (ticks > 0) ticks else HOLD
    }

    fun edgeSneak(ticks: Int) {
        edgeSneakTicks = if (ticks > 0) ticks else HOLD
    }

    fun unsneak() {
        sneakTicks = 0
        edgeSneakTicks = 0
    }

    fun jump(waitTicks: Int) {
        jumpTicks = waitTicks.coerceAtLeast(1)
    }

    fun edgeJump(ticks: Int) {
        edgeTicks = ticks.coerceAtLeast(1)
        edgeSupported = false
    }

    fun stop(brake: Boolean, hold: Int) {
        clearMovement()
        if (brake) brakeTicks = MAX_BRAKE_TICKS
        holdTicks = hold
    }

    fun reset() {
        clearMovement()
        brakeTicks = 0
        holdTicks = 0
    }

    private fun clearMovement() {
        align?.release()
        align = null
        walk = null
        sneakTicks = 0
        edgeSneakTicks = 0
        jumpTicks = 0
        edgeTicks = 0
    }

    fun onInput(event: KeyEvent.Input) {
        val raw = event.clientInput
        val keys = (if (raw.forward()) 1 else 0) or (if (raw.backward()) 2 else 0) or (if (raw.left()) 4 else 0) or
            (if (raw.right()) 8 else 0) or (if (raw.jump()) 16 else 0)
        // only a key pressed after the action started counts, so walking into a ring while holding W is fine
        val pressed = keys and lastKeys.inv()
        lastKeys = keys
        if (!active) return
        val input = event.input

        if (pressed != 0 && ActionRings.cancelOnInput &&
            (align != null || walk != null || brakeTicks > 0 || sneakTicks != 0 || edgeSneakTicks != 0)
        ) {
            reset()
            modMessage("&7Action Rings stopped by movement input.")
            return
        }

        if (sneakTicks != 0) {
            input.shift = true
            if (sneakTicks > 0) sneakTicks--
        }

        align?.let { controller ->
            val result = controller.tick(player, input)
            if (result != AlignController.Result.RUNNING) {
                controller.release()
                align = null
                if (result == AlignController.Result.FAILED) modMessage("&cAlign failed: ${controller.failReason}.")
            }
            return
        }

        if (brakeTicks > 0) {
            brakeTicks--
            if (!brake(input)) brakeTicks = 0
            return
        }

        if (holdTicks > 0) {
            holdTicks--
            input.stop()
            input.jump = false
            input.sprint = false
            return
        }

        walk?.let { tickWalk(it, input) }

        if (jumpTicks > 0) {
            if (player.onGround()) {
                input.jump = true
                jumpTicks = 0
            } else jumpTicks--
        }

        if (edgeTicks > 0) {
            edgeTicks--
            if (edgeJump(input)) edgeTicks = 0
        }

        if (edgeSneakTicks != 0) {
            // sneaking would keep an edge jump from reaching the edge
            if (edgeTicks == 0 && leavesEdge(input)) input.shift = true
            if (edgeSneakTicks > 0) edgeSneakTicks--
        }
    }

    private fun tickWalk(state: Walk, input: MutableInput) {
        input.forward = true
        input.backward = false
        input.left = false
        input.right = false
        input.sprint = state.sprint
        if (!state.sprint && player.isSprinting) player.isSprinting = false
        if (!state.look) RotationUtils.rotateSilently(Direction(state.yaw, player.xRot))
        if (state.jump && player.onGround()) input.jump = true
        if (state.ticks > 0 && --state.ticks == 0) walk = null
    }

    // counter-strafes like MovementUtils.fullStop, false once stopped
    private fun brake(input: MutableInput): Boolean {
        input.stop()
        input.jump = false
        input.sprint = false
        if (player.isSprinting) player.isSprinting = false

        val velocity = player.deltaMovement
        if (velocity.horizontalDistanceSqr() < STOPPED_SQR) return false

        val yaw = (RotationUtils.serverDirection?.yaw ?: player.yRot).rad
        val s = sin(yaw)
        val c = cos(yaw)
        val forward = velocity.x * -s + velocity.z * c
        val left = velocity.x * c + velocity.z * s
        val accel = player.speed * 0.98
        val base = MovementUtils.stepVelSq(forward, left, 0.0, 0.0)

        input.forward = forward < -BRAKE_MIN && MovementUtils.stepVelSq(forward, left, accel, 0.0) < base
        input.backward = forward > BRAKE_MIN && MovementUtils.stepVelSq(forward, left, -accel, 0.0) < base
        input.left = left < -BRAKE_MIN && MovementUtils.stepVelSq(forward, left, 0.0, accel) < base
        input.right = left > BRAKE_MIN && MovementUtils.stepVelSq(forward, left, 0.0, -accel) < base
        return input.forward || input.backward || input.left || input.right
    }

    // jumps on the tick the feet would leave the block they stood on, true after jumping
    private fun edgeJump(input: MutableInput): Boolean {
        if (!player.onGround()) {
            edgeSupported = false
            return false
        }
        val bb = player.boundingBox
        val feet = AABB(bb.minX + 0.001, bb.minY - 1e-6, bb.minZ + 0.001, bb.maxX - 0.001, bb.minY, bb.maxZ - 0.001)
        if (BlockCollisions(level, player, feet, false) { pos, _ -> pos }.hasNext()) {
            edgeSupported = true
            return false
        }
        if (!edgeSupported || level.noCollision(player, feet.setMinY(bb.minY - 0.5)).not()) return false
        input.jump = true
        return true
    }

    // true if this tick's movement would leave the block, sneaking after that is too late
    private fun leavesEdge(input: MutableInput): Boolean {
        if (!player.onGround() || input.jump) return false
        val left = (if (input.left) 1.0 else 0.0) - (if (input.right) 1.0 else 0.0)
        val forward = (if (input.forward) 1.0 else 0.0) - (if (input.backward) 1.0 else 0.0)
        // diagonal keys push at full strength
        val accel = AlignController.groundModel(player).accel.toFloat() / AlignController.keyImpulse
        val yaw = RotationUtils.serverDirection?.yaw ?: player.yRot
        val move = player.deltaMovement.add(Entity.getInputVector(Vec3(left, 0.0, forward), accel, yaw))
        val bb = player.boundingBox.move(move.x, 0.0, move.z).deflate(1.0E-7)
        return level.noCollision(player, bb.setMaxY(player.y).setMinY(player.y - player.maxUpStep()))
    }

    private const val HOLD = -1

    /**
     * The solver lands within about 0.5 mm, this only covers drift
     */
    private const val ALIGN_TOLERANCE = 0.005

    private const val ALIGN_TIMEOUT = 100
    private const val MAX_BRAKE_TICKS = 10
    private const val STOPPED_SQR = 1.0E-4
    private const val BRAKE_MIN = 0.01
}
