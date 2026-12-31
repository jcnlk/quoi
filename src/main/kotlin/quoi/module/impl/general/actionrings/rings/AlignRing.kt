package quoi.module.impl.general.actionrings.rings

import net.minecraft.client.player.LocalPlayer
import net.minecraft.util.Mth
import quoi.api.colour.Colour
import quoi.api.world.Direction
import quoi.config.TypeName
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.general.actionrings.RingArgs
import quoi.module.impl.general.actionrings.RingRunner
import java.util.Locale

@TypeName("align")
class AlignRing : ActionRing() {
    var x: Double? = null
    var z: Double? = null
    var look = false
    var yaw = 0f
    var pitch = 0f

    override val colour: Colour get() = Colour.RGB(40, 220, 240)
    override val priority: Int get() = 90

    override val args get() = listOf(
        "x",
        "z",
        "look",
        "yaw",
        "pitch",
    )

    override fun capture(player: LocalPlayer): String? {
        yaw = Mth.wrapDegrees(player.yRot)
        pitch = player.xRot
        return null
    }

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "x" -> if (arg.value.isEmpty()) null.also { x = null }
        else assign(RingArgs.double(arg.value), "a coordinate") { x = it }

        "z" -> if (arg.value.isEmpty()) null.also { z = null }
        else assign(RingArgs.double(arg.value), "a coordinate") { z = it }

        "look" -> flagArg(arg) { look = it }
        "yaw" -> yawArg(arg) { yaw = it }
        "pitch" -> pitchArg(arg) { pitch = it }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "x" -> x?.plain().orEmpty()
        "z" -> z?.plain().orEmpty()
        "look" -> look.toString()
        "yaw" -> yaw.plain()
        "pitch" -> pitch.plain()
        else -> null
    }

    val targetX: Double get() = x ?: pos.x
    val targetZ: Double get() = z ?: pos.z

    override fun execute(runner: RingRunner): Boolean {
        runner.align(targetX, targetZ, if (look) Direction(yaw, pitch) else null)
        return true
    }

    override fun describe() = buildString {
        if (x != null || z != null) append("to ${targetX.fmt3()}, ${targetZ.fmt3()}")
        if (look) append(if (isEmpty()) "turns camera" else ", turns camera")
    }

    private fun Double.fmt3() = String.format(Locale.ROOT, "%.3f", this)
}
