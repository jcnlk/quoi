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
        const val MIN_SCALE = 0.75f
        const val MIN_FIT_SCALE = 0.5f

        fun hud(windowWidth: Int, windowHeight: Int) =
            of(windowWidth, windowHeight, readableScale(windowWidth, windowHeight))

        /**
         * Shrinks below [MIN_SCALE] down to [MIN_FIT_SCALE] if [content] would not fit
         */
        fun menu(windowWidth: Int, windowHeight: Int, content: Extent? = null): Viewport {
            val preferred = readableScale(windowWidth, windowHeight)
            if (content == null) return of(windowWidth, windowHeight, preferred)
            val fitting = min(windowWidth / content.width, windowHeight / content.height)
            return of(windowWidth, windowHeight, min(preferred, max(fitting, MIN_FIT_SCALE)))
        }

        // small windows would make text unreadable
        private fun readableScale(width: Int, height: Int) =
            min(width / REFERENCE_WIDTH, height / REFERENCE_HEIGHT).coerceAtLeast(MIN_SCALE)

        // a minimised window can have a size of 0
        private fun of(windowWidth: Int, windowHeight: Int, scale: Float): Viewport {
            val safeScale = scale.coerceAtLeast(0.01f)
            return Viewport(max(windowWidth, 1) / safeScale, max(windowHeight, 1) / safeScale, safeScale)
        }
    }
}
