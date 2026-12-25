package quoi.utils.ui.screens

import quoi.QuoiMod.mc
import quoi.api.abobaui.AbobaUI
import quoi.api.events.GuiEvent
import quoi.api.events.RenderEvent
import quoi.api.events.core.on
import quoi.utils.ui.layout.Viewport
import quoi.utils.ui.rendering.UIRenderer

class UIOverlay(ui: AbobaUI, viewport: () -> Viewport) : UIHandler(AbobaUI.Instance(ui), viewport) {

    override val events = listOf(

        on<RenderEvent.Overlay>(register = false) {
            updateViewport()
            ui.ctx = ctx
            if (!mc.mouseHandler.isMouseGrabbed) updateMouse() // with a grabbed cursor nothing can be hovered
            ui.prepareFrame()
            UIRenderer.frame(ctx) {
                ui.render(true)
            }

            ui.render(false)
        },

        on<GuiEvent.Click>(register = false) {
            if (state) mouseClick(button) else mouseRelease(button)
        },

        on<GuiEvent.Key.Press>(register = false) {
            keyTyped(key)
        }
    )
}
