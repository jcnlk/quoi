package quoi.api.abobaui.elements.impl

import net.minecraft.network.chat.Component
import quoi.QuoiMod.mc
import quoi.api.abobaui.constraints.Constraint
import quoi.api.abobaui.constraints.Positions
import quoi.api.abobaui.dsl.at
import quoi.api.abobaui.dsl.percent
import quoi.api.abobaui.dsl.px
import quoi.api.abobaui.elements.Element
import quoi.api.abobaui.elements.ElementScope
import quoi.api.colour.Colour
import quoi.utils.ChatUtils.literal
import quoi.utils.StringUtils.FORMATTING_CODE_PATTERN
import quoi.utils.StringUtils.noControlCodes
import quoi.utils.StringUtils.width
import quoi.utils.render.DrawContextUtils.drawText
import quoi.utils.ui.rendering.Font
import quoi.utils.ui.rendering.UIRenderer

open class Text(string: String, val font: Font, colour: Colour, constraints: Positions, size: Constraint.Size) :
    Element(constraints, colour) {

    protected var maxWidth: Constraint.Size? = null

    init {
        constraints.height = size
        usingCtx = font.name == "Minecraft"
    }

    open var text: String = string
        set(value) {
            if (field == value) return
            field = value
            redraw()
            previousHeight = 0f
        }

    protected var shadow: Boolean = false

    protected var previousHeight = 0f

    override fun prePosition() {
        if (maxWidth != null) {
            val limit = maxWidth!!.calculateSize(this, horizontal = true)
            val w = getTextWidth()

            if (w > limit && w > 0) {
                val ratio = limit / w
                val newH = height * ratio
                height = newH

                width = limit

                previousHeight = newH
            } else {
                if (constraints.width.undefined()) width = w
            }

            return
        }

        if (previousHeight != height) {
            previousHeight = height
            if (constraints.width.undefined()) width = getTextWidth()
        }
    }

    override fun draw() {
        drawText(text, colour = colour!!.rgb)
    }

    protected fun drawText(string: String, x: Float = this.x, y: Float = this.y, colour: Int) {
        if (font.name == "Minecraft" && !ui.customPass) {
            val fontScale = height / mc.font.lineHeight
            ctx.drawText(formatted(string), x, y, colour, fontScale, shadow)
        } else if (font.name != "Minecraft" && ui.customPass) {
            if (shadow) {
                val offset = height / 25f
                UIRenderer.formattedText(string, x + offset, y + offset, height, colour, font, shadow = true)
            }
            UIRenderer.formattedText(string, x, y, height, colour, font)
        }
    }

    private var formattedString: String? = null
    private var formattedText: Component = Component.empty()

    // minecraft caches the characters per component, so keep it while the text stays the same
    private fun formatted(string: String): Component {
        if (string != formattedString) {
            formattedString = string
            formattedText = literal(string.replace(FORMATTING_CODE_PATTERN) { "§${it.value[1]}" })
        }
        return formattedText
    }

    open fun getTextWidth(): Float = textWidth(text)

    protected fun textWidth(string: String) =
        if (font.name == "Minecraft") text.width(height / mc.font.lineHeight) else UIRenderer.textWidth(
            string.noControlCodes,
            height,
            font
        )

    companion object {
        var <E : Text> ElementScope<E>.string
            get() = element.text
            set(value) {
                element.text = value
            }

        var <E : Text> ElementScope<E>.shadow
            get() = element.shadow
            set(value) {
                element.shadow = value
            }

        /**
         * Subclass of [Text], where text is supplied from a function.
         *
         * NOTE: It should only be used if text changes really often.
         */
        inline fun ElementScope<*>.textSupplied(
            crossinline supplier: () -> Any?,
            font: Font = UIRenderer.defaultFont,
            colour: Colour = Colour.WHITE,
            pos: Positions = at(),
            size: Constraint.Size = 50.percent
        ): ElementScope<Text> = object : Text(supplier().toString(), font, colour, pos, size) {
            override fun draw() {
                // only update in the pass that draws this font
                if (ui.customPass != (font.name == "Minecraft")) text = supplier().toString()
                super.draw()
            }
        }.scope { /* no-op */ }

        fun ElementScope<Text>.maxWidth(size: Constraint.Size) {
            element.maxWidth = size
        }
    }
}
