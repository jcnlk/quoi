package quoi.module.impl.general.actionrings.rings

import net.minecraft.client.player.LocalPlayer
import net.minecraft.util.Mth
import quoi.api.colour.Colour
import quoi.config.TypeName
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.general.actionrings.RingArgs
import quoi.module.impl.general.actionrings.RingRunner
import quoi.utils.skyblock.player.RotationUtils.rotate
import quoi.utils.skyblock.player.RotationUtils.rotateSmoothly

@TypeName("rotate")
class RotateRing : ActionRing() {
    var yaw = 0f
    var pitch = 0f
    var smooth = 0

    override val colour: Colour get() = Colour.RGB(245, 225, 60)
    override val priority: Int get() = 50

    override val args get() = listOf(
        "yaw",
        "pitch",
        "smooth",
    )

    override fun capture(player: LocalPlayer): String? {
        yaw = Mth.wrapDegrees(player.yRot)
        pitch = player.xRot
        return null
    }

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "yaw" -> yawArg(arg) { yaw = it }
        "pitch" -> pitchArg(arg) { pitch = it }
        "smooth" -> assign(RingArgs.int(arg.value, 0, MAX_SMOOTH), "milliseconds from 0 to $MAX_SMOOTH") { smooth = it }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "yaw" -> yaw.plain()
        "pitch" -> pitch.plain()
        "smooth" -> smooth.toString()
        else -> null
    }

    override fun execute(runner: RingRunner): Boolean {
        if (smooth > 0) player.rotateSmoothly(yaw, pitch, smooth * NANOS_PER_MILLI) else player.rotate(yaw, pitch)
        return true
    }

    override fun describe() = "${yaw.degrees()}, ${pitch.degrees()} pitch" + if (smooth > 0) ", over $smooth ms" else ""

    private companion object {
        const val MAX_SMOOTH = 5000
        const val NANOS_PER_MILLI = 1_000_000f
    }
}
