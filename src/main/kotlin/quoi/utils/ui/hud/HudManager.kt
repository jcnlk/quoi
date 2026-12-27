package quoi.utils.ui.hud

import com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import quoi.QuoiMod.mc
import quoi.api.abobaui.constraints.Constraint
import quoi.api.abobaui.constraints.Positions
import quoi.api.abobaui.constraints.impl.measurements.Animatable
import quoi.api.abobaui.constraints.impl.size.Bounding
import quoi.api.abobaui.constraints.impl.size.Copying
import quoi.api.abobaui.dsl.*
import quoi.api.abobaui.elements.Element
import quoi.api.abobaui.elements.ElementScope
import quoi.api.abobaui.elements.Layout
import quoi.api.abobaui.elements.Layout.Companion.divider
import quoi.api.abobaui.elements.Layout.Companion.section
import quoi.api.abobaui.elements.impl.Block.Companion.outline
import quoi.api.abobaui.elements.impl.Popup
import quoi.api.abobaui.elements.impl.Text.Companion.textSupplied
import quoi.api.abobaui.elements.impl.popup
import quoi.api.animations.Animation
import quoi.api.colour.Colour
import quoi.api.colour.withAlpha
import quoi.api.events.GuiEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.on
import quoi.api.input.Keybinds
import quoi.config.Config
import quoi.module.impl.render.clickgui.ClickGui
import quoi.module.settings.UIComponent
import quoi.module.settings.impl.ColourPickerComponent
import quoi.utils.Scheduler.scheduleTask
import quoi.utils.StringUtils.toFixed
import quoi.utils.ThemeManager.theme
import quoi.utils.inGame
import quoi.utils.ui.layout.Viewports
import quoi.utils.ui.popupX
import quoi.utils.ui.popupY
import quoi.utils.ui.rendering.UIRenderer
import quoi.utils.ui.screens.UIContainer
import quoi.utils.ui.screens.UIOverlay
import quoi.utils.ui.screens.UIScreen.Companion.open
import kotlin.math.abs

object HudManager : EventListener {
    val huds = arrayListOf<Hud>()
    var stupid = false

    private var overlay: UIOverlay? = null
    private var reinitGeneration = 0
    private var container: UIContainer? = null

    private var selected: Popup? = null
    private var lineX: Float = -1f
    private var lineY: Float = -1f
    private const val SNAP_THRESHOLD = 5f

    init {
        on<GuiEvent.Open.Post> {
            if (screen !is AbstractContainerScreen<*>) return@on

            if (container == null) {
                container = UIContainer(
                    aloba {
                        huds.forEach { hud ->
                            if (!hud.inContainer) return@forEach
                            val element = hud.Element()
                            hud.element = element
                            element.add()
                            val scope = Hud.Scope(element, preview = false)
                            hud.scope = scope
                            hud.build(scope)
                        }
                    },
                    viewport = Viewports::hud,
                    cancelling = false
                ).apply { open() }
            }

            container?.open()
        }

        on<WorldEvent.Load.Start> {
            // fixes visibleIf {} shit. todo find an actual fix
            reinit()
        }
    }

    @Suppress("SENSELESS_COMPARISON") // Minecraft can leave font unset during startup.
    fun init() {
        stupid = true
        if (mc.font == null) {
            scheduleTask { init() }
            return
        }
        if (!mc.isSameThread) {
            mc.execute { init() }
            return
        }

        overlay?.close()
        overlay = null
        // huds can access the player while building, WorldEvent.Load.Start reinits once in game
        if (!inGame) return

        overlay = UIOverlay(
            aloba {
                huds.forEach { hud ->
                    if (hud.inContainer) return@forEach
                    val element = hud.Element()
                    hud.element = element
                    element.add()
                    val scope = Hud.Scope(element, preview = false)
                    hud.scope = scope
                    hud.build(scope)
                }
            },
            viewport = Viewports::hud
        ).apply { open() }
    }

    fun reinit(immediately: Boolean = true) {
        val generation = ++reinitGeneration
        overlay?.close()
        overlay = null
        if (immediately) mc.execute {
            if (generation == reinitGeneration) init()
        }
        else scheduleTask {
            mc.execute {
                if (generation == reinitGeneration) init()
            }
        }
    }

    internal fun reloadLayout() {
        container?.close()
        container = null
        reinit()
    }

    var hudSettings: Popup? = null

