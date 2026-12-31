package quoi.module.impl.general.actionrings.rings

import quoi.api.colour.Colour
import quoi.config.TypeName
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.general.actionrings.RingArgs
import quoi.module.impl.general.actionrings.RingRunner

@TypeName("stop")
class StopRing : ActionRing() {
    var brake = true
    var hold = 0

    override val colour: Colour get() = Colour.RGB(240, 70, 70)
    override val priority: Int get() = 100

    override val args get() = listOf(
        "brake",
        "hold",
    )

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "brake" -> flagArg(arg) { brake = it }
        "hold" -> ticksArg(arg, 0) { hold = it }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "brake" -> brake.toString()
        "hold" -> hold.toString()
        else -> null
    }

    override fun execute(runner: RingRunner): Boolean {
        runner.stop(brake, hold)
        return true
    }

    override fun describe() = buildString {
        if (!brake) append("no brake")
        if (hold > 0) append(if (isEmpty()) "stand ${ticksText(hold)}" else ", stand ${ticksText(hold)}")
    }
}
