package quoi.module.impl.general.actionrings.rings

import quoi.api.colour.Colour
import quoi.config.TypeName
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.general.actionrings.RingArgs
import quoi.module.impl.general.actionrings.RingRunner
import quoi.module.impl.general.actionrings.RingTimer

@TypeName("timer")
class TimerRing : ActionRing() {
    var stop = false

    override val colour: Colour get() = Colour.RGB(40, 200, 170)
    override val priority: Int get() = 200

    override val instant: Boolean get() = true

    override val args get() = listOf("action")

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "action" -> when (arg.value) {
            "start" -> null.also { stop = false }
            "stop" -> null.also { stop = true }
            else -> invalid("start or stop")
        }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = if (key == "action") (if (stop) "stop" else "start") else null

    override fun execute(runner: RingRunner): Boolean {
        if (stop) RingTimer.stopAndPrint() else RingTimer.start()
        return true
    }

    override fun describe() = if (stop) "stop" else "start"
}
