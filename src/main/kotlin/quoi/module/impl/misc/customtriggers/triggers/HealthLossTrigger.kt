package quoi.module.impl.misc.customtriggers.triggers

import quoi.api.abobaui.elements.ElementScope
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.*

/**
 * Starts once when health drops below [threshold].
 */
@TypeName("health_lost")
class HealthLossTrigger(var threshold: Int = 50, var unit: ThresholdUnit = ThresholdUnit.PERCENT) : Trigger {
    enum class ThresholdUnit(val label: String) { HEALTH("Health"), PERCENT("% of max health") }

    override val eventKind get() = TriggerContext.Kind.HEALTH
    override fun validationError() = when {
        unit == ThresholdUnit.PERCENT && threshold !in 1..100 -> "Percentage must be between 1 and 100."
        threshold < 1 -> "Threshold must be at least 1."
        else -> null
    }

    override fun matches(ctx: TriggerContext): Boolean {
        if (ctx !is TriggerContext.Health) return false
        if (unit == ThresholdUnit.PERCENT && ctx.maxHealth <= 0) return false
        val previous = ctx.health + ctx.lost
        if (previous.toValue(ctx) < threshold || ctx.health.toValue(ctx) >= threshold) return false
        ctx.data["%lost%"] = ctx.lost.toString()
        ctx.data["%health%"] = ctx.health.toString()
        ctx.data["%max_health%"] = ctx.maxHealth.toString()
        return true
    }

    private fun Int.toValue(ctx: TriggerContext.Health) = when (unit) {
        ThresholdUnit.HEALTH -> toDouble()
        ThresholdUnit.PERCENT -> this * 100.0 / ctx.maxHealth
    }

    override fun displayString() = "Health drops below $threshold${if (unit == ThresholdUnit.PERCENT) "%" else ""}"

    override fun ElementScope<*>.draw() = settingRow(
        { intField("Below", { threshold }, 1, 1_000_000) { threshold = it } },
        { choiceField("Unit", { unit }, ThresholdUnit.entries, { it.label }) { unit = it } },
    )
}
