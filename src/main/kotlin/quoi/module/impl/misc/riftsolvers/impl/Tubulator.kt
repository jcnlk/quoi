package quoi.module.impl.misc.riftsolvers.impl

import kotlinx.coroutines.Job
import net.minecraft.world.phys.Vec3
import quoi.api.colour.Colour
import quoi.api.events.GuiEvent
import quoi.api.events.KeyEvent
import quoi.api.events.MouseEvent
import quoi.api.events.RenderEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.asyncLoop
import quoi.api.events.core.on
import quoi.api.input.MutableInput
import quoi.module.impl.misc.riftsolvers.MirrorverseSolvers
import quoi.module.settings.group.ToggleableGroup
import quoi.utils.ChatUtils.modMessage
import quoi.utils.aabb
import quoi.utils.addVec
import quoi.utils.blockPos
import quoi.utils.distanceTo2D
import quoi.utils.getDirection
import quoi.utils.render.drawFilledBox
import quoi.utils.skyblock.player.MovementUtils.isMovement
import quoi.utils.skyblock.player.PlayerUtils.at
import quoi.utils.skyblock.player.PlayerUtils.eyePosition
import quoi.utils.skyblock.player.RotationUtils.rotate
import kotlin.math.abs

object Tubulator : ToggleableGroup(MirrorverseSolvers, "Tubulator") {
    private var job: Job? = null
    private val active get() = job?.isActive == true
    private val keys = MutableInput()
    private var current = 0
    private var waitingTicks = 0

    init {
        on<TickEvent.End> {
            if (active) return@on
            if (player.at(points[0].addVec(y = -1.0).blockPos)) {
                if (++waitingTicks >= 5) start()
            } else waitingTicks = 0
        }

        on<KeyEvent.Input> {
            if (active) input = keys.copy(sprint = keys.sprint || input.sprint)
        }

        on<KeyEvent.Press> {
            if (!active || !isMovement) return@on
            modMessage("&7Tubulator stopped by movement input.")
            reset()
        }

        on<RenderEvent.World> {
            ctx.drawFilledBox(points[if (active) current else 0].addVec(y = -1.0).aabb, Colour.GREEN, depth = true)
        }

        on<GuiEvent.Open> {
            if (active) reset()
        }

        on<MouseEvent.Move> {
            if (active) cancel()
        }
    }

    private fun step() {
        val prev = points.getOrElse(current - 1) { points[0] }
        if (player.y < prev.y - 1.0) {
            modMessage("&cStopping")
            reset()
            return
        }

        if (!waiting()) return next()

        if (waitingTicks <= 0) {
            val targetPos = points[current]

            if (hasLanded(targetPos)) {
                keys.release()
                waitingTicks = 5
            } else {
                move(targetPos)
            }
        }
    }

    private fun move(target: Vec3) {
        val target = target.add(0.5, 0.0, 0.5)
        val prev = points.getOrElse(current - 1) { points[0] }.add(0.5, 0.0, 0.5)

        val dir = getDirection(player.eyePosition(), target)
        player.rotate(yaw = dir.yaw)

        val position = player.position()
        val dist = position.distanceTo2D(prev)
        val distNext = target.distanceTo2D(position)
        val totalDist = target.distanceTo2D(prev)

        val edge = dist >= 0.7 && distNext > totalDist / 2
        keys.jump = player.onGround() && edge
        keys.shift = distNext < 0.6 && !edge

        keys.forward = true
        keys.sprint = true
    }

    private fun waiting() = waitingTicks <= 0 || --waitingTicks != 0

    private fun next() {
        if (++current >= points.size) {
            modMessage("&aCompleted!")
            reset()
            return
        }
        move(points[current])
    }

    private fun hasLanded(pos: Vec3): Boolean {
        if (!player.onGround()) return false
        val pos = pos.add(0.5, 0.0, 0.5)
        val dy = abs(player.y - pos.y)

        return player.position().distanceTo2D(pos) <= 0.03 && dy <= 1.5
    }

    private fun start() {
        current = 0
        waitingTicks = 0
        keys.release()
        modMessage("&aStarting!")
        job = asyncLoop { step() }
    }

    private fun reset() {
        job?.cancel()
        waitingTicks = 0
    }

    private val points = listOf(
        Vec3(-302.0, 1.0, -107.0), Vec3(-304.0, 3.0, -107.0), Vec3(-306.0, 5.0, -103.0), Vec3(-308.0, 7.0, -105.0),
        Vec3(-304.0, 9.0, -109.0), Vec3(-300.0, 11.0, -111.0), Vec3(-304.0, 13.0, -107.0), Vec3(-308.0, 15.0, -103.0),
        Vec3(-306.0, 17.0, -107.0), Vec3(-302.0, 19.0, -111.0), Vec3(-300.0, 21.0, -107.0), Vec3(-304.0, 23.0, -111.0),
        Vec3(-306.0, 25.0, -109.0), Vec3(-302.0, 27.0, -111.0), Vec3(-300.0, 29.0, -107.0), Vec3(-304.0, 31.0, -103.0),
        Vec3(-306.0, 33.0, -105.0), Vec3(-302.0, 35.0, -107.0), Vec3(-300.0, 37.0, -109.0), Vec3(-302.0, 39.0, -105.0),
        Vec3(-304.0, 41.0, -107.0), Vec3(-306.0, 43.0, -111.0), Vec3(-302.0, 45.0, -107.0), Vec3(-300.0, 47.0, -103.0),
        Vec3(-304.0, 49.0, -107.0), Vec3(-308.0, 51.0, -105.0), Vec3(-304.0, 53.0, -109.0), Vec3(-306.0, 55.0, -111.0)
    )
}
