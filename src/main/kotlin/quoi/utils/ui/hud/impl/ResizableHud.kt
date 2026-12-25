package quoi.utils.ui.hud.impl

import quoi.api.abobaui.constraints.impl.measurements.Pixel
import quoi.api.abobaui.dsl.*
import quoi.api.colour.Colour
import quoi.module.Module
import quoi.module.settings.impl.ColourPickerComponent
import quoi.module.settings.impl.SliderComponent
import quoi.utils.ui.hud.Hud
import quoi.utils.ui.hud.ScopedHud

class ResizableHud(
    name: String,
    module: Module,
    toggleable: Boolean = true,
    private val width: SliderComponent<Float>,
    private val height: SliderComponent<Float>,
    private val colour: ColourPickerComponent,
    private val outline: ColourPickerComponent?,
    private val thickness: SliderComponent<Float>?,
    content: Scope.() -> Unit
) : ScopedHud<ResizableHud.Scope>(name, module, toggleable, content) {

    class Scope(
        parent: Hud.Scope,
        val width: Pixel,
        val height: Pixel,
        val colour: Colour,
        val outline: Colour,
        val thickness: Pixel
    ) : Hud.Scope(parent.element, parent.preview)

    override fun createScope(base: Hud.Scope): Scope {
        return Scope(
            parent = base,
            width = width.value.px,
            height = height.value.px,
            colour = colour.value,
            outline = outline?.value ?: Colour.WHITE,
            thickness = thickness?.value?.px ?: 0.px
        )
    }
}
