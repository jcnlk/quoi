package quoi.module.impl.misc.customtriggers

import quoi.module.impl.misc.customtriggers.actions.ContainerTaskAction
import quoi.module.impl.misc.customtriggers.actions.DelayAction
import quoi.module.impl.misc.customtriggers.actions.TriggerAction
import quoi.module.impl.misc.customtriggers.conditions.TriggerCondition
import quoi.module.impl.misc.customtriggers.triggers.ChatTrigger
import quoi.module.impl.misc.customtriggers.triggers.Trigger
import java.util.UUID

/**
 * A single [trigger] with state [conditions] and an ordered list of [actions].
 * All conditions must match before the actions run.
 */
data class TriggerRule(
    val id: String = UUID.randomUUID().toString(),
    var name: String = "New trigger",
    var enabled: Boolean = true,
    var trigger: Trigger = ChatTrigger(),
    /**
     * Minimum time between two runs, in seconds. `0` disables the cooldown.
     */
    var cooldownSeconds: Double = 0.0,
    val conditions: MutableList<TriggerCondition> = mutableListOf(),
    val actions: MutableList<TriggerAction> = mutableListOf()
) {
    constructor(name: String) : this(name = name, id = UUID.randomUUID().toString())

    /**
     * Checks component settings, event requirements and action order.
     *
     * @return the first configuration error, or `null` if the rule is valid
     */
    fun validationError(): String? {
        trigger.validationError()?.let { return it }
        if (!cooldownSeconds.isFinite() || cooldownSeconds !in 0.0..MAX_COOLDOWN_SECONDS)
            return "Cooldown must be between 0 and ${MAX_COOLDOWN_SECONDS.toInt()} seconds."
        conditions.forEach { it.validationError()?.let { error -> return error } }
        if (actions.isEmpty()) return "Add at least one action."
        var delayed = false
        actions.forEach {
            it.validationError()?.let { error -> return error }
            if (!it.supports(trigger)) return "This action requires a ${it.requiredEvent} trigger."
            if (delayed && !it.allowsDelay) return "Event-editing actions must precede delays and container actions."
            if (it is ContainerTaskAction || (it is DelayAction && it.ticks > 0)) delayed = true
        }
        return null
    }

    companion object {
        const val MAX_COOLDOWN_SECONDS = 3600.0
    }
}
