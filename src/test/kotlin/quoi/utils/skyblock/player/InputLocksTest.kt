package quoi.utils.skyblock.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.junit.jupiter.api.Test
import quoi.api.events.KeyEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.on
import quoi.api.input.MutableInput
import kotlin.test.assertEquals
import net.minecraft.world.entity.player.Input as ClientInput

class InputLocksTest {
    private val held = MutableInput(forward = true, jump = true, shift = true, sprint = true)
    private val onlySneaking = MutableInput(shift = true)

    private fun tick(): MutableInput = KeyEvent.Input(ClientInput.EMPTY, held.copy()).also { it.post() }.input

    private fun hold(): Pair<Boolean, Boolean> =
        KeyEvent.Hold(attack = true, use = true).also { it.post() }.let { it.attack to it.use }

    @Test
    fun `a lock on the movement also stops modules but leaves sneaking and clicks alone`() {
        val module = object : EventListener {}
        val sub = module.on<KeyEvent.Input> { input.left = true }

        InputLocks.set(this, InputLock.MOVEMENT)
        assertEquals(onlySneaking, tick())
        assertEquals(true to true, hold())

        InputLocks.set(this, null)
        assertEquals(held.copy(left = true), tick())
        sub.unregister()
    }

    @Test
    fun `it stays locked until the last owner is done`() {
        InputLocks.set("first", InputLock.MOVEMENT)
        InputLocks.set("second", InputLock.MOVEMENT)

        InputLocks.set("first", null)
        assertEquals(onlySneaking, tick())

        InputLocks.set("second", null)
        assertEquals(held, tick())
    }

    @Test
    fun `a lock ends with its coroutine`() {
        val job = CoroutineScope(Dispatchers.Unconfined).launch {
            InputLocks.locked(InputLock.MOVEMENT) { awaitCancellation() }
        }
        assertEquals(onlySneaking, tick())

        job.cancel()
        assertEquals(held, tick())
    }
}
