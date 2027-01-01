package quoi.api.abobaui

import net.minecraft.client.gui.GuiGraphicsExtractor
import quoi.QuoiMod.mc
import quoi.api.abobaui.constraints.Constraints
import quoi.api.abobaui.dsl.px
import quoi.api.abobaui.elements.Element
import quoi.api.abobaui.elements.ElementScope
import quoi.api.abobaui.elements.impl.Group
import quoi.api.abobaui.elements.impl.Popup
import quoi.api.abobaui.elements.impl.PopupGroup
import quoi.api.abobaui.events.EventManager
import quoi.api.abobaui.events.Lifetime
import quoi.api.abobaui.operations.Operation
import quoi.api.abobaui.operations.OperationHost
import quoi.utils.render.DrawContextUtils.withMatrix
import quoi.utils.ui.layout.Viewport
import quoi.utils.ui.layout.Viewports
import quoi.utils.ui.rendering.UIRenderer

// heavily inspired by stivais' auroraui. I'm too stupid for this
class AbobaUI(val title: String) {

    val main = Group(Constraints(0.px, 0.px, 0.px, 0.px)).also { it.ui = this }

    lateinit var ctx: GuiGraphicsExtractor

    val eventManager = EventManager(this)

    var viewport = Viewport(1f, 1f, 1f)
        private set

    var recalculateMouse = false

    var initialised = false

    var debug = false

    var customPass = true

    internal var layoutDirty = true

    inline val mx: Float
        get() = eventManager.mouseX

    inline val my: Float
        get() = eventManager.mouseY

    inline var clipboard: String?
        get() = mc.keyboardHandler.clipboard
        set(value) {
            mc.keyboardHandler.clipboard = value ?: ""
        }

    private class RegisteredOperation(val operation: Operation, val scope: ElementScope<*>?) {
        private val attachment = scope?.element?.operationAttachment ?: 0
        private val host = generateSequence(scope?.element) { it.parent }.firstNotNullOfOrNull { it as? OperationHost }

        val paused: Boolean get() = host?.runsOperations == false

        fun isCurrent() = scope == null || (attachment == scope.element.operationAttachment && scope.isCurrent())
    }

    private val operations = arrayListOf<RegisteredOperation>()

    internal val dismissiblePopups = arrayListOf<Popup>()

    fun init(viewport: Viewport) {
        applyViewport(viewport)

        main.size()
        main.positionChildren()
        main.clip()

        if (!initialised) {
            main.init()
            initialised = true
        }

        recalculateMouse = true
    }

    fun prepareFrame() {
        operations.toList().forEach {
            if (it.paused) return@forEach
            // an earlier operation can retire entries that are still in this frame's snapshot
            if (it.isCurrent() && it.operation.run()) operations.remove(it)
        }
        if (layoutDirty) {
            layoutDirty = false
            main.prepareLayout()
            recalculateMouse = true
        }
        if (recalculateMouse) {
            eventManager.recalculate()
            recalculateMouse = false
        }
    }

    fun render(custom: Boolean, popups: Boolean = false) {
        customPass = custom
        if (custom) {
            UIRenderer.push()
            UIRenderer.scale(viewport.scale, viewport.scale)
            main.children?.forEach { if (it is PopupGroup == popups) it.render() }
            UIRenderer.pop()
        } else {
            ctx.withMatrix(scale = Viewports.guiFactor(viewport)) { main.render() }
            // vanilla text covers everything drawn before it
            UIRenderer.frame(ctx) { render(custom = true, popups = true) }
        }
    }

    fun close() {
        // otherwise drags continue after reopening
        if (eventManager.mouseDown) for (button in 0..2) eventManager.onMouseRelease(button)
        dismissiblePopups.toList().asReversed().forEach { it.closePopup(false) }
        unfocus()
        eventManager.postToAll(Lifetime.Uninitialised, main)
        initialised = false
    }

    fun resize(viewport: Viewport) {
        applyViewport(viewport)
        main.redraw()
    }

    private fun applyViewport(viewport: Viewport) {
        this.viewport = viewport
        main.constraints.width = viewport.width.px
        main.constraints.height = viewport.height.px
    }

    fun focus(element: Element) {
        eventManager.focused = element
    }

    fun unfocus() {
        eventManager.focused = null
    }

    fun dismissPopup() = dismissiblePopups.removeLastOrNull()?.closePopup(false) != null

    fun addOperation(operation: Operation) = addOperation(operation, null)

    internal fun addOperation(operation: Operation, scope: ElementScope<*>?) {
        if (scope != null && (!scope.element.isAttached() || !scope.isCurrent())) return
        val entry = RegisteredOperation(operation, scope)
        // the first run can detach the element or refresh the group before it returns
        if (!operation.run() && entry.isCurrent()) operations.add(entry)
    }

    internal fun removeRetiredOperations() {
        operations.removeIf { !it.isCurrent() }
    }

    class Instance(val title: String, private val block: ElementScope<Group>.() -> Unit) {
        private var _ui: AbobaUI? = null

        internal constructor(ui: AbobaUI) : this(ui.title, {}) {
            _ui = ui
        }

        var ctx: GuiGraphicsExtractor
            get() = ui.ctx
            set(value) {
                ui.ctx = value
            }

        val ui: AbobaUI
            get() {
                if (_ui == null) {
                    _ui = AbobaUI(title)
                    ElementScope(_ui!!.main).apply(block)
                }
                return _ui!!
            }

        val eventManager: EventManager
            get() = ui.eventManager

        val viewport: Viewport
            get() = ui.viewport

        fun init(viewport: Viewport) = ui.init(viewport)

        fun prepareFrame() = ui.prepareFrame()

        fun render(custom: Boolean = true) = ui.render(custom)

        fun close() = ui.close()

        fun resize(viewport: Viewport) = ui.resize(viewport)
    }
}
