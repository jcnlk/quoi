//~ desktop_platform
package quoi.module.impl.render.clickgui

import com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT
import net.minecraft.client.gui.screens.Screen
import net.minecraft.util.Util
import quoi.annotations.AlwaysActive
import quoi.annotations.Internal
import quoi.api.abobaui.AbobaUI
import quoi.api.abobaui.constraints.Constraint
import quoi.api.abobaui.constraints.impl.measurements.Animatable
import quoi.api.abobaui.constraints.impl.positions.Centre
import quoi.api.abobaui.constraints.impl.size.Bounding
import quoi.api.abobaui.constraints.impl.size.Copying
import quoi.api.abobaui.constraints.impl.size.Fill
import quoi.api.abobaui.dsl.*
import quoi.api.abobaui.elements.Element
import quoi.api.abobaui.elements.ElementScope
import quoi.api.abobaui.elements.Layout.Companion.divider
import quoi.api.abobaui.elements.impl.Block.Companion.outline
import quoi.api.abobaui.elements.impl.Popup
import quoi.api.abobaui.elements.impl.Scrollable.Companion.scroll
import quoi.api.abobaui.elements.impl.TextInput.Companion.maxWidth
import quoi.api.abobaui.elements.impl.TextInput.Companion.onTextChanged
import quoi.api.abobaui.elements.impl.layout.Column
import quoi.api.abobaui.elements.impl.popup
import quoi.api.animations.Animation
import quoi.api.colour.Colour
import quoi.api.colour.colour
import quoi.api.colour.withAlpha
import quoi.api.input.Keybinds
import quoi.api.skyblock.dungeon.Dungeon
import quoi.api.skyblock.dungeon.enums.Floor
import quoi.config.Config
import quoi.module.Category
import quoi.module.Module
import quoi.module.ModuleManager
import quoi.module.impl.render.clickgui.impl.Data
import quoi.module.impl.render.clickgui.impl.PathSettings
import quoi.module.impl.render.clickgui.impl.VisualsSettings
import quoi.module.settings.UIComponent
import quoi.module.settings.UIComponent.Companion.childOf
import quoi.module.settings.impl.SelectorComponent
import quoi.utils.StringUtils.noControlCodes
import quoi.utils.ThemeManager.theme
import quoi.utils.ui.elements.themedInput
import quoi.utils.ui.hud.HudManager
import quoi.utils.ui.layout.Viewport
import quoi.utils.ui.layout.Viewports
import quoi.utils.ui.onHover
import quoi.utils.ui.rendering.UIRenderer
import quoi.utils.ui.rendering.UIRenderer.defaultFont
import quoi.utils.ui.screens.UIScreen
import quoi.utils.ui.screens.UIScreen.Companion.open
import java.net.URI

/**
 * TODO:
 *  - add proper debug
 */

