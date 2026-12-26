package quoi.module.impl.misc

import quoi.api.customtriggers.TriggerManager
import quoi.api.customtriggers.ui.TriggerEditor
import quoi.module.Module
import quoi.utils.ui.screens.UIScreen.Companion.open

object CustomTriggers : Module(
    "Custom Triggers",
    desc = "Run configurable actions in SkyBlock when events and conditions match.",
    tag = Tag.BETA
) {
    internal val failureCooldownSeconds by slider(
        "Failure cooldown",
        10.0,
        0.0,
        60.0,
        0.05,
        unit = "s",
        desc = "Time before a failed trigger can run again. Set to 0 to disable the cooldown."
    )

    @Suppress("unused")
    private val editor by button("Open editor") { open(TriggerEditor().build()) }

    init {
        TriggerManager.init()
        command.sub("ct") {
            open(TriggerEditor().build())
        }.description("Opens Custom Triggers editor.").aliases("customtriggers", "triggers")
    }

    override fun onDisable() = TriggerManager.reset()
}
