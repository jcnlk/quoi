package quoi.utils.ui.screens

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket
import quoi.QuoiMod.mc
import quoi.api.abobaui.AbobaUI
import quoi.api.events.GuiEvent
import quoi.api.events.PacketEvent
import quoi.api.events.core.on
import quoi.api.input.Keybinds
import quoi.api.input.Keyboard.Modifier.isEditKeyDown
import quoi.utils.equalsOneOf
import quoi.utils.ui.layout.Viewport
import quoi.utils.ui.rendering.UIRenderer

class UIContainer(ui: AbobaUI.Instance, viewport: () -> Viewport, val cancelling: Boolean = true) :
    UIHandler(ui, viewport) {

    constructor(ui: AbobaUI, viewport: () -> Viewport, cancelling: Boolean = true) :
        this(AbobaUI.Instance(ui), viewport, cancelling)

    private var open = false
    private var ownerScreen: Screen? = null

    override fun open() {
        if (open) return
        ownerScreen = mc.gui.screen() ?: return
        open = true
        super.open()
    }

    override fun close() {
        if (!open) return
        open = false
        ownerScreen = null
        super.close()
    }

    private fun render(ctx: GuiGraphicsExtractor, cancel: () -> Unit) {
        updateViewport()

        ui.ctx = ctx
        updateMouse()

        ui.prepareFrame()
        UIRenderer.frame(ctx) {
            ui.render(true)
        }
        ui.render(false)
        if (cancelling) cancel()
    }

    override val events = listOf(

        if (cancelling)
            on<GuiEvent.Draw>(register = false) { render(ctx, ::cancel) }
        else
            on<GuiEvent.DrawTooltip>(register = false) { render(ctx, ::cancel) },

        on<GuiEvent.Click>(register = false) {
            if (state) mouseClick(button) else mouseRelease(button)
            if (cancelling) cancel()
        },

        on<GuiEvent.Key.Press>(register = false) {
            keyTyped(key)

            val ctrlHotkeys = mapOf(
                Keybinds.KEY_V to 'v',
                Keybinds.KEY_C to 'c',
                Keybinds.KEY_W to 'w',
                Keybinds.KEY_X to 'x',
                Keybinds.KEY_A to 'a'
            )
            val shortcut = ctrlHotkeys[key]
            if (isEditKeyDown && shortcut != null) {
                charTyped(shortcut)
            }

            if (!key.equalsOneOf(Keybinds.KEY_E, Keybinds.KEY_ESCAPE) && cancelling) cancel()
        },

        on<GuiEvent.Char>(register = false) {
            charTyped(char)
        },

        on<GuiEvent.Removed>(register = false) {
            if (screen === ownerScreen) close()
        },

        on<PacketEvent.Received>(register = false) {
            if (packet is ClientboundContainerClosePacket) close()
        },

        on<GuiEvent.DrawBackground>(register = false) {
            if (cancelling) cancel()
        }
    )
}
