package quoi.utils.ui

import com.google.gson.JsonParser
import quoi.utils.ui.data.Anchor
import quoi.utils.ui.hud.HudPlacement
import quoi.utils.ui.hud.LegacyPlacement
import quoi.utils.ui.hud.PlacementSetting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HudPlacementTest {
    private fun anchorOf(left: Float, top: Float, width: Float = 300f, height: Float = 100f) =
        HudPlacement.nearestAnchor(left, top, width, height, 1920f, 1080f)

    @Test
    fun `every anchor restores the position it was created from`() {
        for (anchor in Anchor.entries) {
            val placement = HudPlacement.at(anchor, 700f, 400f, 300f, 100f, 1920f, 1080f)
            assertEquals(700f, placement.left(1920f, 300f), 0.001f, "$anchor")
            assertEquals(400f, placement.top(1080f, 100f), 0.001f, "$anchor")
        }
    }

    @Test
    fun `distance to the edge is kept on wider canvases`() {
        val placement = HudPlacement.at(Anchor.TopRight, 1600f, 20f, 300f, 100f, 1920f, 1080f)
        assertEquals(HudPlacement(Anchor.TopRight, 20f, 20f), placement)
        assertEquals(2560f - 320f, placement.left(2560f, 300f))
    }

    @Test
    fun `content grows away from the anchor`() {
        val right = HudPlacement(Anchor.TopRight, 20f, 20f)
        assertEquals(1900f, right.left(1920f, 300f) + 300f)
        assertEquals(1900f, right.left(1920f, 560f) + 560f)
        val centre = HudPlacement(Anchor.Centre, 0f, 0f)
        assertEquals(960f, centre.left(1920f, 300f) + 150f)
        assertEquals(960f, centre.left(1920f, 560f) + 280f)
    }

    @Test
    fun `anchor follows the third the hud is in`() {
        assertEquals(Anchor.TopLeft, anchorOf(20f, 20f))
        assertEquals(Anchor.TopCentre, anchorOf(810f, 20f))
        assertEquals(Anchor.CentreRight, anchorOf(1500f, 490f))
        assertEquals(Anchor.BottomRight, anchorOf(1600f, 960f))
    }

    @Test
    fun `wide huds at an edge stay there`() {
        assertEquals(Anchor.TopLeft, anchorOf(20f, 20f, width = 1300f))
        assertEquals(Anchor.TopRight, anchorOf(600f, 20f, width = 1300f))
        assertEquals(Anchor.TopCentre, anchorOf(20f, 20f, width = 1880f))
    }

    @Test
    fun `clamp keeps huds visible`() {
        assertEquals(0f, HudPlacement.clamp(-50f, 1920f, 300f))
        assertEquals(1620f, HudPlacement.clamp(1800f, 1920f, 300f))
        assertEquals(-80f, HudPlacement.clamp(-200f, 1920f, 2000f))
        assertEquals(0f, HudPlacement.clamp(30f, 1920f, 2000f))
    }

    @Test
    fun `placement survives saving`() {
        val saved = PlacementSetting().apply { value = HudPlacement(Anchor.BottomCentre, -12.5f, 40f) }.write()
        assertEquals(
            HudPlacement(Anchor.BottomCentre, -12.5f, 40f),
            PlacementSetting().apply { read(saved) }.value
        )
    }

    @Test
    fun `unknown placements are ignored`() {
        val setting = PlacementSetting()
        setting.read(JsonParser.parseString("""{"anchor":"Nowhere","x":5,"y":5}"""))
        setting.read(JsonParser.parseString("""{"anchor":"TopRight","x":"abc","y":5}"""))
        setting.read(JsonParser.parseString("3"))
        assertEquals(HudPlacement.DEFAULT, setting.value)
    }

    @Test
    fun `old configs are recognised and kept until converted`() {
        val old = JsonParser.parseString("""{"x":80.0,"y":10.0,"scale":1.5,"Anchor":"Top Right"}""").asJsonObject
        assertTrue(LegacyPlacement.isLegacy(old))
        val legacy = assertNotNull(LegacyPlacement.read(old))
        assertEquals(Anchor.TopRight, legacy.pivot)
        assertEquals(0.8f * 1920f - 200f, legacy.left(1920f, 200f), 0.01f)

        val setting = PlacementSetting().apply { this.legacy = legacy }
        val restored = PlacementSetting().apply { read(setting.write()) }
        assertEquals(legacy, restored.legacy)

        setting.value = HudPlacement.DEFAULT
        assertNull(setting.legacy)
        old.add("placement", setting.write())
        assertFalse(LegacyPlacement.isLegacy(old))
    }
}
