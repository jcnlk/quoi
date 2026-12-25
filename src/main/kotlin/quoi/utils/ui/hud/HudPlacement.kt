package quoi.utils.ui.hud

import quoi.utils.ui.data.Anchor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Distance in virtual pixels from [anchor] on the screen to the same point of the HUD.
 * Points inwards at the right and bottom edges
 */
data class HudPlacement(val anchor: Anchor, val x: Float, val y: Float) {

    fun left(canvasWidth: Float, width: Float) = resolve(anchor.x, x, canvasWidth, width)

    fun top(canvasHeight: Float, height: Float) = resolve(anchor.y, y, canvasHeight, height)

    companion object {
        val DEFAULT = HudPlacement(Anchor.TopLeft, 0f, 0f)

        // wide HUDs this close to an edge still belong to it
        private const val EDGE = 0.05f

        fun at(anchor: Anchor, left: Float, top: Float, width: Float, height: Float, canvasW: Float, canvasH: Float) =
            HudPlacement(
                anchor,
                offset(anchor.x, left, canvasW, width),
                offset(anchor.y, top, canvasH, height)
            )

        fun nearestAnchor(left: Float, top: Float, width: Float, height: Float, canvasW: Float, canvasH: Float) =
            Anchor.of(nearest(left, width, canvasW), nearest(top, height, canvasH))

        /**
         * HUDs larger than the screen can move until their edges touch it
         */
        fun clamp(position: Float, canvas: Float, size: Float): Float {
            val end = canvas - size
            return position.coerceIn(min(0f, end), max(0f, end))
        }

        private fun resolve(anchor: Float, offset: Float, canvas: Float, size: Float) =
            (canvas - size) * anchor + direction(anchor) * offset

        private fun offset(anchor: Float, position: Float, canvas: Float, size: Float) =
            direction(anchor) * (position - (canvas - size) * anchor) + 0f // no -0 in the config

        private fun direction(anchor: Float) = if (anchor == 1f) -1f else 1f

        private fun nearest(position: Float, size: Float, canvas: Float): Float {
            val before = position
            val after = canvas - position - size
            if (min(before, after) < canvas * EDGE && abs(before - after) > 1f) return if (before < after) 0f else 1f
            val centre = position + size / 2f
            return when {
                centre < canvas / 3f -> 0f
                centre > canvas * 2f / 3f -> 1f
                else -> 0.5f
            }
        }
    }
}
