package quoi.module.impl.general

import quoi.api.events.KeyEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.Priority
import quoi.api.events.core.on
import quoi.module.Module

object AutoSprint : Module(
    "Auto Sprint",
    desc = "Automatically sprints.",
    area = null
) {
    private val preventSwimming by switch(
        "Prevent swimming",
        desc = "Blocks sprinting in water so you never start swimming, even when the sprint key is pressed manually."
    )

    private val inWater get() = player.isInWater || player.isUnderWater

    init {
        // runs first so other modules can still change it
        on<KeyEvent.Input>(Priority.HIGHEST) {
            if (!inWater && mc.gui.screen() == null) input.sprint = true
        }

        on<KeyEvent.Input> {
            if (!preventSwimming || !inWater) return@on
            input.sprint = false
            stopSprinting()
        }

        // double tapping forward starts sprinting after the input event
        on<TickEvent.End> { if (preventSwimming && inWater) stopSprinting() }
    }

    private fun stopSprinting() {
        if (player.isSprinting) player.isSprinting = false
    }
}
