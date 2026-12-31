package quoi.utils.skyblock.player

import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec2
import net.minecraft.world.phys.Vec3
import quoi.annotations.Init
import quoi.api.events.KeyEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.Priority
import quoi.api.events.core.on
import quoi.api.input.Keyboard
import quoi.api.input.MutableInput
import quoi.utils.Shortcuts
import quoi.utils.WorldUtils.airLike
import quoi.utils.WorldUtils.solid
import quoi.utils.WorldUtils.ticksUntilCollision
import quoi.utils.center
import quoi.utils.distanceTo2D
import quoi.utils.rad
import quoi.utils.skyblock.player.RotationUtils.yaw
import quoi.utils.skyblock.player.simulation.PlayerSimulation
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

@Init
object MovementUtils : EventListener, Shortcuts {

    private val movement = SingleTask<MutableInput>()

    init {
        on<KeyEvent.Input>(Priority.LOWEST) {
            movement.step(input)
        }

        on<WorldEvent.Change> { movement.cancel() }
    }

    /**
     * Controls the movement input with [step] every tick until it returns `true`
     *
     * A new movement cancels the previous one. Launch it in [EventListener.asyncScope] so it ends with the module.
     */
    suspend fun move(step: (MutableInput) -> Boolean) = movement.run(step)

    fun moving() = movement.active

    /**
     * Ignores held movement keys until they are released
     */
    suspend fun awaitKeyRelease() {
        // a movement that ended in this tick already changed the input
        var sameTick = true
        move { input ->
            val released = !(sameTick || input.forward || input.backward || input.left || input.right)
            sameTick = false
            input.stop()
            released
        }
    }

    suspend fun LocalPlayer.fullStop() = move { input ->
        if (!this.isMoving) {
            input.stop()
            return@move true
        }

        val s = sin(yaw.rad)
        val c = cos(yaw.rad)

        val vx = deltaMovement.x * -s + deltaMovement.z * c
        val vz = deltaMovement.x * c + deltaMovement.z * s
        val accel = speed * 0.98

        val baseSq = stepVelSq(vx, vz, 0.0, 0.0)
        input.forward = vx < -0.01 && stepVelSq(vx, vz, accel, 0.0) < baseSq
        input.backward = vx > 0.01 && stepVelSq(vx, vz, -accel, 0.0) < baseSq
        input.right = vz > 0.01 && stepVelSq(vx, vz, 0.0, -accel) < baseSq
        input.left = vz < -0.01 && stepVelSq(vx, vz, 0.0, accel) < baseSq

        false
    }

