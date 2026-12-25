package quoi.utils.ui

import quoi.utils.ui.layout.Viewport
import kotlin.test.Test
import kotlin.test.assertEquals

class ViewportTest {
    @Test
    fun `a full hd window is not scaled`() {
        assertEquals(Viewport(1920f, 1080f, 1f), Viewport.hud(1920, 1080))
        assertEquals(Viewport(1920f, 1080f, 1f), Viewport.menu(1920, 1080))
    }

    @Test
    fun `huds use the same canvas at every 16 to 9 resolution`() {
        for ((width, height) in listOf(1280 to 720, 1600 to 900, 2560 to 1440, 3840 to 2160)) {
            val viewport = Viewport.hud(width, height)
            assertEquals(1920f, viewport.width, 0.01f)
            assertEquals(1080f, viewport.height, 0.01f)
        }
    }

    @Test
    fun `other aspect ratios only extend the canvas`() {
        assertEquals(2560f, Viewport.hud(3413, 1440).width, 1f)
        assertEquals(1080f, Viewport.hud(3413, 1440).height, 0.01f)
        assertEquals(1920f, Viewport.hud(1440, 1080).width, 0.01f)
        assertEquals(1440f, Viewport.hud(1440, 1080).height, 0.01f)
    }

    @Test
    fun `menus stop shrinking while they are readable`() {
        val viewport = Viewport.menu(854, 480)
        assertEquals(Viewport.MIN_MENU_SCALE, viewport.scale)
        assertEquals(854 / 0.75f, viewport.width, 0.01f)
    }

    @Test
    fun `menus shrink further to fit their content but never grow for it`() {
        assertEquals(854 / 1595f, Viewport.menu(854, 480, content = Viewport.Extent(1595f, 45f)).scale, 0.001f)
        assertEquals(1f, Viewport.menu(1920, 1080, content = Viewport.Extent(500f, 45f)).scale)
        assertEquals(
            Viewport.MIN_FIT_SCALE,
            Viewport.menu(640, 360, content = Viewport.Extent(5000f, 45f)).scale
        )
    }

    @Test
    fun `size preference scales on top of the window`() {
        assertEquals(1.5f, Viewport.hud(1920, 1080, 1.5f).scale)
        assertEquals(3f, Viewport.menu(3840, 2160, 1.5f).scale)
    }

    @Test
    fun `minimised windows stay valid`() {
        val viewport = Viewport.hud(0, 0)
        assertEquals(true, viewport.width.isFinite() && viewport.scale > 0f)
    }
}
