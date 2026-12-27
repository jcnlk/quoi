package quoi.api.abobaui.elements.impl

import quoi.api.abobaui.constraints.Constraints
import quoi.api.abobaui.constraints.impl.size.Bounding
import quoi.api.abobaui.dsl.px
import quoi.api.abobaui.dsl.seconds
import quoi.api.abobaui.elements.BlankElement
import quoi.api.abobaui.elements.Element
import quoi.api.abobaui.elements.ElementScope
import quoi.api.animations.Animation

/**
 * # Scrollable
 *
 * This element implements scrolling.
 *
 * If height is [Bounding], you will be able to scroll until the size is 0,
 * otherwise it will scroll until there isn't more elements to show.
 */
class Scrollable(constraints: Constraints) : BlankElement(constraints) {

    init {
        scissors = true

        if (constraints.width.undefined()) constraints.width = Bounding
        if (constraints.height.undefined()) constraints.height = Bounding
    }

    private var offsetY: Float = 0f

    /**
     * Current scroll position, for restoring a rebuilt list.
     */
    val scrollOffset: Float get() = offsetY

    private var fromY = 0f
    private var toY = 0f

    private var animationY: Animation? = null

    override fun prePosition() {
        animationY?.let { anim ->
            val progress = anim.get()
            val newOffset = fromY + (toY - fromY) * progress

            val limit = scrollLimit()

            if (limit == 0f) {
                offsetY = 0f
                animationY = null
                return
            }

            offsetY = newOffset.coerceIn(0f, limit)

            // stop anim if finished or cant scroll further
            if (anim.finished || newOffset < 0f || newOffset > limit) {
                animationY = null
            }
            redraw()
        }
    }

    override fun postPosition() {
        val limit = scrollLimit()
        if (offsetY <= limit) return
        offsetY = limit
        redraw()
    }

    private fun scrollLimit(): Float {
        if (constraints.height is Bounding) return height + offsetY
        return (Bounding.calculateSize(this, false) - height).coerceAtLeast(0f)
    }

    // idk how to feel about this
    override fun position(element: Element, newX: Float, newY: Float) {
        element.internalX = element.constraints.x.calculatePos(element, true)
        element.internalY = element.constraints.y.calculatePos(element, false)
        element.x = element.internalX + newX
        element.y = element.internalY + newY - offsetY
        // only a plain Bounding height shrinks while scrolling
        if (constraints.height is Bounding) element.internalY -= offsetY
    }

    override fun getDefaultPositions() = 0.px to 0.px

    /**
     * Starts an animation to scroll by an amount.
     */
    fun scroll(amount: Float, duration: Float, style: Animation.Style) {
        fromY = offsetY
        toY = offsetY + amount
        animationY = Animation(duration, style)
    }

    companion object {
        /**
         * Invokes [Scrollable.scroll] and redraws the element.
         *
         * Also tells the element to [redraw].
         */
        fun ElementScope<Scrollable>.scroll(
            amount: Float,
            duration: Float = 0.15.seconds,
            style: Animation.Style = Animation.Style.EaseOutQuint
        ) {
            element.scroll(amount, duration, style)
            element.redraw()
        }
    }
}