    fun editor(fromMain: Boolean = false) = aboba("Quoi! hud editor") {
        var hoverInfo: Popup? = null

        object : Element(copies()) {
            override fun drawCustom() {
                UIRenderer.line(lineX, 0f, lineX, ui.main.height, 1f, Colour.YELLOW.rgb)
                UIRenderer.line(0f, lineY, ui.main.width, lineY, 1f, Colour.YELLOW.rgb)
            }
        }.add()

        onAdd {
            overlay?.close()
        }

        onRemove {
            scheduleTask { Config.save() }
            reinit()
            if (fromMain) ClickGui.openClickGui()
        }

        onClick {
            hudSettings?.closePopup()
            selected?.closePopup()
            selected = null
            ui.unfocus()
        }

        dragSelection()

        huds.forEach { hud ->
            val element = hud.Element()
            element.add()

            Hud.Scope(element, preview = true).apply {
                hud.build(this)

                var dragging = false
                var clickedX = 0f
                var clickedY = 0f

                onClick {
                    hudSettings?.closePopup()
                    dragging = true

                    clickedX = ui.mx - element.x
                    clickedY = ui.my - element.y

                    element.moveToTop()

                    ui.focus(element)
                    true
                }

                onRelease {
                    dragging = false
                }

                onMouseMove {
                    if (!dragging) return@onMouseMove false
                    element.place(ui.mx - clickedX, ui.my - clickedY)
                    true
                }

                onFocus {
                    hoverInfo = popup(at(popupX(), popupY()), smooth = false) {
                        block(
                            bounds(padding = 5.px),
                            colour = theme.surfaceContainerHighest,
                            5.radius()
                        ) {
                            outline(theme.outline, thickness = 2.px)
                            column {
                                textSupplied(
                                    supplier = {
                                        var str = "x: ${element.x.toInt()}, y: ${element.y.toInt()}"
                                        if (hud.scale.value != 1.0f) str += ", scale: ${hud.scale.value.toFixed(1)}"
                                        str
                                    },
                                    colour = theme.onSurfaceVariant,
                                    size = theme.textSize
                                )
                            }
                        }
                    }
                }

                onFocusLost {
                    hoverInfo?.closePopup()
                    hoverInfo = null
                }

                onKeyPressed { (key, mods) ->
                    // at least one window pixel, otherwise snapping undoes the step
                    val step = (if (mods.isShiftDown) 10f else 1f) * (1f / ui.viewport.scale).coerceAtLeast(1f)
                    val (x, y) = when (key) {
                        Keybinds.KEY_RIGHT -> step to 0f
                        Keybinds.KEY_LEFT -> -step to 0f
                        Keybinds.KEY_UP -> 0f to -step
                        Keybinds.KEY_DOWN -> 0f to step
                        else -> return@onKeyPressed false
                    }
                    element.place(element.internalX + x, element.internalY + y)
                    true
                }

                onClick(MOUSE_BUTTON_RIGHT) {
                    ui.focus(element)
                    hoverInfo?.closePopup()
                    hudSettings?.closePopup()
                    element.moveToTop()
                    hudSettings = settings(at(popupX(), popupY()), hud, { hudSettings = null }, element) {
                        rebuildHuds()
                    }
                    true
                }

                onScroll { (amount) ->
                    val newValue = hud.scale.value + (hud.scale.incrementD * amount)
                    hud.scale.set(newValue)
                    element.redraw = true
                }
            }
        }
    }

