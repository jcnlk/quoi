package quoi.module.impl.misc.customtriggers.triggers

import quoi.api.abobaui.elements.ElementScope
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.*

/**
 * Matches a player joining your party. A blank [name] pattern matches anyone.
 */
@TypeName("party_member_joined")
class PartyJoinTrigger(var name: TextMatcher = TextMatcher(mode = TextMatchMode.EQUALS)) : Trigger {
    override val eventKind get() = TriggerContext.Kind.PARTY
    override fun validationError() = if (name.pattern.isBlank()) null else name.validationError()
    override fun matches(ctx: TriggerContext): Boolean {
        if (ctx !is TriggerContext.Party) return false
        val player = ctx.name ?: return false
        val captures = if (name.pattern.isBlank()) emptyMap() else name.captures(player) ?: return false
        ctx.data["%name%"] = player
        ctx.data["%class%"] = ctx.clazz?.name.orEmpty()
        ctx.data.putAll(captures)
        return true
    }

    override fun displayString() = "Party join${if (name.pattern.isBlank()) "" else ": ${name.pattern}"}"
    override fun ElementScope<*>.draw() = settingRow(
        { textField("Player (optional)", name.pattern) { name.pattern = it } },
        { choiceField("Match", { name.mode }, TextMatchMode.entries, { it.label }) { name.mode = it } },
    )
}

/**
 * Matches your party being disbanded.
 */
@TypeName("party_disbanded")
class PartyDisbandTrigger : Trigger {
    override val eventKind get() = TriggerContext.Kind.PARTY
    override fun matches(ctx: TriggerContext) = ctx is TriggerContext.Party && ctx.name == null
    override fun displayString() = "Party disbanded"
    override fun ElementScope<*>.draw() = this
}
