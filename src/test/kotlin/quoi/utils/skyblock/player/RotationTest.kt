package quoi.utils.skyblock.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import quoi.api.events.MouseEvent
import quoi.api.events.RenderEvent
import quoi.api.events.TickEvent
import quoi.api.events.WorldEvent
import quoi.api.world.Direction
import java.lang.reflect.Proxy
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RotationTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val context = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(LevelRenderContext::class.java)) {
            _,
            _,
            _
        ->
        null
    }
        as LevelRenderContext

    @AfterEach
    fun stop() {
        WorldEvent.Change().post()
        assertFalse(mouseIsIgnored())
    }

    private fun frame() = RenderEvent.World(context).post()

    private fun mouseIsIgnored() = MouseEvent.Move(1.0, 1.0).post()

    private fun startTurn(frames: Int = Int.MAX_VALUE, onFrame: () -> Unit = {}): Job {
        var remaining = frames
        return scope.launch {
            RotationUtils.turn {
                onFrame()
                --remaining <= 0
            }
        }
    }

    @Test
    fun `the mouse is ignored until a turn is done`() {
        assertFalse(mouseIsIgnored())
        val job = startTurn(frames = 2)
        assertTrue(mouseIsIgnored())

        frame()
        assertTrue(mouseIsIgnored())
        frame()

        assertTrue(job.isCompleted)
        assertFalse(mouseIsIgnored())
    }

    @Test
    fun `a new turn cancels the one before, a cancelled one leaves the new one alone`() {
        var steps = 0
        val first = startTurn()
        val second = startTurn { steps++ }

        assertTrue(first.isCancelled)
        first.cancel()
        frame()

        assertTrue(second.isActive)
        assertEquals(1, steps)
    }

    @Test
    fun `a silent rotation only counts for its tick`() {
        TickEvent.Start().post()
        assertNull(RotationUtils.serverDirection)

        val direction = Direction(90f, 10f)
        RotationUtils.rotateSilently(direction)
        assertEquals(direction, RotationUtils.serverDirection)

        TickEvent.Start().post()
        assertNull(RotationUtils.serverDirection)
    }
}