    /**
     * Walks along [path] and returns on arrival
     */
    @JvmName("moveTo_")
    suspend fun LocalPlayer.moveTo(path: List<Vec3>) {
        // todo recode
        if (path.isEmpty()) return
        var index = 0

        var jumpedGap = false
        var gapTarget: Vec3? = null

        move { input ->
            val speed = deltaMovement.horizontalDistanceSqr()
            val switchDist = if (index == path.size - 2) 0.3 else (0.5 + speed)

            while (index < path.size - 1 && position().distanceTo2D(path[index]) < switchDist) {
                index++
            }

            val target = path[index]
            val isLast = index == path.size - 1

            val slide = slideVec(deltaMovement.x, deltaMovement.z)
            val pPos = position().add(slide.x.toDouble(), 0.0, slide.y.toDouble())

            val dx = if (isLast) target.x - pPos.x else target.x - x
            val dz = if (isLast) target.z - pPos.z else target.z - z
            val dist = hypot(dx, dz)

            if (isLast && dist < 0.5) {
                input.stop()
                return@move true
            }

            val s = sin(yaw.rad)
            val c = cos(yaw.rad)

            val vx = dx * -s + dz * c
            val vz = dx * c + dz * s

            val angle = atan2(vz, vx)
            val octant = floor(angle / (Math.PI / 4.0) + 0.5).toInt()

            input.forward = false
            input.backward = false
            input.left = false
            input.right = false

            when (octant) {
                0 -> input.forward = true
                1 -> {
                    input.forward = true
                    input.left = true
                }

                2 -> input.left = true
                3 -> {
                    input.backward = true
                    input.left = true
                }

                4, -4 -> input.backward = true
                -3 -> {
                    input.backward = true
                    input.right = true
                }

                -2 -> input.right = true
                -1 -> {
                    input.forward = true
                    input.right = true
                }
            }

            if (onGround()) {
                jumpedGap = false
                gapTarget = null

                val higher = target.y > y + 0.6
                val stuck = horizontalCollision && speed < 0.01

                val clear = blockPosition().above(1).airLike && blockPosition().above(2).airLike

                val gap = !stuck && run {
                    // todo make it not shit
                    if (dist <= 1.1) return@run false

                    val gapBlock = (1..3).firstNotNullOfOrNull { step ->
                        val checkDist = step * 0.6
                        val pos = BlockPos.containing(
                            x + (dx / dist) * checkDist,
                            y - 0.1,
                            z + (dz / dist) * checkDist
                        )
                        if (!pos.solid && !pos.below().solid) pos else null
                    } ?: return@run false

                    val ticks = ticksUntilCollision(gapBlock)
                    ticks != null && ticks < if (higher) 0.6 else 1.5
                }

                input.jump = (gap || (higher && dist < 1.2) || stuck) && clear

                if (gap && input.jump) {
                    jumpedGap = true
                    gapTarget = target
                }
            } else if (jumpedGap) {
                // predict where player will actually land. if it's past gapTarget
                // then brake by inverting keys instead of continuing to go forward trhogh the whole jump
                if (gapTarget != null) {
                    val toTarget = Vec3(gapTarget!!.x - x, 0.0, gapTarget!!.z - z)
                    val distToTarget = toTarget.length()

                    if (distToTarget > 1e-4) {
                        val dir = toTarget.scale(1.0 / distToTarget)

                        val landing = PlayerSimulation.simulation.findSnapshot(1..20) { it.onGround }

                        if (landing != null) {
                            val landDist = landing.pos.subtract(Vec3(x, 0.0, z)).dot(dir)
                            val overshoot = landDist - distToTarget

                            if (overshoot > 0.15) {
                                input.invert()
                            }
                        }
                    }
                }
            }

            false
        }
    }

    suspend fun LocalPlayer.moveTo(path: List<BlockPos>) = moveTo(path.map { it.center })

    suspend fun LocalPlayer.moveTo(target: Vec3) = moveTo(listOf(target))

    /**
     * Whether [KeyEvent.Press.key] is one of the player's movement keys
     */
    val KeyEvent.Press.isMovement: Boolean
        get() = with(mc.options) {
            val pressed = Keyboard.key(key)
            listOf(keyUp, keyDown, keyLeft, keyRight, keyJump).any { it.key == pressed }
        }

    val LocalPlayer.isMoving get() = deltaMovement.x != 0.0 || deltaMovement.z != 0.0 || input.hasForwardImpulse()

    private const val DRAG = 0.546000082
    private const val FRICTION = 0.45399991799999995
    private const val STOP_VELOCITY = 0.003

    fun stepVelSq(vx: Double, vz: Double, ax: Double, az: Double): Double {
        val nx = (vx + ax) * DRAG
        val nz = (vz + az) * DRAG
        return nx * nx + nz * nz
    }

    fun slideDist(vel: Vec2): Double {
        val mag = vel.length().toDouble()
        val t = if (mag <= STOP_VELOCITY) 0 else ceil(ln(STOP_VELOCITY / mag) / ln(DRAG)).toInt()
        return if (t <= 0) mag else (mag * (1.0 - DRAG.pow(t))) / FRICTION
    }

    fun slideVec(vel: Vec2): Vec2 {
        val m = vel.length()
        return if (m < 1.0E-6f) Vec2.ZERO else vel.scale((slideDist(vel).toFloat() / m))
    }

    fun slideVec(vx: Number, vz: Number) = slideVec(Vec2(vx.toFloat(), vz.toFloat()))
}
