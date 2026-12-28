package quoi.module.impl.general

import quoi.api.events.KeyEvent
import quoi.api.events.TickEvent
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
