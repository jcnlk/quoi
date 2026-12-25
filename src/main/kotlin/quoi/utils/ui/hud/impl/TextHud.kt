package quoi.utils.ui.hud.impl

import com.google.gson.JsonObject
import quoi.api.abobaui.elements.impl.Group
import quoi.api.abobaui.elements.impl.layout.Column
import quoi.api.colour.Colour
import quoi.module.Module
import quoi.module.settings.impl.ColourPickerComponent
import quoi.module.settings.impl.SegmentedComponent
import quoi.module.settings.impl.SelectorComponent
import quoi.module.settings.impl.SwitchComponent
import quoi.utils.ui.data.Anchor
import quoi.utils.ui.data.TextAlignment
import quoi.utils.ui.hud.Hud
import quoi.utils.ui.hud.ScopedHud
import quoi.utils.ui.rendering.Font
import quoi.utils.ui.rendering.UIRenderer.customFont
import quoi.utils.ui.rendering.UIRenderer.minecraftFont
import quoi.api.abobaui.elements.Element as AbobaElement

class TextHud(
    name: String,
    module: Module,
    toggleable: Boolean,
    val colourSetting: ColourPickerComponent,
    val shadowSetting: SwitchComponent,
    val fontSetting: SegmentedComponent<HudFont>?,
    val anchorSetting: SelectorComponent<AnchorChoice>?,
    val alignmentSetting: SelectorComponent<TextAlignment>?,
    content: Scope.() -> Unit
) : ScopedHud<TextHud.Scope>(name, module, toggleable, content) {

    override val pinnedAnchor: Anchor? get() = anchorSetting?.selected?.anchor
    private val alignment: TextAlignment get() = alignmentSetting?.selected ?: TextAlignment.Left
    private val font: Font get() = (fontSetting?.selected ?: HudFont.Minecraft).get()

    private var alignmentParent: AbobaElement? = null

    class Scope(parent: Hud.Scope, val font: Font, private val colourSupplier: () -> Colour, val shadow: Boolean) :
        Hud.Scope(parent.element, parent.preview) {
        val colour: Colour get() = colourSupplier()
    }

    override fun createScope(base: Hud.Scope): Scope {
        val element = base.element

        alignmentSetting?.onValueChanged { _, _ ->
            if (element.ui.initialised) {
                base.rebuildHuds()
            }
        }

        if (alignmentSetting != null && alignmentParent != element) {
            alignmentParent = element
            base.operation {
                if (align(element, alignment)) element.redraw()
                false
            }
        }

        return Scope(base, font, { colourSetting.value }, shadowSetting.value)
    }

    private fun align(parent: AbobaElement, alignment: TextAlignment): Boolean {
        var changed = false
        parent.children?.forEach { child ->
            val x = child.constraints.x
            if (x.undefined() || TextAlignment.entries.any { it.position == x }) {
                if (x != alignment.position) {
                    child.constraints.x = alignment.position
                    changed = true
                }
            }
            if (child is Group || child is Column) {
                changed = align(child, alignment) || changed
            }
        }
        return changed
    }

    override fun readLegacy(json: JsonObject) {
        super.readLegacy(json)
        // top left was the default, so most likely nobody picked it
        if (anchorSetting?.selected == AnchorChoice.TopLeft) anchorSetting.selected = AnchorChoice.Auto
    }

    @Suppress("unused")
    enum class AnchorChoice(val anchor: Anchor?) {
        Auto(null),
        TopLeft(Anchor.TopLeft),
        TopCentre(Anchor.TopCentre),
        TopRight(Anchor.TopRight),
        CentreLeft(Anchor.CentreLeft),
        Centre(Anchor.Centre),
        CentreRight(Anchor.CentreRight),
        BottomLeft(Anchor.BottomLeft),
        BottomCentre(Anchor.BottomCentre),
        BottomRight(Anchor.BottomRight)
    }

    enum class HudFont {
        Minecraft,
        Custom;

        fun get() = if (this == Minecraft) minecraftFont else customFont
    }
}
