package quoi.api.customtriggers.triggers

import quoi.api.abobaui.elements.ElementScope
import quoi.api.customtriggers.TriggerContext
import quoi.api.customtriggers.choiceField
import quoi.config.TypeName

/**
 * Matches casting or reeling in your own fishing rod.
 * Casts fire when the server spawns the hook, reels when the server removes it.
 */
@TypeName("rod_cast")
class FishingTrigger(var event: Event = Event.CAST) : Trigger {
    enum class Event(val label: String) { CAST("Rod cast"), REEL("Rod reeled in") }

    override val eventKind get() = TriggerContext.Kind.FISHING
    override fun matches(ctx: TriggerContext) = ctx is TriggerContext.Fishing && ctx.cast == (event == Event.CAST)

    override fun displayString() = event.label
    override fun ElementScope<*>.draw() = choiceField("When", { event }, Event.entries, { it.label }) { event = it }
}
