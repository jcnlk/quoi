package quoi.module.impl.general.actionrings.rings

import net.minecraft.client.player.LocalPlayer
import net.minecraft.util.Mth
import quoi.api.colour.Colour
import quoi.config.TypeName
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.general.actionrings.ActionRings
import quoi.module.impl.general.actionrings.RingArgs
import quoi.module.impl.general.actionrings.RingRunner

@TypeName("walk")
class WalkRing : ActionRing() {
    var yaw = 0f
    var sprint = true
    var jump = false
    var ticks = 0

    /**
     * Also turns the camera when silent rotations are on
     */
    var look = false

    override val colour: Colour get() = Colour.RGB(140, 230, 60)
    override val priority: Int get() = 10

    override val args get() = listOf(
        "yaw",
        "look",
        "sprint",
        "jump",
        "ticks",
    )

    override fun capture(player: LocalPlayer): String? {
        yaw = Mth.wrapDegrees(player.yRot)
        return null
    }

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "yaw" -> yawArg(arg) { yaw = it }
        "sprint" -> flagArg(arg) { sprint = it }
        "jump" -> flagArg(arg) { jump = it }
        "ticks" -> ticksArg(arg, 0) { ticks = it }
        "look" -> flagArg(arg) { look = it }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "yaw" -> yaw.plain()
        "sprint" -> sprint.toString()
        "jump" -> jump.toString()
        "ticks" -> ticks.toString()
        "look" -> look.toString()
        else -> null
    }

    override fun execute(runner: RingRunner): Boolean {
        runner.walk(yaw, sprint, look || !ActionRings.silent, jump, ticks)
        return true
    }

    override fun describe() = buildString {
        append(yaw.degrees())
        append(if (sprint) ", sprint" else ", walk")
        if (jump) append(", jumping")
        if (ticks > 0) append(", ${ticksText(ticks)}")
    }
}
