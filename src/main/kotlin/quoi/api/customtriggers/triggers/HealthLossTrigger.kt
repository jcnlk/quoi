package quoi.api.customtriggers.triggers

import quoi.api.abobaui.elements.ElementScope
import quoi.api.customtriggers.*
import quoi.config.TypeName

@TypeName("health_lost")
class HealthLossTrigger(var minimum: Int = 1, var unit: LossUnit = LossUnit.HEALTH) : Trigger {
    enum class LossUnit(val label: String) { HEALTH("Health"), PERCENT("% of max health") }

    override val eventKind get() = TriggerContext.Kind.HEALTH
    override fun validationError() = when {
        unit == LossUnit.PERCENT && minimum !in 1..100 -> "Percentage must be between 1 and 100."
        minimum < 1 -> "Minimum loss must be at least 1."
        else -> null
    }

    override fun matches(ctx: TriggerContext): Boolean {
        if (ctx !is TriggerContext.Health) return false
        val lost = when (unit) {
            LossUnit.HEALTH -> ctx.lost.toDouble()
            LossUnit.PERCENT -> if (ctx.maxHealth > 0) ctx.lost * 100.0 / ctx.maxHealth else return false
        }
        if (lost < minimum) return false
        ctx.data["%lost%"] = ctx.lost.toString()
        ctx.data["%health%"] = ctx.health.toString()
        ctx.data["%max_health%"] = ctx.maxHealth.toString()
        return true
    }

    override fun displayString() = when (unit) {
        LossUnit.HEALTH -> "Lost $minimum+ health"
        LossUnit.PERCENT -> "Lost $minimum%+ health"
    }

    override fun ElementScope<*>.draw() = settingRow(
        { intField("At least", { minimum }, 1, 1_000_000) { minimum = it } },
        { choiceField("Unit", { unit }, LossUnit.entries, { it.label }) { unit = it } },
    )
}
