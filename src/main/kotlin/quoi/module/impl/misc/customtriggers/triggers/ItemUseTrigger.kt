package quoi.module.impl.misc.customtriggers.triggers

import quoi.api.abobaui.elements.ElementScope
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.*
import quoi.module.impl.misc.customtriggers.conditions.HoldingItemCondition.Field

/**
 * Matches right-clicks with an item whose name or SkyBlock ID matches [matcher].
 * Left-clicks are ignored because held attacks post an event every tick.
 */
@TypeName("item_used")
class ItemUseTrigger(var field: Field = Field.NAME, var matcher: TextMatcher = TextMatcher()) : Trigger {
    override val eventKind get() = TriggerContext.Kind.ITEM_USE
    override fun validationError() = matcher.validationError()
    override fun matches(ctx: TriggerContext): Boolean {
        if (ctx !is TriggerContext.ItemUse) return false
        val captures = matcher.captures(if (field == Field.NAME) ctx.name else ctx.id) ?: return false
        ctx.data["%item%"] = ctx.name
        ctx.data["%item_id%"] = ctx.id
        ctx.data.putAll(captures)
        return true
    }

    override fun displayString() = "Used ${matcher.pattern}"
    override fun ElementScope<*>.draw() = settingRow(
        { choiceField("Compare", { field }, Field.entries, { it.label }) { field = it } },
        {
            choiceField(
                "Match",
                { matcher.mode },
                TextMatchMode.entries,
                { if (it == TextMatchMode.INCLUDES) "Contains" else it.label }
            ) { matcher.mode = it }
        },
        { textField("Value", matcher.pattern) { matcher.pattern = it } },
    )
}
