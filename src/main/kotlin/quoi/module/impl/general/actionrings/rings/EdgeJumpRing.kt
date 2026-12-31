package quoi.module.impl.general.actionrings.rings

import quoi.api.colour.Colour
import quoi.config.TypeName
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.general.actionrings.RingArgs
import quoi.module.impl.general.actionrings.RingRunner

@TypeName("edge_jump")
class EdgeJumpRing : ActionRing() {
    var ticks = 20

    override val colour: Colour get() = Colour.RGB(255, 110, 160)
    override val priority: Int get() = 20

    override val args get() = listOf("ticks")

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "ticks" -> ticksArg(arg, 1) { ticks = it }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "ticks" -> ticks.toString()
        else -> null
    }

    override fun execute(runner: RingRunner): Boolean {
        runner.edgeJump(ticks)
        return true
    }

    override fun describe() = "watches ${ticksText(ticks)}"
}
