package quoi.module.impl.misc.customtriggers.actions

import com.google.gson.annotations.JsonAdapter
import quoi.config.SealedTypeAdapter
import quoi.config.TypeNamed
import quoi.module.impl.misc.customtriggers.Abobable
import quoi.module.impl.misc.customtriggers.TriggerContext
import quoi.module.impl.misc.customtriggers.triggers.Trigger

/**
 * An action in a rule's ordered sequence.
 * The engine handles [DelayAction] and waits for [ContainerTaskAction] tasks
 * Other actions run through [execute]
 */
@JsonAdapter(SealedTypeAdapter::class)
sealed interface TriggerAction :
    TypeNamed,
    Abobable {
    /**
     * Event type required by this action, or `null` for actions that support any trigger.
     */
    val requiredEvent: TriggerContext.Kind? get() = null

    /**
     * Whether this action can run after a delay or a container task.
     * Event edits must finish before the originating event returns.
     */
    val allowsDelay: Boolean get() = true
    fun supports(trigger: Trigger) = requiredEvent == null || requiredEvent == trigger.eventKind
    fun execute(ctx: TriggerContext)
}
