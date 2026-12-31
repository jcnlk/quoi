package quoi.module.impl.misc.customtriggers

import quoi.module.impl.misc.customtriggers.actions.ActionHandle
import quoi.module.impl.misc.customtriggers.actions.ContainerTaskAction
import quoi.module.impl.misc.customtriggers.actions.DelayAction
import quoi.module.impl.misc.customtriggers.actions.LastingAction
import quoi.module.impl.misc.customtriggers.actions.TriggerAction
import quoi.module.impl.misc.customtriggers.conditions.TriggerCondition
import quoi.utils.DualTime
import quoi.utils.skyblock.player.container.task.ContainerTask
import quoi.utils.skyblock.player.container.task.ContainerTaskResult

/**
 * Runs [TriggerRule]s and resumes sequences after delays, container tasks or [LastingAction]s on the client thread.
 * Event subscriptions and module state are managed by [TriggerManager].
 */
class TriggerEngine(
    private val triggers: () -> List<TriggerRule>,
    private val execute: (TriggerAction, TriggerContext) -> Unit = { action, context -> action.execute(context) },
    private val start: (LastingAction, TriggerContext) -> ActionHandle = { action, context -> action.start(context) },
    private val matches: (TriggerCondition, TriggerContext) -> Boolean = { condition, context ->
        condition.matches(
            context
        )
    },
    private val isActive: () -> Boolean = { true },
    private val onError: (TriggerRule, Exception) -> Unit = { _, _ -> },
    private val onRun: (TriggerRule) -> Unit = {},
    private val onRunFailure: (TriggerRule, String) -> Unit = { _, _ -> },
    private val submitTask: (ContainerTask) -> ContainerTask = ContainerTask::run,
    private val failureCooldownTicks: () -> Int = { 0 },
    private val currentTimeMillis: () -> Long = System::currentTimeMillis,
) {
    private val pending = mutableListOf<PendingSequence>()

    /** Lasting actions not awaited by their sequence. */
    private val detached = mutableListOf<ActionHandle>()
    private val blockedUntil = mutableMapOf<String, DualTime>()

    /**
     * Real-time end of each rule's run cooldown, kept across [reset].
     */
    private val runCooldownUntil = mutableMapOf<String, Long>()
    private var clientTick = 0L
    private var dispatching = false
    private var generation = 0L

    /** A sequence is waiting for a delay or container task. */
    val busy get() = pending.isNotEmpty()

    private data class PendingSequence(
        val trigger: TriggerRule,
        val actions: List<TriggerAction>,
        val nextIndex: Int,
        val context: TriggerContext,
        var remaining: Int = 0,
        val server: Boolean = false,
        val task: ContainerTask? = null,
        val handle: ActionHandle? = null,
    )

    /**
     * Cancels pending tasks and clears failure cooldowns.
     * Also stops an action sequence if called during its execution.
     */
    fun reset() {
        generation++
        blockedUntil.clear()
        discard(pending.toList())
        detached.toList().forEach(ActionHandle::cancel)
        detached.clear()
    }

    fun handle(context: TriggerContext) = guarded {
        val started = generation
        triggers().forEach { trigger ->
            if (!isActive() || generation != started) return@forEach
            if (!trigger.enabled || blockedUntil[trigger.id]?.let(::isCooldownActive) == true) return@forEach
            if ((runCooldownUntil[trigger.id] ?: 0L) > currentTimeMillis()) return@forEach
            safely(trigger) {
                if (trigger.validationError() != null) return@safely
                val local = trigger.trigger.createContext(context) ?: return@safely
                if (!trigger.conditions.all { matches(it, local) == it.expected }) return@safely
                startRunCooldown(trigger)
                onRun(trigger)
                resume(trigger, trigger.actions.toList(), 0, local, started)
                when (context) {
                    is TriggerContext.Chat if local is TriggerContext.Chat ->
                        context.cancelled =
                            context.cancelled || local.cancelled

                    is TriggerContext.Command if local is TriggerContext.Command ->
                        context.cancelled =
                            context.cancelled || local.cancelled

                    else -> {}
                }
            }
        }
    }

    /**
     * Runs the actions of [trigger] without checking its trigger or conditions.
     * Uses an empty [TriggerContext.Preview], so event captures are unavailable.
     */
    fun preview(trigger: TriggerRule) = guarded {
        safely(trigger) {
            if (trigger.enabled && trigger.validationError() == null)
                resume(trigger, trigger.actions.toList(), 0, TriggerContext.Preview(), generation)
        }
    }

    private fun resume(
        trigger: TriggerRule,
        actions: List<TriggerAction>,
        nextIndex: Int,
        context: TriggerContext,
        started: Long
    ) {
        for (index in nextIndex until actions.size) {
            if (!isActive() || generation != started || !trigger.enabled) return
            val action = actions[index]
            if (action is DelayAction) {
                if (action.ticks > 0 && index < actions.lastIndex) {
                    checkPendingLimit()
                    pending.add(
                        PendingSequence(
                            trigger,
                            actions,
                            index + 1,
                            context.snapshot(),
                            action.ticks,
                            action.server
                        )
                    )
                    return
                }
            } else if (action is ContainerTaskAction) {
                checkPendingLimit()
                val task = submitTask(action.createTask(context))
                // The manager releases the task before publishing its result.
                pending.add(PendingSequence(trigger, actions, index + 1, context.snapshot(), task = task))
                return
            } else if (action is LastingAction) {
                val handle = start(action, context)
                if (handle.done) continue
                if (!action.waitUntilDone) {
                    detached.add(handle)
                    continue
                }
                checkPendingLimit()
                pending.add(PendingSequence(trigger, actions, index + 1, context.snapshot(), handle = handle))
                return
            } else execute(action, context)
        }
    }

    /**
     * Advances delays on their selected clock and resumes completed tasks on client ticks.
     * Delays queued while resuming actions start counting on the next tick.
     */
    fun tick(server: Boolean = false) = guarded {
        if (!server) {
            clientTick++
            blockedUntil.values.removeAll { !isCooldownActive(it) }
            val now = currentTimeMillis()
            runCooldownUntil.values.removeAll { it <= now }
            detached.removeAll { it.done }
        }
        val started = generation
        val current = triggers()

        // Cancel queued work if the rule was removed or its action order changed.
        fun valid(queued: PendingSequence): Boolean = queued.trigger.enabled &&
            current.any { it === queued.trigger } &&
            queued.trigger.actions.size == queued.actions.size &&
            queued.actions.indices.all { queued.trigger.actions[it] === queued.actions[it] }
        discard(pending.filterNot(::valid))
        val due = pending.filter { queued ->
            queued.task?.let { !server && it.completed }
                ?: queued.handle?.let { !server && it.done }
                ?: (queued.server == server && --queued.remaining <= 0)
        }
        pending.removeAll(due.toSet())
        due.forEach { queued ->
            if (isActive() && generation == started && valid(queued)) safely(queued.trigger) {
                if (queued.trigger.validationError() == null) {
                    when (val result = queued.task?.result) {
                        null, ContainerTaskResult.Success ->
                            resume(queued.trigger, queued.actions, queued.nextIndex, queued.context, started)

                        ContainerTaskResult.Cancelled -> Unit
                        ContainerTaskResult.Busy ->
                            reportTaskFailure(queued.trigger, "A container action is already in progress")

                        is ContainerTaskResult.Failure -> reportTaskFailure(queued.trigger, result.message)
                    }
                }
            }
        }
    }

    private fun checkPendingLimit() {
        check(pending.size < MAX_PENDING) { "Too many pending sequences. Reduce trigger frequency or delay." }
    }

    private fun discard(sequences: List<PendingSequence>) {
        pending.removeAll(sequences.toSet())
        sequences.mapNotNull { it.task }.filterNot { it.completed }.forEach { it.cancel() }
        sequences.mapNotNull { it.handle }.filterNot { it.done }.forEach { it.cancel() }
    }

    private inline fun guarded(block: () -> Unit) {
        // Locally emitted chat and commands must not recursively trigger themselves.
        if (dispatching) return
        if (!isActive()) {
            reset()
            return
        }
        dispatching = true
        try {
            block()
        } finally {
            dispatching = false
        }
    }

    private inline fun safely(trigger: TriggerRule, block: () -> Unit) {
        @Suppress("TooGenericExceptionCaught")
        try {
            block()
        } catch (error: Exception) {
            startFailureCooldown(trigger)
            onError(trigger, error)
        }
    }

    private fun reportTaskFailure(trigger: TriggerRule, message: String) {
        startFailureCooldown(trigger)
        onRunFailure(trigger, message)
    }

    private fun startFailureCooldown(trigger: TriggerRule) {
        val ticks = failureCooldownTicks()
        if (ticks > 0) blockedUntil[trigger.id] = DualTime(clientTick, currentTimeMillis()).plusTicks(ticks.toLong())
    }

    private fun startRunCooldown(trigger: TriggerRule) {
        val millis = (trigger.cooldownSeconds * 1000).toLong()
        if (millis > 0) runCooldownUntil[trigger.id] = currentTimeMillis() + millis
        else runCooldownUntil.remove(trigger.id)
    }

    private fun isCooldownActive(deadline: DualTime): Boolean =
        clientTick < deadline.ticks || currentTimeMillis() < deadline.real

    private companion object {
        const val MAX_PENDING = 4096
    }
}
