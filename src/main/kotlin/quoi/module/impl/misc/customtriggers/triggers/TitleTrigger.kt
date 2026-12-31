package quoi.module.impl.misc.customtriggers.triggers

import quoi.api.abobaui.elements.ElementScope
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.*

/**
 * A blank pattern matches any title.
 */
@TypeName("title_shown")
class TitleTrigger(var matcher: TextMatcher = TextMatcher(), var part: Part = Part.ANY) : Trigger {
    enum class Part(val label: String) { ANY("Title or subtitle"), TITLE("Title"), SUBTITLE("Subtitle") }

    override val eventKind get() = TriggerContext.Kind.TITLE
    override fun validationError() = if (matcher.pattern.isBlank()) null else matcher.validationError()
    override fun matches(ctx: TriggerContext): Boolean {
        if (ctx !is TriggerContext.Title) return false
        if ((part == Part.TITLE && ctx.subtitle) || (part == Part.SUBTITLE && !ctx.subtitle)) return false
        val captures = if (matcher.pattern.isBlank()) emptyMap() else matcher.captures(ctx.text) ?: return false
        ctx.data["%title%"] = ctx.text
        ctx.data.putAll(captures)
        return true
    }

    override fun displayString() = "${part.label}: ${matcher.pattern.ifBlank { "any" }}"
    override fun ElementScope<*>.draw() = settingRow(
        { textField("Text (optional)", matcher.pattern) { matcher.pattern = it } },
        { choiceField("Match", { matcher.mode }, TextMatchMode.entries, { it.label }) { matcher.mode = it } },
        { choiceField("Shown as", { part }, Part.entries, { it.label }) { part = it } },
    )
}
