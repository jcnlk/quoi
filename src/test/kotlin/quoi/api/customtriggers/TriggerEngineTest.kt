package quoi.api.customtriggers

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import quoi.annotations.Internal
import quoi.api.customtriggers.actions.DelayAction
import quoi.api.customtriggers.actions.NotificationAction
import quoi.api.customtriggers.actions.PetAction
import quoi.api.customtriggers.actions.TriggerAction
import quoi.api.customtriggers.triggers.ChatTrigger
import quoi.utils.skyblock.player.container.task.ContainerTask
import quoi.utils.skyblock.player.container.task.ContainerTaskResult
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(Internal::class)
class TriggerEngineTest {
    @ParameterizedTest
    @CsvSource("false, false", "false, true", "true, false", "true, true")
    fun `container task failure blocks new runs until both clocks expire`(busy: Boolean, timeFirst: Boolean) {
        val followUp = NotificationAction(text = "Pet equipped")
        val rule = TriggerRule(
            trigger = ChatTrigger(TextMatcher("Autopet equipped your")),
            actions = mutableListOf(PetAction("Hermit Crab"), followUp),
        )
        val tasks = mutableListOf<ContainerTask>()
        val executed = mutableListOf<TriggerAction>()
        val failures = mutableListOf<String>()
        val errors = mutableListOf<Exception>()
        var now = 0L
        val engine = TriggerEngine(
            triggers = { listOf(rule) },
            execute = { action, _ -> executed.add(action) },
            onError = { _, error -> errors.add(error) },
            onRunFailure = { _, message -> failures.add(message) },
            submitTask = { it.also(tasks::add) },
            failureCooldownTicks = { 20 },
            currentTimeMillis = { now },
        )
        val chat = TriggerContext.Chat("Autopet equipped your [Lvl 100] Flying Fish")
        val failureMessage = "Couldn't find Hermit Crab"

        engine.handle(chat)
        val result = if (busy) ContainerTaskResult.Busy
        else ContainerTaskResult.Failure(failureMessage)
        tasks.single().finish(result)
        engine.tick()

        assertFalse(engine.busy)
        assertTrue(executed.isEmpty())
        assertTrue(errors.isEmpty())
        assertEquals(listOf(if (busy) "A container action is already in progress" else failureMessage), failures)

        repeat(20) { engine.tick(server = true) }
        repeat(19) { engine.tick() }
        now = 999L
        if (timeFirst) now++ else engine.tick()
        engine.handle(chat)
        assertEquals(1, tasks.size)

        if (timeFirst) engine.tick() else now++
        engine.handle(chat)
        assertEquals(2, tasks.size)
        tasks.last().finish(ContainerTaskResult.Success)
        engine.tick()

        assertEquals(listOf<TriggerAction>(followUp), executed)
    }

    @ParameterizedTest
    @CsvSource("false, 0", "false, 2", "true, 0", "true, 2")
    fun `an action exception only aborts its own run`(delayed: Boolean, cooldownTicks: Int) {
        val action = NotificationAction(text = "First action")
        val followUp = NotificationAction(text = "Follow-up action")
        val rule = TriggerRule(
            trigger = ChatTrigger(TextMatcher("Trigger")),
            actions = mutableListOf(DelayAction(ticks = if (delayed) 1 else 0), action, followUp),
        )
        val error = IllegalStateException("Action failed")
        val errors = mutableListOf<Exception>()
        val completed = mutableListOf<String>()
        var now = 0L
        val engine = TriggerEngine(
            triggers = { listOf(rule) },
            execute = { current, context ->
                val message = (context as TriggerContext.Chat).message
                if (current === action && message == "Trigger failure") throw error
                if (current === followUp) completed.add(message)
            },
            onError = { _, failure -> errors.add(failure) },
            failureCooldownTicks = { cooldownTicks },
            currentTimeMillis = { now },
        )

        engine.handle(TriggerContext.Chat("Trigger failure"))
        if (delayed) {
            engine.handle(TriggerContext.Chat("Trigger already queued"))
            engine.tick()
        }
        repeat(cooldownTicks) {
            engine.handle(TriggerContext.Chat("Trigger during cooldown"))
            now += 50L
            engine.tick()
        }
        engine.handle(TriggerContext.Chat("Trigger after failure"))
        engine.tick()

        assertEquals(listOf<Exception>(error), errors)
        val expected = if (delayed) listOf("Trigger already queued", "Trigger after failure")
        else listOf("Trigger after failure")
        assertEquals(expected, completed)
        assertFalse(engine.busy)
    }
}
