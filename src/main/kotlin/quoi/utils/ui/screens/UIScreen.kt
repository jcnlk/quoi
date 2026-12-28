//~ gui_extraction

package quoi.utils.ui.screens

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import quoi.QuoiMod.mc
import quoi.api.abobaui.AbobaUI
import quoi.api.input.Keybinds
import quoi.api.input.Keyboard.Modifier.isEditKeyDown
import quoi.utils.ui.layout.Viewport
import quoi.utils.ui.layout.Viewports
import quoi.utils.ui.rendering.UIRenderer

class UIScreen(
    val instance: AbobaUI.Instance,
    val background: Boolean = true,
    private val viewport: () -> Viewport = { Viewports.menu() },
    val parent: Screen? = null,
) : Screen(Component.literal(instance.title)) {

    override fun init() = instance.init(viewport())

    private fun updateViewport() {
        // rescaling mid drag would pull the element away from the cursor
        if (instance.eventManager.mouseDown) return
        val current = viewport()
        if (current != instance.viewport) instance.resize(current)
    }

    override fun extractRenderState(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, deltaTicks: Float) {
        instance.ctx = ctx
        updateViewport()
        instance.eventManager.onMouseMove(Viewports.mouseX(instance.viewport), Viewports.mouseY(instance.viewport))
        instance.prepareFrame()
        UIRenderer.frame(ctx) {
            instance.render(true)
        }
        instance.render(false)
        super.extractRenderState(ctx, mouseX, mouseY, deltaTicks)
    }

    override fun mouseClicked(mouseButtonEvent: MouseButtonEvent, doubled: Boolean) =
        instance.eventManager.onMouseClick(mouseButtonEvent.button())

    override fun mouseReleased(mouseButtonEvent: MouseButtonEvent): Boolean {
        instance.eventManager.onMouseRelease(mouseButtonEvent.button())
        return super.mouseReleased(mouseButtonEvent)
    }

    override fun keyPressed(keyEvent: KeyEvent): Boolean {
        if (keyEvent.key == Keybinds.KEY_ESCAPE && instance.ui.dismissPopup()) return true
        val a = instance.eventManager.onKeyTyped(keyEvent.key)

        val ctrlHotkeys = mapOf(
            Keybinds.KEY_V to 'v',
            Keybinds.KEY_C to 'c',
            Keybinds.KEY_W to 'w',
            Keybinds.KEY_X to 'x',
            Keybinds.KEY_A to 'a'
        )
        val shortcut = ctrlHotkeys[keyEvent.key]
        var b = false
        if (isEditKeyDown && shortcut != null) {
            b = instance.eventManager.onKeyTyped(shortcut)
        }
        return a || b || super.keyPressed(keyEvent)
    }

    override fun keyReleased(keyEvent: KeyEvent) = instance.eventManager.onKeyReleased(keyEvent.key)

    override fun charTyped(characterEvent: CharacterEvent) =
        if (characterEvent.isAllowedChatCharacter) instance.eventManager.onKeyTyped(
            characterEvent.codepoint.toChar()
        ) else false

    override fun mouseScrolled(mouseX: Double, mouseY: Double, horizontalAmount: Double, verticalAmount: Double) =
        instance.eventManager.onMouseScroll(verticalAmount.toFloat())

    override fun removed() {
        instance.close()
        super.removed()
    }

    override fun onClose() = mc.gui.setScreen(parent)

    override fun isPauseScreen() = false

    override fun extractBackground(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, deltaTicks: Float) {
        if (background) super.extractBackground(guiGraphics, mouseX, mouseY, deltaTicks)
    }

    companion object {
        fun open(ui: AbobaUI.Instance, background: Boolean = true, viewport: () -> Viewport = { Viewports.menu() }) =
            mc.schedule {
                mc.gui.setScreen(UIScreen(ui, background, viewport))
            }
    }
}
