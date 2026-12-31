package quoi.module.impl.misc.customtriggers.actions

import quoi.module.impl.misc.customtriggers.TriggerContext

interface ActionHandle {
    val done: Boolean
    fun cancel()
}

/**
 * An action that runs over several ticks. The engine waits for it if [waitUntilDone] is set
 * Implement alongside [TriggerAction] so actions remain direct sealed subclasses for config discovery
 */
interface LastingAction {
    val waitUntilDone: Boolean
    fun start(ctx: TriggerContext): ActionHandle
}
