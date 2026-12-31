package quoi.module.impl.misc.customtriggers

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import quoi.module.impl.misc.customtriggers.triggers.HealthLossTrigger
import quoi.module.impl.misc.customtriggers.triggers.HealthLossTrigger.ThresholdUnit
import quoi.module.impl.misc.customtriggers.triggers.SoundTrigger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HealthLossTriggerTest {
    @ParameterizedTest
    @CsvSource(
        // threshold, unit, previous, health, max, expected
        "50, PERCENT, 600, 499, 1000, true",
        "50, PERCENT, 500, 499, 1000, true",
        "50, PERCENT, 499, 300, 1000, false",
        "50, PERCENT, 900, 500, 1000, false",
        "300, HEALTH, 310, 299, 1000, true",
        "50, PERCENT, 10, 4, 0, false",
    )
    fun `starts only when health crosses below the threshold`(
        threshold: Int,
        unit: ThresholdUnit,
        previous: Int,
        health: Int,
        max: Int,
        expected: Boolean
    ) {
        val trigger = HealthLossTrigger(threshold, unit)
        assertEquals(expected, trigger.matches(TriggerContext.Health(previous - health, health, max)))
    }

    @Test
    fun `sound values match at editor precision`() {
        val trigger = SoundTrigger("minecraft:block.note_block.harp", volume = 1f, pitch = 1.5f)
        assertTrue(trigger.matches(TriggerContext.Sound("minecraft:block.note_block.harp", 1f, 1.4983071f)))
        assertFalse(trigger.matches(TriggerContext.Sound("minecraft:block.note_block.harp", 1f, 1.4142135f)))
    }
}