    private fun ElementScope<*>.selectHuds(selectedHuds: List<Hud.Element>): Popup {
        redraw()

        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = 0f
        var maxY = 0f

        selectedHuds.forEach {
            val right = it.x + it.screenWidth()
            val bottom = it.y + it.screenHeight()
            minX = minOf(minX, it.x)
            minY = minOf(minY, it.y)
            maxX = maxOf(maxX, right)
            maxY = maxOf(maxY, bottom)
        }

        val px = minX.px
        val py = minY.px
        val width = (maxX - minX).px
        val height = (maxY - minY).px

        return popup(constraints = constrain(px, py, width, height), smooth = true) {
            outlineBlock(
                constraints = copies(),
                colour = Colour.WHITE,
                thickness = 1.px,
                4.radius()
            )

            var mouseDown = false
            var offsetX = ui.mx - px.pixels
            var offsetY = ui.my - py.pixels
            // relative to the selection, so rounding can't pull the HUDs apart
            val offsets = selectedHuds.map { it.x - minX to it.y - minY }

            onClick {
                mouseDown = true
                offsetX = ui.mx - px.pixels
                offsetY = ui.my - py.pixels
                true
            }

            onRelease {
                mouseDown = false
                lineX = -1f
                lineY = -1f
            }

            onMouseMove {
                if (!mouseDown) return@onMouseMove false

                val parent = element.parent ?: return@onMouseMove false
                val centreX = parent.width / 2
                val centreY = parent.height / 2

                var newX = (ui.mx - offsetX).coerceIn(0f, parent.width - element.screenWidth())
                var newY = (ui.my - offsetY).coerceIn(0f, parent.height - element.screenHeight())

                lineX = -1f
                lineY = -1f

                when {
                    abs(newX - centreX) <= SNAP_THRESHOLD -> { // left - centre
                        newX = centreX
                        lineX = centreX
                    }

                    abs(newX + element.screenWidth() / 2 - centreX) <= SNAP_THRESHOLD -> { // centre - centre
                        newX = centreX - element.screenWidth() / 2
                        lineX = centreX
                    }

                    abs(newX + element.screenWidth() - centreX) <= SNAP_THRESHOLD -> { // right - centre
                        newX = centreX - element.screenWidth()
                        lineX = centreX
                    }
                }

                when {
                    abs(newY - centreY) <= SNAP_THRESHOLD -> { // top - centre
                        newY = centreY
                        lineY = centreY
                    }

                    abs(newY + element.screenHeight() / 2 - centreY) <= SNAP_THRESHOLD -> { // centre - centre
                        newY = centreY - element.screenHeight() / 2
                        lineY = centreY
                    }

                    abs(newY + element.screenHeight() - centreY) <= SNAP_THRESHOLD -> { // bot - centre
                        newY = centreY - element.screenHeight()
                        lineY = centreY
                    }
                }

                parent.children?.forEach { other ->
                    if (other !is Hud.Element || other in selectedHuds || !other.enabled) return@forEach

                    val otherRight = other.x + other.screenWidth()
                    val thisRight = newX + element.screenWidth()
                    val otherBottom = other.y + other.screenHeight()
                    val thisBot = newY + element.screenHeight()

                    when {
                        abs(thisBot - otherBottom) <= SNAP_THRESHOLD -> { // bot - bot
                            newY = otherBottom - element.screenHeight()
                            lineY = otherBottom
                        }

                        abs(newY - other.y) <= SNAP_THRESHOLD -> { // top - top
                            newY = other.y
                            lineY = newY
                        }

                        abs(thisBot - other.y) <= SNAP_THRESHOLD -> { // bot - top
                            newY = other.y - element.screenHeight()
                            lineY = other.y
                        }

                        abs(newY - otherBottom) <= SNAP_THRESHOLD -> { // top - bot
                            newY = otherBottom
                            lineY = newY
                        }
                    }

                    when {
                        abs(thisRight - otherRight) <= SNAP_THRESHOLD -> { // right - right
                            newX = otherRight - element.screenWidth()
                            lineX = otherRight
                        }

                        abs(newX - other.x) <= SNAP_THRESHOLD -> { // left - left
                            newX = other.x
                            lineX = newX
                        }

                        abs(thisRight - other.x) <= SNAP_THRESHOLD -> { // right left
                            newX = other.x - element.screenWidth()
                            lineX = other.x
                        }

                        abs(newX - otherRight) <= SNAP_THRESHOLD -> { // left - right
                            newX = otherRight
                            lineX = newX
                        }
                    }
                }

                val dX = newX - px.pixels
                val dY = newY - py.pixels

                if (dX != 0f || dY != 0f) {
                    px.pixels = newX
                    py.pixels = newY
                    selectedHuds.forEachIndexed { index, hud ->
                        val (x, y) = offsets[index]
                        hud.place(newX + x, newY + y)
                    }
                    redraw()
                }
                true
            }
        }
    }

    private fun ElementScope<*>.dragSelection() {
        val selection = block(
            constraints = constrain(0.px, 0.px, 0.px, 0.px),
            colour = Colour.RGB(61, 174, 233, 0.25f),
            4.radius()
        ).outline(Colour.RGB(61, 174, 233), thickness = 1.px).toggle()

        var clickedX = 0f
        var clickedY = 0f

        onClick {
            selection.toggle()
            selection.element.moveToTop()
            clickedX = ui.mx
            clickedY = ui.my

            selection.element.constraints.apply {
                x.pixels = clickedX
                y.pixels = clickedY
                width.pixels = 0f
                height.pixels = 0f
            }
            selection.redraw()
            true
        }

        onRelease {
            if (selection.enabled) {
                val selectedHuds = element.children
                    ?.filterIsInstance<Hud.Element>()
                    ?.filter { it.enabled && it.intersects(selection.element) }
                    ?.toList()
                    .orEmpty()

                selected?.closePopup()
                selected = selectHuds(selectedHuds)

                selection.toggle()
                selection.redraw()
            } else selected?.takeIf { !it.element.isInside(ui.mx, ui.my) }?.closePopup()?.also { selected = null }
        }

        onMouseMove {
            if (!selection.enabled) return@onMouseMove false

            val newW = ui.mx - clickedX
            val newH = ui.my - clickedY

            selection.element.constraints.apply {
                x.pixels = if (newW < 0) clickedX + newW else clickedX
                y.pixels = if (newH < 0) clickedY + newH else clickedY
                width.pixels = abs(newW)
                height.pixels = abs(newH)
                redraw()
            }
            true
        }
    }

