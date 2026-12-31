package quoi.module.impl.misc.customtriggers.actions

import quoi.QuoiMod.mc
import quoi.api.abobaui.elements.ElementScope
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.*
import quoi.utils.Scheduler.scheduleTask
import quoi.utils.skyblock.player.PlayerUtils.leftClick

@TypeName("player_input")
class PlayerInputAction(
    var input: Input = Input.JUMP,
    var ticks: Int = 1,
    override var waitUntilDone: Boolean = true,
) : TriggerAction,
    LastingAction {
    enum class Input(val label: String) { JUMP("Jump"), SNEAK("Sneak"), LEFT_CLICK("Left click") }

    override fun validationError() = if (ticks in 1..1200) null else "Hold must be between 1 and 1200 ticks."
    override fun execute(ctx: TriggerContext) {
        start(ctx)
    }

    override fun start(ctx: TriggerContext): ActionHandle {
        val player = checkNotNull(mc.player) { "Join a world to press keys" }
        val key = when (input) {
            Input.JUMP -> mc.options.keyJump
            Input.SNEAK -> mc.options.keyShift
            Input.LEFT_CLICK -> mc.options.keyAttack.also { player.leftClick() }
        }
        val handle = object : ActionHandle {
            override var done = false
            override fun cancel() {
                if (done) return
                done = true
                key.isDown = false
            }
        }
        key.isDown = true
        scheduleTask(ticks) { handle.cancel() }
        return handle
    }

    override fun displayString() = "${input.label} for $ticks ticks"
    override fun ElementScope<*>.draw() = settingRow(
        { choiceField("Input", { input }, Input.entries, { it.label }) { input = it } },
        { intField("Hold (ticks)", { ticks }, 1, 1200) { ticks = it } },
        { toggleField("Wait until released", ::waitUntilDone) },
    )
}
