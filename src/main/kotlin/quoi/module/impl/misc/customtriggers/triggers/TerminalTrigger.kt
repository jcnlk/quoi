package quoi.module.impl.misc.customtriggers.triggers

import com.google.gson.annotations.SerializedName
import quoi.api.abobaui.elements.ElementScope
import quoi.api.skyblock.dungeon.terminals.TerminalType
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.TriggerContext
import quoi.module.impl.misc.customtriggers.choiceField
import quoi.module.impl.misc.customtriggers.settingRow

/**
 * Matches a Floor 7 terminal window opening or closing, optionally of one [type].
 */
@TypeName("terminal")
class TerminalTrigger(var opened: Boolean = true, @field:SerializedName("filter") var type: TerminalType? = null) :
    Trigger {
    override val eventKind get() = TriggerContext.Kind.TERMINAL
    override fun matches(ctx: TriggerContext): Boolean {
        if (ctx !is TriggerContext.Terminal || ctx.opened != opened) return false
        if (type != null && ctx.type != type) return false
        ctx.data["%terminal%"] = ctx.type.displayName
        return true
    }

    override fun displayString() = "${type?.displayName ?: "Terminal"} ${if (opened) "opened" else "closed"}"

    override fun ElementScope<*>.draw() = settingRow(
        { choiceField("When", { opened }, listOf(true, false), { if (it) "Opened" else "Closed" }) { opened = it } },
        {
            choiceField("Terminal", { type }, listOf(null) + TerminalType.entries, { it?.displayName ?: "Any" }) {
                type = it
            }
        },
    )
}
