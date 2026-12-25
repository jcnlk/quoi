package quoi.utils.ui.screens

import quoi.api.abobaui.AbobaUI
import quoi.api.events.core.EventListener
import quoi.api.events.core.EventManager
import quoi.api.events.core.Subscription
import quoi.utils.ui.layout.Viewport
import quoi.utils.ui.layout.Viewports

abstract class UIHandler(val ui: AbobaUI.Instance, private val viewport: () -> Viewport) : EventListener {

    abstract val events: List<Subscription<*>>

    open fun open() {
        ui.init(viewport())
        events.forEach { EventManager.register(it) }
    }

    open fun close() {
        ui.close()
        events.forEach { it.unregister() }
    }

    protected fun updateViewport() {
        val current = viewport()
        if (current != ui.viewport) ui.resize(current)
    }

    protected fun updateMouse() =
        ui.eventManager.onMouseMove(Viewports.mouseX(ui.viewport), Viewports.mouseY(ui.viewport))

    protected fun mouseClick(button: Int) = ui.eventManager.onMouseClick(button)
    protected fun mouseRelease(button: Int) = ui.eventManager.onMouseRelease(button)
    protected fun keyTyped(key: Int) = ui.eventManager.onKeyTyped(key)
    protected fun charTyped(char: Char) = ui.eventManager.onKeyTyped(char)
}
