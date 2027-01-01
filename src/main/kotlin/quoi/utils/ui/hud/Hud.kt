package quoi.utils.ui.hud

import com.google.gson.JsonObject
import quoi.QuoiMod
import quoi.api.abobaui.constraints.Constraint
import quoi.api.abobaui.constraints.impl.size.Bounding
import quoi.api.abobaui.dsl.constrain
import quoi.api.abobaui.elements.Element
import quoi.api.abobaui.elements.ElementScope
import quoi.api.abobaui.elements.impl.Group
import quoi.api.abobaui.operations.OperationHost
import quoi.api.abobaui.transforms.impl.Scale
import quoi.module.Module
import quoi.module.settings.Setting
import quoi.module.settings.UIComponent
import quoi.module.settings.UIComponent.Companion.childOf
import quoi.module.settings.impl.SliderComponent
import quoi.module.settings.impl.TextComponent
import quoi.utils.inGame
import quoi.utils.ui.data.Anchor
import quoi.utils.ui.inHudEditor
import quoi.utils.ui.layout.Viewport
import quoi.utils.ui.layout.Viewports
import quoi.utils.ui.settingFromK0
import kotlin.reflect.KProperty0

open class Hud(val name: String, val module: Module, val toggleable: Boolean, open val builder: Scope.() -> Unit = {}) {
    var enabled: Boolean = false
        set(value) {
            field = value
            onToggle()
        }

    var onToggle: () -> Unit = {}

    val placement = PlacementSetting()
    val scale = SliderComponent("scale", 1.0f, 0.3f, 5f, 0.1f).hide()

    private val dummy = TextComponent("dummy").hide()

    val settings = arrayListOf<Setting<*>>(dummy, placement, scale)
    private val builtInSettings = settings.size

    val isConfigurable: Boolean get() = settings.size > builtInSettings

    /**
     * `null` picks the nearest one whenever the HUD is moved
     */
    protected open val pinnedAnchor: Anchor? get() = null

    var inContainer = false
        private set

    var element: Element? = null

    init {
        check(!HudManager.stupid) { "ABOBA | too late $name" }
        HudManager.huds.add(this)
    }

    fun rebuild() {
        element?.rebuild()
    }

    /**
     * Runs [builder], a failing hud stays empty instead of breaking the other huds.
     */
    private fun build(scope: Scope) {
        // a failing hud shouldn't break the other huds
        @Suppress("TooGenericExceptionCaught")
        try {
            builder(scope)
        } catch (e: Exception) {
            scope.element.removeAll()
            QuoiMod.logger.warn("Failed to build HUD \"$name\" of ${module.name}", e)
        }
    }

    fun container(): Hud {
        inContainer = true
        return this
    }

    fun withSettings(vararg settings: UIComponent<*>): Hud {
        val list = settings.toList()
        list.forEach { addSetting(it, list) }
        return this
    }

    fun withSettings(vararg settings: KProperty0<*>): Hud {
        val list = settings.map { settingFromK0(it) }
        list.forEach { addSetting(it, list) }
        return this
    }

    fun getSettingByName(name: String?): Setting<*>? {
        for (setting in settings) {
            if (setting.jsonName.equals(name, true) /*|| setting.name.equals(name, true)*/) {
                return setting
            }
        }
        return null
    }

    internal open fun readLegacy(json: JsonObject) {
        placement.legacy = LegacyPlacement.read(json)
    }

    private fun addSetting(setting: UIComponent<*>, adding: List<UIComponent<*>> = emptyList()) {
        if (setting in module.settings) {
            if (setting.parent != null && setting.parent as UIComponent !in this.settings &&
                setting.parent !in adding
            ) {
                setting.parent?.children?.remove(setting)
                setting.parent = null
            }

            if (setting.parent == null && !setting.forceParent) {
                dummy.childOf(setting)
            }

            module.settings.remove(setting)
        }

        settings.add(setting)
    }

