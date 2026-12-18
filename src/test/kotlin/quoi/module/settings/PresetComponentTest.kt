package quoi.module.settings

import com.google.gson.JsonObject
import org.junit.jupiter.api.Test
import quoi.module.settings.impl.PresetComponent
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PresetComponentTest {
    private var current = 0
    private val store = mutableMapOf<String, JsonObject>()
    private val presets = PresetComponent(
        "Presets",
        store,
        capture = { JsonObject().apply { addProperty("value", current) } },
        apply = { current = it["value"].asInt },
    )

    @Test
    fun `saving under an existing name overwrites it case-insensitively`() {
        current = 1
        assertEquals("Main", presets.save("  Main "))
        current = 2
        assertEquals("Main", presets.save("main"))

        assertEquals(setOf("Main"), store.keys)
        assertEquals(2, store.getValue("Main")["value"].asInt)
        assertNull(presets.save("   "))
    }

    @Test
    fun `loading applies the preset and marks it active`() {
        current = 5
        presets.save("Five")
        current = 0

        assertTrue(presets.load("FIVE"))
        assertEquals(5, current)
        assertEquals("Five", presets.active)
        assertFalse(presets.load("Missing"))
    }

    @Test
    fun `deleting removes the preset and clears the active mark`() {
        presets.save("Gone")
        assertTrue(presets.delete("gone"))
        assertTrue(store.isEmpty())
        assertNull(presets.active)
    }

    @Test
    fun `resetting keeps saved presets`() {
        presets.save("Kept")
        presets.reset()
        assertEquals(setOf("Kept"), store.keys)
    }

    @Test
    fun `loaded follows the current settings`() {
        current = 1
        presets.save("One")
        assertEquals("One", presets.loaded)

        current = 2
        assertNull(presets.loaded)
        assertEquals("One", presets.changed)

        current = 1
        assertEquals("One", presets.loaded)
        assertNull(presets.changed)
    }

    @Test
    fun `entries without a matching setting are ignored when matching`() {
        current = 3
        store["Old"] = JsonObject().apply {
            addProperty("value", 3)
            addProperty("Preset name", "Old")
        }

        assertEquals(listOf("Old"), presets.matching())
        assertEquals("Old", presets.loaded)
    }

    @Test
    fun `matching another preset isn't shown as changed`() {
        current = 1
        presets.save("One")
        current = 2
        presets.save("Two")
        presets.load("One")

        current = 2
        assertEquals("Two", presets.loaded)
        assertNull(presets.changed)
    }
}
