package quoi.module.impl.misc.customtriggers.triggers

import quoi.api.abobaui.elements.ElementScope
import quoi.api.events.PetEvent
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.*

/**
 * Matches active pet changes, optionally filtered by pet name and [cause].
 * A blank [name] pattern matches any pet, including despawns.
 */
@TypeName("pet_changed")
class PetChangeTrigger(var name: TextMatcher = TextMatcher(), var cause: PetEvent.Cause? = null) : Trigger {
    override val eventKind get() = TriggerContext.Kind.PET
    override fun validationError() = if (name.pattern.isBlank()) null else name.validationError()
    override fun matches(ctx: TriggerContext): Boolean {
        if (ctx !is TriggerContext.Pet || (cause != null && ctx.cause != cause)) return false
        val pet = ctx.name.orEmpty()
        val captures = if (name.pattern.isBlank()) emptyMap() else name.captures(pet) ?: return false
        ctx.data["%pet%"] = pet
        ctx.data["%cause%"] = ctx.cause.label()
        ctx.data.putAll(captures)
        return true
    }

    override fun displayString() = buildString {
        append("Pet changed")
        if (name.pattern.isNotBlank()) append(": ${name.pattern}")
        cause?.let { append(" (${it.label()})") }
    }

    override fun ElementScope<*>.draw() = settingRow(
        { textField("Pet name (optional)", name.pattern) { name.pattern = it } },
        { choiceField("Match", { name.mode }, TextMatchMode.entries, { it.label }) { name.mode = it } },
        {
            choiceField("Cause", {
                cause
            }, listOf(null) + PetEvent.Cause.entries, { it?.label() ?: "Any" }) { cause = it }
        },
    )

    private fun PetEvent.Cause.label() = when (this) {
        PetEvent.Cause.SUMMON -> "Summoned"
        PetEvent.Cause.DESPAWN -> "Despawned"
        PetEvent.Cause.AUTOPET -> "Autopet"
        PetEvent.Cause.MENU -> "Pets menu"
        PetEvent.Cause.LOADOUT -> "Loadout"
    }
}
