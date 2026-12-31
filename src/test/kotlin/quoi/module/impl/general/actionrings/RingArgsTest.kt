package quoi.module.impl.general.actionrings

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RingArgsTest {
    @Test
    fun `value helpers reject bad input`() {
        assertEquals(true, RingArgs.bool(""))
        assertEquals(false, RingArgs.bool("off"))
        assertNull(RingArgs.bool("maybe"))
        assertNull(RingArgs.float("NaN", 0f, 1f))
        assertNull(RingArgs.float("2", 0f, 1f))
        assertEquals(0.5f, RingArgs.float("0.5", 0f, 1f))
        assertNull(RingArgs.int("x", 0, 5))
        assertNull(RingArgs.double("Infinity"))
    }
}
