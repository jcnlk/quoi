package quoi.utils.ui.layout

import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * Canvas of a UI in virtual pixels. One virtual pixel is one window pixel at 1920x1080
 */
data class Viewport(val width: Float, val height: Float, val scale: Float) {

    fun snap(value: Float): Float = round(value * scale) / scale

    data class Extent(val width: Float, val height: Float)

    companion object {
        const val REFERENCE_WIDTH = 1920f
        const val REFERENCE_HEIGHT = 1080f
        const val MIN_MENU_SCALE = 0.75f
        const val MIN_FIT_SCALE = 0.5f

        fun hud(windowWidth: Int, windowHeight: Int, size: Float = 1f) =
            of(windowWidth, windowHeight, windowScale(windowWidth, windowHeight) * size)

        /**
         * Stops shrinking at [MIN_MENU_SCALE], or at [MIN_FIT_SCALE] if [content] would not fit
         */
        fun menu(windowWidth: Int, windowHeight: Int, size: Float = 1f, content: Extent? = null): Viewport {
            val preferred = windowScale(windowWidth, windowHeight).coerceAtLeast(MIN_MENU_SCALE) * size
            if (content == null) return of(windowWidth, windowHeight, preferred)
            val fitting = min(windowWidth / content.width, windowHeight / content.height)
            return of(windowWidth, windowHeight, min(preferred, max(fitting, MIN_FIT_SCALE)))
        }

        private fun windowScale(width: Int, height: Int) = min(width / REFERENCE_WIDTH, height / REFERENCE_HEIGHT)

        // a minimised window can have a size of 0
        private fun of(windowWidth: Int, windowHeight: Int, scale: Float): Viewport {
            val safeScale = scale.coerceAtLeast(0.01f)
            return Viewport(max(windowWidth, 1) / safeScale, max(windowHeight, 1) / safeScale, safeScale)
        }
    }
}
