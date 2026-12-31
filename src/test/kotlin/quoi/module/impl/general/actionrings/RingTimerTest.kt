package quoi.module.impl.general.actionrings

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RingTimerTest {
    private var now = 0L

    init {
        RingTimer.clock = { now }
    }

    @AfterEach
    fun reset() {
        RingTimer.cancel()
        RingTimer.clock = System::nanoTime
    }

    @Test
    fun `stop returns the time since start and ends the timer`() {
        RingTimer.start()
        now = 12_345_000_000
        assertEquals(12_345_000_000, RingTimer.stop())
        assertNull(RingTimer.stop())
    }

    @Test
    fun `start restarts a running timer`() {
        RingTimer.start()
        now = 5_000_000_000
        RingTimer.start()
        now = 7_000_000_000
        assertEquals(2_000_000_000L, RingTimer.elapsed())
        RingTimer.cancel()
        assertNull(RingTimer.elapsed())
    }
}
