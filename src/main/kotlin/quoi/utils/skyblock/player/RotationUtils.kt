package quoi.utils.skyblock.player

import net.minecraft.client.player.LocalPlayer
import net.minecraft.util.Mth.wrapDegrees
import quoi.annotations.Init
import quoi.api.animations.Animation
import quoi.api.events.MouseEvent
import quoi.api.events.RenderEvent
import quoi.api.events.TickEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.Priority
import quoi.api.events.core.on
import quoi.api.input.MutableInput
import quoi.api.world.Direction
import quoi.utils.Shortcuts
import quoi.utils.rad
import kotlin.math.cos
import kotlin.math.sin

@Init
object RotationUtils : EventListener, Shortcuts { // todo cleanup

    private val turn = SingleTask<Unit>()

    // null while the server sees the camera direction
    @JvmStatic
    var serverDirection: Direction? = null
        private set

    init {
        on<TickEvent.Start>(Priority.HIGHEST) { serverDirection = null }

        on<RenderEvent.World> { turn.step(Unit) }

        on<MouseEvent.Move> {
            if (turn.active) cancel()
        }

        on<WorldEvent.Change> {
            turn.cancel()
            serverDirection = null
        }
    }

    /**
     * Turns the camera with [step] every frame until it returns `true`, mouse movement is ignored meanwhile
     *
     * A new turn cancels the previous one. Launch it in [EventListener.asyncScope] so it ends with the module.
     */
    suspend fun turn(step: () -> Boolean) = turn.run { step() }

    /**
     * Sends [dir] to the server without turning the camera. Only lasts for this tick, so call it every tick
     */
    fun rotateSilently(dir: Direction) {
        serverDirection = dir
    }

    /**
     * Keeps walking in the camera direction during a silent rotation
     */
    @JvmStatic
    fun adjustInputFromDirection(input: MutableInput) {
        val dir = serverDirection ?: return

        val z = (if (input.forward) 1f else 0f) - (if (input.backward) 1f else 0f)
        val x = (if (input.left) 1f else 0f) - (if (input.right) 1f else 0f)

        if (z == 0f && x == 0f) return

        val rad = (player.yRot - dir.yaw).rad

        val cos = cos(rad)
        val sin = sin(rad)

        val nx = x * cos - z * sin
        val nz = z * cos + x * sin

        input.forward = nz > 0.1f
        input.backward = nz < -0.1f
        input.left = nx > 0.1f
        input.right = nx < -0.1f
    }

    var LocalPlayer.yaw
        get() = wrapDegrees(this.yRot)
        set(v) {
            this.yRot = v
            this.yHeadRot = v
        }

    var LocalPlayer.pitch
        get() = this.xRot
        set(v) {
            this.xRot = v
        }

    fun LocalPlayer.rotate(yaw: Number = this.yaw, pitch: Number = this.pitch) {
        this.yaw = yaw.toFloat()
        this.pitch = pitch.toFloat()
    }

    fun LocalPlayer.rotate(dir: Direction) = this.rotate(dir.yaw, dir.pitch)

    suspend fun LocalPlayer.rotateSmoothly(
        yaw: Float,
        pitch: Float,
        duration: Float,
        style: Animation.Style = Animation.Style.EaseOutQuint
    ) {
        val startYaw = this.yaw
        val startPitch = this.pitch
        val deltaYaw = wrapDegrees(yaw - startYaw)
        val deltaPitch = pitch - startPitch
        val animation = Animation(duration, style)

        turn {
            val progress = animation.get()
            rotate(startYaw + deltaYaw * progress, startPitch + deltaPitch * progress)
            animation.finished
        }
    }

    suspend fun LocalPlayer.rotateSmoothly(
        dir: Direction,
        duration: Float,
        style: Animation.Style = Animation.Style.EaseOutQuint
    ) = rotateSmoothly(dir.yaw, dir.pitch, duration, style)
}
