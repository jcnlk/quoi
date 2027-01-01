package quoi.module.impl.misc.customtriggers.triggers

import com.google.gson.annotations.JsonAdapter
import quoi.config.SealedTypeAdapter
import quoi.config.TypeNamed
import quoi.module.impl.misc.customtriggers.Abobable
import quoi.module.impl.misc.customtriggers.TriggerContext

/**
 * Filters one [eventKind] and creates the context passed to conditions and actions.
 */
@JsonAdapter(SealedTypeAdapter::class)
sealed interface Trigger :
    TypeNamed,
    Abobable {
    val eventKind: TriggerContext.Kind
    fun matches(ctx: TriggerContext): Boolean

    /**
     * Matches [event] against a private copy of its values.
     *
     * @return the context with captures from [matches], or `null` if the event does not match
     */
    fun createContext(event: TriggerContext): TriggerContext? {
        if (event.kind != eventKind) return null
        val local = event.snapshot().also { it.data.clear() }
        return local.takeIf { matches(it) }
    }
}
