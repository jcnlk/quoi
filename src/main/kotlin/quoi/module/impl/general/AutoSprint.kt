package quoi.module.impl.general

import quoi.api.events.KeyEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.Priority
import quoi.api.events.core.on
import quoi.api.input.Keyboard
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

    private var wasInWater = false

    private val inWater get() = player.isInWater || player.isUnderWater

    init {
        // runs first so other modules can still change it
        on<KeyEvent.Input>(Priority.HIGHEST) {
            if (!inWater && mc.gui.screen() == null) input.sprint = true
        }

        on<KeyEvent.Input> {
            if (!preventSwimming || !inWater) return@on
            input.sprint = false
            if (player.isSprinting) player.isSprinting = false
        }

        on<TickEvent.End> {
            if (mc.gui.screen() != null) return@on
            if (inWater) {
                if (preventSwimming) {
                    if (player.isSprinting) player.isSprinting = false
                } else if (!wasInWater) {
                    mc.options.keySprint.isDown = false
                }
                wasInWater = true
            } else {
                mc.options.keySprint.isDown = true
                wasInWater = false
            }
        }

        // double tapping forward starts sprinting after the input event
        on<TickEvent.End> { if (preventSwimming && inWater) stopSprinting() }
    }

    private fun stopSprinting() {
        if (player.isSprinting) player.isSprinting = false
    }

    override fun onDisable() {
        val options = mc.options
        val sprintKey = options.keySprint
        val physicallyDown = !sprintKey.isUnbound && Keyboard.isKeyDown(sprintKey.key)
        if (sprintKey.isDown != physicallyDown) {
            sprintKey.isDown = physicallyDown || options.toggleSprint().get()
        }
    }
}