    fun ElementScope<*>.settings(
        pos: Positions,
        hud: Hud,
        onClose: () -> Unit,
        hudElement: Element? = null,
        onValue: () -> Unit = {}
    ) = popup(copies(), smooth = false) {
        if (!hud.isConfigurable) return@popup

        closesOnEscape()
        onRemove {
            // a typed value is only set once its field loses focus
            onValue()
            onClose()
        }
        if (hudElement == null) onClick {
            closePopup()
        }

        group(
            constrain(
                x = pos.x,
                y = pos.y,
                w = 260.px,
                h = GroupHeight
            )
        ) {
            column {
                onClick {
                    true
                }

                dropShadow(
                    colour = Colour.BLACK.withAlpha(0.25f),
                    blur = 10f,
                    spread = 5f,
                    radius = 6.radius()
                )

                block(
                    size(260.px, 35.px),
                    colour = theme.surfaceContainerLow,
                    radius(tl = 6, tr = 6)
                ) {
                    text(
                        string = hud.name,
                        size = 70.percent,
                        colour = theme.onSurface
                    )
                }

                column(size(w = Copying), gap = 5.px) {
                    block(
                        copies(),
                        colour = theme.surface.withAlpha(0.7f)
                    )
                    column(constrain(x = 5.px, w = Copying - 10.px, h = ColumnHeight), gap = 5.px) {
                        // fixme
                        divider(5.px)
                        hud.settings.forEach { setting ->
                            if (setting !is UIComponent) return@forEach
                            if (setting.parent != null && setting.parent as UIComponent in hud.settings) return@forEach

                            var wasRainbow = (setting as? ColourPickerComponent)?.rainbow ?: false

                            val dummy = hud.settings.first() as UIComponent<*>
                            val asSub =
                                setting in dummy.children && setting.children.isNotEmpty() && !setting.forceParent
                            setting.render(this, asSub).onEvent(setting.valueUpdated) {
                                val cs = setting as? ColourPickerComponent
                                val rainbow = cs?.rainbow ?: false
                                if (cs != null && rainbow && wasRainbow) return@onEvent true
                                wasRainbow = rainbow
                                onValue()
                                true
                            }
                        }
                    }
                    section(size = 40.px) {
                        val thickness = Animatable(from = 2.px, to = 3.px)
                        val outlineCol = Colour.Animated(from = theme.outline, to = theme.primary)
                        block(
                            size(w = 90.percent, h = 70.percent),
                            colour = theme.surfaceContainerHigh,
                            5.radius()
                        ) {
                            outline(outlineCol, thickness = thickness)

                            text(
                                string = "Reset",
                                size = 70.percent,
                                colour = theme.onSurface
                            )

                            onMouseEnterExit {
                                outlineCol.animate(0.2.seconds, Animation.Style.EaseInOutQuint)
                            }

                            onClick {
                                hud.settings.forEach {
                                    // the editor keeps the position
                                    if (hudElement == null || it !== hud.placement) it.reset()
                                }
                                onValue()
                                thickness.animate(0.25.seconds, style = Animation.Style.EaseInOutQuint)?.onFinish {
                                    scheduleTask {
                                        thickness.animate(
                                            0.25.seconds,
                                            style = Animation.Style.EaseInOutQuint
                                        )
                                    }
                                }

                                true
                            }
                        }
                    }
                }

                block(
                    size(260.px, 10.px),
                    colour = theme.surfaceContainerLow,
                    radius(bl = 6, br = 6)
                )
            }
        }
    }
}

// temporary fix for "wobble" on visibility setting change.... I am an idiot sandwich and idk how to fix Bounding...
private val ColumnHeight = object : Constraint.Size {
    override fun calculateSize(element: Element, horizontal: Boolean): Float {
        if (horizontal) return Bounding.calculateSize(element, true)

        val layout = element as? Layout ?: return Bounding.calculateSize(element, false)

        val gap = layout.gap?.calculateSize(layout, false) ?: 0f
        var totalHeight = 0f

        layout.children?.forEach { child ->
            if (child.enabled) {
                val childH = child.constraints.height.calculateSize(child, false)
                val gap = if (child is Layout.Divider) 0f else gap
                val actualGap = if (childH < gap) childH else gap

                totalHeight += childH + actualGap
            }
        }
        return totalHeight
    }

    override fun reliesOnChildren() = true
}

val GroupHeight = object : Constraint.Size {
    override fun calculateSize(element: Element, horizontal: Boolean): Float {
        if (horizontal) return Bounding.calculateSize(element, true)

        var value = 0f
        element.children?.forEach {
            if (it.enabled) {
                val new = it.constraints.height.calculateSize(it, false)
                if (new > value) value = new
            }
        }
        return value
    }

    override fun reliesOnChildren() = true
}