    /**
     * @param preview whether to show example values for the editor
     */
    inner class Element(val preview: Boolean) :
        Group(constrain(Position, Position, IsolatedBounding, IsolatedBounding)),
        OperationHost {

        // increased with every rebuild, scopes of older content are retired
        internal var content = 0
            private set

        // hidden huds don't have to check anything
        override val runsOperations: Boolean
            get() =
                (if (inHudEditor) this@Hud.module.enabled else this@Hud.module.active) &&
                    (this@Hud.enabled || !this@Hud.toggleable)

        override var enabled: Boolean = true
            get() = field && runsOperations

        // text changes here should not relayout other HUDs
        override val isLayoutBoundary: Boolean get() = true

        private var scaleTransformation by Scale(1f, centered = false).also {
            addTransform(it)
        }

        private var canvas = Viewport(1f, 1f, 1f)

        // the editor is a menu, so its canvas can differ from the HUD one
        private val ratio get() = canvas.scale / ui.viewport.scale

        override fun prePosition() {
            if (constraints.width.reliesOnChildren()) {
                width = constraints.width.calculateSize(this, true)
            }
            if (constraints.height.reliesOnChildren()) {
                height = constraints.height.calculateSize(this, false)
            }

            canvas = Viewports.hud()
            convertLegacy()
            updateScale()
            // a new anchor shouldn't move the HUD
            if (isMeasured && (pinnedAnchor ?: placement.value.anchor) != placement.value.anchor) {
                place(calculate(true), calculate(false))
            }

            parent?.let { p ->
                this.internalX = this.constraints.x.calculatePos(this, true)
                this.internalY = this.constraints.y.calculatePos(this, false)
                this.x = this.internalX + p.x
                this.y = this.internalY + p.y
            }
            super.prePosition()
        }

        override fun postPosition() {
            width = Bounding.calculateSize(this, true)
            height = Bounding.calculateSize(this, false)
            parent?.let { p ->
                this.renders = this.intersects(p) && !(this.width == 0f && this.height == 0f)
            }
            super.postPosition()
        }

        fun rebuild() {
            content++
            if (children.isNullOrEmpty()) ui.removeRetiredOperations() else removeAll()
            build(Scope(this))
            redraw = true
        }

        /**
         * [left] and [top] are in pixels of this UI, not in HUD pixels
         */
        fun place(left: Float, top: Float) {
            placement.value = placementAt(left / ratio, top / ratio, canvas)
            redraw = true
        }

        private fun placementAt(left: Float, top: Float, canvas: Viewport): HudPlacement {
            val w = width * this@Hud.scale.value
            val h = height * this@Hud.scale.value
            val x = HudPlacement.clamp(left, canvas.width, w)
            val y = HudPlacement.clamp(top, canvas.height, h)
            val anchor = pinnedAnchor ?: HudPlacement.nearestAnchor(x, y, w, h, canvas.width, canvas.height)
            return HudPlacement.at(anchor, x, y, w, h, canvas.width, canvas.height)
        }

        private val isMeasured get() = enabled && width > 1f && height > 1f

        private fun updateScale() {
            scaleTransformation = this@Hud.scale.value * ratio
            scaleX = scaleTransformation
            scaleY = scaleTransformation
        }

        private fun convertLegacy() {
            val legacy = placement.legacy ?: return
            if (!isMeasured) return
            val old = Viewports.legacyHud()
            // old sizes were in window pixels
            this@Hud.scale.value /= old.scale
            placement.value = placementAt(
                legacy.left(old.width, width / old.scale),
                legacy.top(old.height, height / old.scale),
                old
            )
        }

        /**
         * Only clamps for drawing, so a small window can't break the saved layout
         */
        internal fun calculate(horizontal: Boolean): Float {
            val size = getSize(horizontal) * this@Hud.scale.value
            val canvasSize = if (horizontal) canvas.width else canvas.height
            val position =
                if (horizontal) placement.value.left(canvasSize, size) else placement.value.top(canvasSize, size)
            return ui.viewport.snap(HudPlacement.clamp(position, canvasSize, size) * ratio)
        }
    }

    open class Scope(element: Element) : ElementScope<Element>(element) {
        private val content = element.content
        val preview: Boolean get() = element.preview

        override fun isCurrent() = content == element.content

        inline fun ElementScope<*>.visibleIf(crossinline block: () -> Boolean) {
            if (!preview) {
                operation {
                    if (inGame) element.enabled = block()
                    false
                }
            }
        }

        fun rebuildHuds() {
            element.rebuild()
        }
    }
}

private val Position = object : Constraint.Position {
    override fun calculatePos(element: Element, horizontal: Boolean): Float =
        (element as Hud.Element).calculate(horizontal)
}

private val IsolatedBounding = object : Constraint.Size {
    override fun calculateSize(element: Element, horizontal: Boolean): Float {
        return Bounding.calculateSize(element, horizontal)
    }

    override fun reliesOnChildren(): Boolean = true
}
