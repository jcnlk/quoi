package quoi.module.impl.general.actionrings.rings

import quoi.api.colour.Colour
import quoi.config.TypeName
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.general.actionrings.RingArgs
import quoi.module.impl.general.actionrings.RingRunner

@TypeName("edge_sneak")
class EdgeSneakRing : ActionRing() {
    var ticks = 0

    override val colour: Colour get() = Colour.RGB(205, 160, 255)
    override val priority: Int get() = 70

    override val args get() = listOf("ticks")

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "ticks" -> ticksArg(arg, 0) { ticks = it }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "ticks" -> ticks.toString()
        else -> null
    }

    override fun execute(runner: RingRunner): Boolean {
        runner.edgeSneak(ticks)
        return true
    }

    override fun describe() = if (ticks > 0) ticksText(ticks) else "until stopped"
}