@AlwaysActive
@OptIn(Internal::class)
object ClickGui : Module(
    "Click GUI",
    area = null,
    key = Keybinds.KEY_RIGHT_SHIFT
) {
    val forceSkyblock by switch("Force skyblock")
    val forceDungeons by switch("Force dungeon").onValueChanged { _, new ->
        if (new) Dungeon.setFloor(dungeonFloor.selected)
    }
    val dungeonFloor: SelectorComponent<Floor> by selector("Floor", Floor.F7).childOf(::forceDungeons)
        .onValueChanged { _, new ->
            if (forceDungeons) Dungeon.setFloor(new.selected)
        }
    val hypixelProxy by textInput(
        "Hypixel proxy",
        length = 0,
        desc = "Proxy IP used for Join Hypixel and treated as Hypixel. Unused when empty.",
        placeholder = "Proxy IP"
    )

    @Suppress("unused")
    private val sett = listOf(
        VisualsSettings,
        PathSettings,
        Data
    )

    @Suppress("unused")
    private val hudEditor by button("Edit HUD") {
        open(HudManager.editor(fromMain = true))
    }

    override fun onKeybind() {
        if (mc.gui.screen() != null) return
        openClickGui()
    }

    private const val MODULE_SIZE = 30.0f
    private const val MODULE_TEXT_SIZE = 18.0f
    private const val COLUMN_WIDTH = 260f
    private const val HEADER_HEIGHT = MODULE_SIZE + 5f

    /**
     * Keeps columns reachable in small windows without touching the saved position
     */
    private class ColumnPosition(private val data: Data.CategoryData) : Constraint.Position {
        override fun calculatePos(element: Element, horizontal: Boolean): Float {
            val canvas = element.ui.main.getSize(horizontal)
            val position = if (horizontal) data.x else data.y
            val limit = canvas - if (horizontal) COLUMN_WIDTH else HEADER_HEIGHT
            return position.coerceIn(0f, limit.coerceAtLeast(0f))
        }
    }

    fun openClickGui(parent: Screen? = null) = mc.schedule {
        mc.gui.setScreen(UIScreen(clickGui, viewport = ::viewport, parent = parent))
    }

    internal fun viewport(): Viewport {
        val columns = Data.categoryData.values
        return Viewports.menu(
            Viewport.Extent(
                columns.maxOf { it.x } + COLUMN_WIDTH,
                columns.maxOf { it.y } + HEADER_HEIGHT
            )
        )
    }

    var clickGui: AbobaUI.Instance = clickGui()
        private set

    private fun clickGui() = aboba("Quoi! Click Gui") {
        val moduleScopes = arrayListOf<Pair<Module, ElementScope<*>>>()
        onRemove {
            Config.save()
        }

        for (category in Category.entries) {
            val data = Data.categoryData[category] ?: error("no good")

            column(at(ColumnPosition(data), ColumnPosition(data))) panel@{
                dropShadow(
                    colour = Colour.BLACK.withAlpha(0.25f),
                    blur = 10f,
                    spread = 5f,
                    radius = 6.radius()
                )
                val height = Animatable(from = Bounding, to = 0.px, swapIf = !data.extended)
                block(
                    size(COLUMN_WIDTH.px, HEADER_HEIGHT.px),
                    colour = theme.surface,
                    radius(tl = 6, tr = 6)
                ) {
                    text(
                        string = category.displayName,
                        size = 70.percent,
                        colour = theme.onSurface
                    )

                    onClick(MOUSE_BUTTON_RIGHT) {
                        height.animate(0.25.seconds, style = Animation.Style.EaseInOutQuint)
                        redraw()
                        data.extended = !data.extended
                        true
                    }

                    draggable(moves = this@panel.element) { x, y ->
                        data.x = x
                        data.y = y
                    }
                }

                val scrollable = scrollable(size(Copying, Bounding)) {
                    column(size(Copying, height)) {
                        block(
                            copies(),
                            colour = colour { theme.surface.withAlpha(0.7f).rgb }
                        )
                        for (module in modulesFor(category)) {
                            moduleScopes.add(module to module(module))
                        }
                    }
                }

                block(
                    size(COLUMN_WIDTH.px, 10.px),
                    colour = theme.surface,
                    radius(bl = 6, br = 6)
                )

                onScroll { (amount) ->
                    scrollable.scroll(amount * -(MODULE_SIZE * 2f))
                }
            }
        }

        column(
            constrain(
                x = Centre,
                y = 18.px.alignOpposite,
                w = 375.px,
                h = Bounding
            ),
            gap = 10.px
        ) {
            draggable(button = MOUSE_BUTTON_RIGHT)

            row(at(x = Centre), gap = 10.px) {
                mapOf(
                    "Hud editor" to { open(HudManager.editor(fromMain = true)) },
                    "Discord" to { Util.getPlatform().openUri(URI("https://discord.com/invite/QCWgrQ57pN")) }
                ).forEach { (text, block) ->
                    block(
                        size(w = 105.px, h = 40.px),
                        colour = theme.surface,
                        radius = 10.radius()
                    ) {
                        outline(theme.primary, thickness = 2.px)
                        tonalHover()
                        text(
                            string = text,
                            size = theme.textSize,
                            colour = theme.onSurface
                        )
                        onClick {
                            block()
                        }
                    }
                }
            }

            themedInput(
                size = size(Copying, 40.px),
                colour = theme.surface,
                radius = 10.radius()
            ) {
                textInput(
                    placeholder = "Search...",
                    colour = theme.onSurface,
                    placeHolderColour = theme.onSurfaceVariant,
                    caretColour = theme.primary,
                ) {
                    maxWidth(Fill - 3.percent)
                    onTextChanged { (string) ->
                        val query = normaliseSearchText(string)
                        moduleScopes.forEach { (m, element) ->
                            element.enabled =
                                query.isEmpty() ||
                                normaliseSearchText(m.name).contains(query) ||
                                normaliseSearchText(m.desc).contains(query) ||
                                m.settings.any { normaliseSearchText(it.name).contains(query) }
                        }
                    }
                }
            }
        }.element.moveToBottom()
    }

    private fun ElementScope<*>.module(module: Module) = column(size(Copying)) {
        var loaded = false
        var settings: ElementScope<Column>? = null

        val col = Colour.Animated(
            from = theme.surface,
            to = theme.primaryContainer,
            swapIf = module.enabled
        )
        val height = Animatable(from = 0.px, to = Bounding)

        block(
            size(Copying, MODULE_SIZE.px),
            colour = col,
        ) {
            tonalHover()
            description(module.desc)
            text(
                string = module.name,
                size = MODULE_TEXT_SIZE.px,
                colour = theme.onSurface
            )

            if (module.tag != Tag.NONE) {
                val img = when (module.tag) {
                    Tag.LEGACY -> theme.refreshImage
                    Tag.BETA -> theme.bugImage
                }

                image(
                    image = img,
                    constraints = constrain(3.percent.alignOpposite, w = 20.px, h = 20.px),
                    colour = theme.onSurfaceVariant
                ).description(module.tag.desc)
            }

            var lastEnabled = module.enabled
            onAdd {
                if (lastEnabled != module.enabled) {
                    lastEnabled = module.enabled
                    col.swap()
                    redraw()
                }
            }

            onClick {
                col.animate(0.15.seconds, Animation.Style.Linear)
                module.toggle()
                lastEnabled = module.enabled
                true
            }

            onClick(MOUSE_BUTTON_RIGHT) {
                if (!loaded) {
                    settings?.apply {
                        module.settings.forEach { setting ->
                            if (setting !is UIComponent || setting.parent != null) return@forEach
                            setting.render(this)
                        }
                        divider(0.px)
                    }
                    loaded = true
                }
                height.animate(0.25.seconds, style = Animation.Style.EaseInOutQuint)
                element.redraw()
                true
            }
        }
        settings = column(constrain(x = 7.px, w = Copying - 14.px, h = height), gap = 9.px) {
            divider(9.px)
        }
    }

    private fun normaliseSearchText(string: String?) = string.noControlCodes.lowercase().trim()

    private var lastTooltip: Pair<Element, Popup>? = null

    fun ElementScope<*>.description(desc: String) {
        if (desc.isEmpty()) return

        var popup: Popup? = null

        onHover(duration = 0.5.seconds) {
            if (popup != null) return@onHover
            // only show the innermost tooltip
            lastTooltip?.let { (owner, shown) ->
                if (owner.hovered && element in generateSequence(owner.parent) { it.parent }) return@onHover
                shown.closePopup()
            }

            val x =
                if (element.x >= ui.main.width / 2)
                    (element.x - 8).px.alignRight
                else
                    (element.x + element.width + 8).px

            val y = (element.y + 7 / 2).px

            val lines = UIRenderer.wrapText(desc, 200f, 14f, defaultFont)

            popup = popup(constrain(x, y, Bounding, Bounding), smooth = false) {
                block(
                    constraints = bounds(padding = 5.px),
                    colour = theme.surfaceContainerHighest,
                    5.radius()
                ) {
                    outline(theme.outline, thickness = 2.px)
                    column {
                        lines.forEach {
                            text(
                                string = it,
                                size = theme.textSize - 2.px,
                                colour = theme.onSurface
                            )
                        }
                    }
                }
            }.also { lastTooltip = element to it }
        }

        onMouseExit {
            popup?.closePopup()
            popup = null
        }
    }

    private fun modulesFor(category: Category): List<Module> = ModuleManager.modules
        .filter { it.category == category }
        .sortedWith(
            compareByDescending<Module> {
                UIRenderer.textWidth(it.name, MODULE_TEXT_SIZE, defaultFont)
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        )

    fun reopen() {
        val parent = (mc.gui.screen() as? UIScreen)?.parent
        mc.gui.setScreen(null)
        resetLayout()
        openClickGui(parent)
    }

    internal fun resetLayout() {
        clickGui = clickGui()
    }
}
