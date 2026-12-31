package quoi.module.impl.misc.customtriggers.actions

import quoi.api.abobaui.constraints.impl.size.Copying
import quoi.api.abobaui.dsl.size
import quoi.api.abobaui.elements.ElementScope
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.TriggerContext
import quoi.utils.ThemeManager.theme

@TypeName("hide_message")
class HideMessageAction : TriggerAction {
    override val requiredEvent get() = TriggerContext.Kind.CHAT
    override val allowsDelay get() = false

    override fun execute(ctx: TriggerContext) {
        if (ctx is TriggerContext.Chat) ctx.cancelled = true
    }

    override fun displayString() = "Hide message"

    override fun ElementScope<*>.draw() = column(size(w = Copying)) {
        text(
            string = "Hides message",
            size = theme.textSize,
            colour = theme.onSurfaceVariant,
        )
    }
}
