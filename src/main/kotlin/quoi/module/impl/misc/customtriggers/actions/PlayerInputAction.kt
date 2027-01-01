package quoi.module.impl.misc.customtriggers.actions

import kotlinx.coroutines.launch
import quoi.QuoiMod.mc
import quoi.api.abobaui.elements.ElementScope
import quoi.api.events.KeyEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.Priority
import quoi.api.events.core.await
import quoi.api.events.core.on
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.*
import quoi.module.impl.misc.customtriggers.TriggerManager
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
        val hold = when (input) {
            Input.JUMP -> TriggerManager.on<KeyEvent.Input> { input.jump = true }
            Input.SNEAK -> TriggerManager.on<KeyEvent.Input> { input.shift = true }
            Input.LEFT_CLICK -> {
                player.leftClick()
                TriggerManager.on<KeyEvent.Hold> { attack = true }
            }
        }
        val job = TriggerManager.asyncScope.launch {
            // before the engine looks at it in the same tick
            repeat(ticks) { TriggerManager.await<TickEvent.End>(Priority.HIGH) }
        }
        job.invokeOnCompletion { hold.unregister() }
        return object : ActionHandle {
            override val done get() = job.isCompleted
            override fun cancel() = job.cancel()
        }
    }

    override fun displayString() = "${input.label} for $ticks ticks"
    override fun ElementScope<*>.draw() = settingRow(
        { choiceField("Input", { input }, Input.entries, { it.label }) { input = it } },
        { intField("Hold (ticks)", { ticks }, 1, 1200) { ticks = it } },
        { toggleField("Wait until released", ::waitUntilDone) },
    )
}
