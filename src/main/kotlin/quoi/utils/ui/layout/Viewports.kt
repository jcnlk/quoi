package quoi.utils.ui.layout

import quoi.QuoiMod.mc
import quoi.api.input.Mouse
import quoi.module.impl.render.clickgui.impl.VisualsSettings

/**
 * The only place that reads the window size for UIs, use `ui.main` everywhere else
 */
object Viewports {
    private const val MAXIMISED = 0.8f

    fun hud(): Viewport = Viewport.hud(mc.window.width, mc.window.height, VisualsSettings.hudSize / 100f)

    fun menu(content: Viewport.Extent? = null): Viewport =
        Viewport.menu(mc.window.width, mc.window.height, VisualsSettings.menuSize / 100f, content)

    /**
     * Canvas old configs were made for. The game often starts in a small window, so that falls back to the monitor size
     */
    fun legacyHud(): Viewport {
        val window = mc.window
        val monitor = window.findBestMonitor()?.currentMode()
        val covers = monitor == null ||
            (window.width >= monitor.width * MAXIMISED && window.height >= monitor.height * MAXIMISED)
        return if (covers) Viewport.hud(window.width, window.height) else Viewport.hud(monitor.width, monitor.height)
    }

    fun guiFactor(viewport: Viewport): Float = viewport.scale / mc.window.guiScale.coerceAtLeast(1)

    /**
     * Window pixels per screen coordinate, above 1 on HiDPI displays
     */
    fun pixelRatio(): Float {
        val screenWidth = mc.window.screenWidth
        return if (screenWidth == 0) 1f else mc.window.width.toFloat() / screenWidth
    }

    fun mouseX(viewport: Viewport): Float = Mouse.mx * pixelRatio() / viewport.scale

    fun mouseY(viewport: Viewport): Float = Mouse.my * pixelRatio() / viewport.scale
}
