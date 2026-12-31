package quoi.module.impl.misc.customtriggers.triggers

import com.google.gson.annotations.SerializedName
import quoi.api.abobaui.elements.ElementScope
import quoi.api.skyblock.SkyblockPlayer.InvincibilityType
import quoi.api.skyblock.dungeon.enums.DungeonClass
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.*

/**
 * Matches a successful leap, optionally filtered by teammate name and class.
 * A blank [target] pattern matches any teammate.
 */
@TypeName("leaped")
class LeapTrigger(var target: TextMatcher = TextMatcher(mode = TextMatchMode.EQUALS), var clazz: DungeonClass? = null) :
    Trigger {
    override val eventKind get() = TriggerContext.Kind.LEAP
    override fun validationError() = if (target.pattern.isBlank()) null else target.validationError()
    override fun matches(ctx: TriggerContext): Boolean {
        if (ctx !is TriggerContext.Leap || (clazz != null && ctx.clazz != clazz)) return false
        val captures = if (target.pattern.isBlank()) emptyMap() else target.captures(ctx.name) ?: return false
        ctx.data["%target%"] = ctx.name
        ctx.data["%class%"] = ctx.clazz.name
        ctx.data.putAll(captures)
        return true
    }

    override fun displayString() = "Leaped to ${target.pattern.ifBlank { clazz?.name ?: "anyone" }}"
    override fun ElementScope<*>.draw() = settingRow(
        { textField("Player (optional)", target.pattern) { target.pattern = it } },
        { choiceField("Class", { clazz }, listOf(null) + DungeonClass.entries, { it?.name ?: "Any" }) { clazz = it } },
    )
}

/**
 * Matches an invincibility item or pet saving you, optionally of one [type].
 */
@TypeName("invincibility_proc")
class InvincibilityTrigger(@field:SerializedName("filter") var type: InvincibilityType? = null) : Trigger {
    override val eventKind get() = TriggerContext.Kind.INVINCIBILITY
    override fun matches(ctx: TriggerContext): Boolean {
        if (ctx !is TriggerContext.Invincibility || (type != null && ctx.type != type)) return false
        ctx.data["%type%"] = ctx.type.displayName
        return true
    }

    override fun displayString() = "${type?.displayName ?: "Invincibility"} proc"
    override fun ElementScope<*>.draw() = choiceField(
        "Item",
        { type },
        listOf(null) + InvincibilityType.entries,
        { it?.displayName ?: "Any" }
    ) { type = it }
}
