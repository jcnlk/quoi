package quoi.utils.skyblock.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import quoi.api.events.KeyEvent
import quoi.api.events.WorldEvent
import quoi.api.input.MutableInput
import quoi.utils.skyblock.player.MovementUtils.awaitKeyRelease
import quoi.utils.skyblock.player.MovementUtils.move
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.minecraft.world.entity.player.Input as ClientInput

class MovementTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val left = MutableInput(left = true)
    private val nothing = MutableInput()

    @AfterEach
    fun stop() {
        WorldEvent.Change().post()
        assertFalse(MovementUtils.moving())
    }

    // one tick in which the player holds the left key
    private fun tick(held: MutableInput = left): MutableInput =
        KeyEvent.Input(ClientInput.EMPTY, held.copy()).also { it.post() }.input

    private suspend fun walk(ticks: Int = Int.MAX_VALUE) {
        var remaining = ticks
        move { input ->
            input.stop()
            input.forward = true
            --remaining <= 0
        }
    }

    private fun startWalk(ticks: Int = Int.MAX_VALUE): Job = scope.launch { walk(ticks) }

    private val forward = MutableInput(forward = true)

    @Test
    fun `the keys of the player apply again after a movement`() {
        assertEquals(left, tick())

        val job = startWalk(ticks = 2)
        assertEquals(forward, tick())
        assertTrue(job.isActive)
        assertEquals(forward, tick())

        assertTrue(job.isCompleted)
        assertFalse(job.isCancelled)
        assertEquals(left, tick())
    }

    @Test
    fun `a movement ends with its coroutine`() {
        val job = startWalk()
        tick()

        job.cancel()

        assertFalse(MovementUtils.moving())
        assertEquals(left, tick())
    }

    @Test
    fun `a new movement cancels the one before and only that`() {
        var continued = false
        val first = scope.launch {
            walk()
            continued = true
        }
        val second = startWalk()

        assertTrue(first.isCancelled)
        assertFalse(continued)

        first.cancel()
        assertTrue(second.isActive)
        assertEquals(forward, tick())
    }

    @Test
    fun `the next movement starts within the same tick`() {
        scope.launch {
            walk(ticks = 1)
            move { input ->
                input.jump = true
                false
            }
        }

        assertEquals(forward.copy(jump = true), tick())
        assertEquals(left.copy(jump = true), tick())
    }

    @Test
    fun `held keys can be ignored until they are released`() {
        val job = scope.launch {
            move { input ->
                input.stop()
                true
            }
            awaitKeyRelease()
        }
        tick()

        assertEquals(nothing, tick())
        assertEquals(nothing, tick())
        assertTrue(job.isActive)

        assertEquals(nothing, tick(held = nothing))
        assertTrue(job.isCompleted)
        assertEquals(left, tick())
    }

    @Test
    fun `endless movements without a pause cannot freeze a tick`() {
        val job = scope.launch { while (true) walk(ticks = 1) }

        assertEquals(forward, tick())
        assertTrue(job.isActive)
    }

    @Test
    fun `a failing step ends the movement`() {
        var failure: Throwable? = null
        scope.launch {
            failure = runCatching { move { error("broken") } }.exceptionOrNull()
        }
        tick()

        assertEquals("broken", failure?.message)
        assertFalse(MovementUtils.moving())
    }

    @Test
    fun `a world change ends the movement`() {
        val job = startWalk()

        WorldEvent.Change().post()

        assertTrue(job.isCancelled)
        assertEquals(left, tick())
    }
}
