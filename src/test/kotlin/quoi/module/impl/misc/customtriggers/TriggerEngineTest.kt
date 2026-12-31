package quoi.module.impl.misc.customtriggers

import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import quoi.annotations.Internal
import quoi.module.impl.misc.customtriggers.actions.ActionHandle
import quoi.module.impl.misc.customtriggers.actions.DelayAction
import quoi.module.impl.misc.customtriggers.actions.NotificationAction
import quoi.module.impl.misc.customtriggers.actions.PetAction
import quoi.module.impl.misc.customtriggers.actions.PlayerInputAction
import quoi.module.impl.misc.customtriggers.actions.RotateAction
import quoi.module.impl.misc.customtriggers.actions.TriggerAction
import quoi.module.impl.misc.customtriggers.triggers.ChatTrigger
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

    @ParameterizedTest
    @CsvSource("true", "false")
    fun `lasting actions hold the sequence only when it waits for them`(wait: Boolean) {
        val held = PlayerInputAction(PlayerInputAction.Input.SNEAK, ticks = 10, waitUntilDone = wait)
        val followUp = NotificationAction(text = "Released")
        val rule = TriggerRule(
            trigger = ChatTrigger(TextMatcher("Sneak now")),
            actions = mutableListOf(held, followUp),
        )
        val handles = mutableListOf<FakeHandle>()
        val executed = mutableListOf<TriggerAction>()
        val engine = TriggerEngine(
            triggers = { listOf(rule) },
            execute = { action, _ -> executed.add(action) },
            start = { _, _ -> FakeHandle().also(handles::add) },
        )

        engine.handle(TriggerContext.Chat("Sneak now"))
        engine.tick()
        assertEquals(if (wait) emptyList() else listOf<TriggerAction>(followUp), executed)
        assertEquals(wait, engine.busy)

        if (wait) {
            handles.single().done = true
            engine.tick(server = true)
            assertTrue(executed.isEmpty())
            engine.tick()
            assertEquals(listOf<TriggerAction>(followUp), executed)
        } else {
            engine.reset()
            assertTrue(handles.single().cancelled)
        }
        assertFalse(engine.busy)
    }

    @Test
    fun `discarding a waiting sequence cancels its lasting action`() {
        val rule = TriggerRule(
            trigger = ChatTrigger(TextMatcher("Turn")),
            actions = mutableListOf(RotateAction(duration = 500), NotificationAction(text = "Done")),
        )
        val handle = FakeHandle()
        val engine = TriggerEngine(triggers = { listOf(rule) }, start = { _, _ -> handle })

        engine.handle(TriggerContext.Chat("Turn"))
        rule.actions.removeAt(1)
        engine.tick()

        assertTrue(handle.cancelled)
        assertFalse(engine.busy)
    }

    @Test
    fun `run cooldown skips matches until it expires and survives resets`() {
        val action = NotificationAction(text = "Ran")
        val limited = TriggerRule(
            trigger = ChatTrigger(TextMatcher("Go")),
            cooldownSeconds = 1.5,
            actions = mutableListOf(action),
        )
        val unlimited = TriggerRule(trigger = ChatTrigger(TextMatcher("Go")), actions = mutableListOf(action))
        val runs = mutableListOf<TriggerRule>()
        var now = 0L
        val engine = TriggerEngine(
            triggers = { listOf(limited, unlimited) },
            execute = { _, _ -> },
            onRun = { runs.add(it) },
            currentTimeMillis = { now },
        )

        engine.handle(TriggerContext.Chat("Go"))
        now = 1499L
        engine.reset()
        engine.tick()
        engine.handle(TriggerContext.Chat("Go"))
        now = 1500L
        engine.handle(TriggerContext.Chat("Go"))

        assertEquals(listOf(limited, unlimited, unlimited, limited, unlimited), runs)
    }

    private class FakeHandle : ActionHandle {
        override var done = false
        var cancelled = false
        override fun cancel() {
            cancelled = true
            done = true
        }
    }
}
