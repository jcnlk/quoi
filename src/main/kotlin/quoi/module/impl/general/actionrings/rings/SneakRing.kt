package quoi.module.impl.general.actionrings.rings

import quoi.api.colour.Colour
import quoi.config.TypeName
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.general.actionrings.RingArgs
import quoi.module.impl.general.actionrings.RingRunner

/**
 * [ticks] 0 holds sneak until a stop ring
 */
@TypeName("sneak")
class SneakRing : ActionRing() {
    var ticks = 0
    var off = false

    override val colour: Colour get() = Colour.RGB(170, 90, 255)
    override val priority: Int get() = 70

    override val args get() = listOf(
        "ticks",
        "off",
    )

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "ticks" -> ticksArg(arg, 0) { ticks = it }
        "off" -> flagArg(arg) { off = it }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "ticks" -> ticks.toString()
        "off" -> off.toString()
        else -> null
    }

    override fun execute(runner: RingRunner): Boolean {
        if (off) runner.unsneak() else runner.sneak(ticks)
        return true
    }

    override fun describe() = when {
        off -> "stop sneaking"
        ticks > 0 -> ticksText(ticks)
        else -> "until stopped"
    }
}
