package quoi.utils.ui.hud

import quoi.api.colour.Colour
import quoi.module.Module
import quoi.module.settings.UIComponent
import quoi.module.settings.impl.*
import quoi.utils.ui.data.TextAlignment
import quoi.utils.ui.hud.impl.ResizableHud
import quoi.utils.ui.hud.impl.TextHud

interface HudDSL {

    val hudModule: Module
        get() = this as Module

    fun <T : Hud> T.setting(desc: String = "") = HudComponent(name, this, desc)

    fun hud(name: String, toggleable: Boolean = true, block: Hud.Scope.() -> Unit) =
        Hud(name, hudModule, toggleable, block)

    fun textHud(
        name: String,
        colour: Colour = Colour.WHITE,
        font: TextHud.HudFont? = TextHud.HudFont.Minecraft,
        selectableAnchor: Boolean = true,
        alignment: TextAlignment? = null,
        toggleable: Boolean = true,
        block: TextHud.Scope.() -> Unit
    ): TextHud {
        val colourSetting = ColourPickerComponent("Colour", colour)
        val shadowSetting = SwitchComponent("Shadow", true)
        val fontSetting = font?.let { SegmentedComponent("Font", it) }
        val anchorSetting = if (selectableAnchor) SelectorComponent(
            LegacyPlacement.ANCHOR_KEY,
            TextHud.AnchorChoice.Auto,
            desc = "Point that stays in place when the text changes its length. Auto uses the nearest edge."
        ) else null
        val alignmentSetting = alignment?.let { SelectorComponent("Alignment", it) }

        val hud = TextHud(
            name,
            hudModule,
            toggleable,
            colourSetting,
            shadowSetting,
            fontSetting,
            anchorSetting,
            alignmentSetting,
            block
        )

        val settings = listOfNotNull<UIComponent<*>>(
            colourSetting,
            shadowSetting,
            fontSetting,
            anchorSetting,
            alignmentSetting
        ).toTypedArray()
        hud.withSettings(*settings)
        return hud
    }

    fun resizableHud(
        name: String,
        width: Float = 100f,
        height: Float = 100f,
        colour: Colour = Colour.WHITE,
        outline: Colour? = null,
        thickness: Float = 2.0f,
        toggleable: Boolean = true,
        block: ResizableHud.Scope.() -> Unit
    ): ResizableHud {
        val width = SliderComponent("Width", width, 10f, 10000f, 1f).hide()
        val height = SliderComponent("Height", height, 10f, 10000f, 1f).hide()
        val colour = ColourPickerComponent("Colour", colour, allowAlpha = true)
        val outlineColour = outline?.let { ColourPickerComponent("Outline colour", it, allowAlpha = true) }
        val outlineThickness =
            outline?.let { SliderComponent("Outline thickness", thickness, 1f, 10f, increment = 0.5f) }

        val hud =
            ResizableHud(name, hudModule, toggleable, width, height, colour, outlineColour, outlineThickness, block)

        val settings =
            listOfNotNull<UIComponent<*>>(width, height, colour, outlineColour, outlineThickness).toTypedArray()
        hud.withSettings(*settings)
        return hud
    }
}
