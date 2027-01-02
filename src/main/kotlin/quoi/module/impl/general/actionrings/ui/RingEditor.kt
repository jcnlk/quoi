package quoi.module.impl.general.actionrings.ui

import com.mojang.blaze3d.platform.cursor.CursorTypes
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import quoi.api.abobaui.constraints.Constraints
import quoi.api.abobaui.constraints.impl.positions.Centre
import quoi.api.abobaui.constraints.impl.size.Bounding
import quoi.api.abobaui.constraints.impl.size.Copying
import quoi.api.abobaui.dsl.*
import quoi.api.abobaui.elements.Element
import quoi.api.abobaui.elements.ElementScope
import quoi.api.abobaui.elements.impl.Block.Companion.outline
import quoi.api.abobaui.elements.impl.RefreshableGroup
import quoi.api.abobaui.elements.impl.Scrollable
import quoi.api.abobaui.elements.impl.Scrollable.Companion.scroll
import quoi.api.abobaui.elements.impl.TextInput
import quoi.api.abobaui.elements.impl.TextInput.Companion.maxWidth
import quoi.api.abobaui.elements.impl.refreshableGroup
import quoi.api.colour.Colour
import quoi.api.colour.colour
import quoi.api.colour.withAlpha
import quoi.api.input.Keybinds
import quoi.config.typeName
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.general.actionrings.ActionRings
import quoi.module.impl.general.actionrings.RingArgs
import quoi.module.impl.general.actionrings.RingConfig
import quoi.module.impl.general.actionrings.RingConfigs
import quoi.module.impl.general.actionrings.RingEditing
import quoi.module.impl.general.actionrings.RingRegistry
import quoi.module.impl.general.actionrings.WorldKey
import quoi.module.impl.general.actionrings.rings.AlignRing
import quoi.module.impl.general.actionrings.rings.EtherwarpRing
import quoi.module.impl.general.actionrings.rings.SneakRing
import quoi.utils.Shortcuts
import quoi.utils.ThemeManager.theme
import quoi.utils.ui.cursor
import quoi.utils.ui.elements.ButtonStyle
import quoi.utils.ui.elements.Computed
import quoi.utils.ui.elements.button
import quoi.utils.ui.elements.iconButton
import quoi.utils.ui.elements.label
import quoi.utils.ui.elements.paragraph
import quoi.utils.ui.elements.switch
import quoi.utils.ui.rendering.UIRenderer
import quoi.utils.ui.screens.UIScreen
import java.util.Locale
import kotlin.math.min
import kotlin.math.sqrt

object RingEditor : Shortcuts {
    private var selected: ActionRing? = null

    var isOpen = false
        private set

    val highlighted: ActionRing?
        get() = if (isOpen && mode == Mode.RING) selected else null

    private enum class Mode { RING, PICK_TYPE, CONFIGS }

    private var world: String? = null
    private var mode = Mode.RING
    private var showAdvanced = false

    private var undoVisible = false
    private var renaming: RingConfig? = null
    private var configDeletedAt = 0L

    private data class FieldError(val key: String, val message: String, val text: String? = null)

    private var fieldError: FieldError? = null
    private var closing = false
    private var hidHud = false

    private lateinit var listGroup: RefreshableGroup
    private lateinit var inspectorGroup: RefreshableGroup
    private lateinit var root: ElementScope<*>
    private var listScroll: Scrollable? = null
    private var inspectorScroll: Scrollable? = null

    fun open() {
        if (!inGame) return
        UIScreen.open(build(), background = false)
    }

    private val rings: List<ActionRing>
        get() = configs?.active?.rings.orEmpty()

    private val configs: RingConfigs?
        get() = world?.let { ActionRings.ringConfigs.getOrPut(it) { RingConfigs() } }

    private fun build() = aboba("Action Rings") {
        root = this
        closing = false
        isOpen = true
        world = ActionRings.worldKey
        fieldError = null
        undoVisible = false
        pickRing()
        ActionRings.stopAll()

        onAdd {
            // UIScreen.removed is not called when the game replaces the screen directly
            mc.gui.screen()?.let { screen -> ScreenEvents.remove(screen).register { if (!closing) ui.close() } }
            // chat and hotbar would draw over the panel
            hidHud = !mc.gui.hud.isHidden
            if (hidHud) mc.gui.hud.toggle()
        }
        onRemove {
            closing = true
            if (hidHud && mc.gui.hud.isHidden) mc.gui.hud.toggle()
            ui.unfocus()
            isOpen = false
            ActionRings.ringConfigs.save()
            // rings the player stands in after editing must not fire on close
            ActionRings.armRingsAtPlayer()
        }

        block(copies(), colour = Colour.BLACK.withAlpha(0.3f))
        onKeyPressed { (key, mods) -> shortcut(key, mods.isCtrlDown) }
        block(
            constrain(
                Centre,
                Centre,
                Computed { min(it.parent!!.width - 40f, PANEL_W) },
                Computed { min(it.parent!!.height - 40f, PANEL_H) }
            ),
            colour = theme.surface,
            radius = 14.radius()
        ) {
            outline(theme.outlineVariant, 1.px)
            topBar()
            block(constrain(0.px, TOP_H.px, Copying, 1.px), colour = theme.outlineVariant)
            sidePanel()
            block(constrain(LIST_W.px, (TOP_H + 1).px, 1.px, Copying - (TOP_H + 1).px), colour = theme.outlineVariant)
            inspectorGroup = refreshableGroup(
                constrain(
                    (LIST_W + PAD).px,
                    (TOP_H + PAD).px,
                    Copying - (LIST_W + 2 * PAD).px,
                    Copying - (TOP_H + 2 * PAD).px
                )
            ) { inspector() }
        }

        // the world key changes when switching islands or servers with the screen open
        operation {
            if (ActionRings.worldKey != world) {
                world = ActionRings.worldKey
                selected = null
                mode = Mode.PICK_TYPE
                refreshAll()
            }
            false
        }
    }

    private fun ElementScope<*>.topBar() = group(constrain(0.px, 0.px, Copying, TOP_H.px)) {
        row(constrain(18.px, Centre, Bounding, Bounding), gap = 10.px) {
            text(string = "Action Rings", size = 16.px, colour = theme.onSurface, pos = at(y = Centre))
            label({ ringCount(rings.size) }, SMALL_FONT, { theme.onSurfaceVariant }, constrain(y = Centre, w = 80.px))
        }
        iconButton("×", constrain(12.px.alignOpposite, Centre, 32.px, 32.px), fill = theme.surface) {
            mc.gui.setScreen(null)
        }
        row(constrain(56.px.alignOpposite, Centre, Bounding, 30.px), gap = 10.px) {
            text(string = "Edit mode", size = FONT.px, colour = theme.onSurfaceVariant, pos = at(y = Centre))
            group(size(Bounding, 30.px)) {
                switch(ActionRings::editMode, size = 18.px, pos = at(0.px, Centre))
            }
            cursor(CursorTypes.POINTING_HAND)
            onClick {
                ActionRings.editMode = !ActionRings.editMode
                true
            }
        }
    }

    private fun ElementScope<*>.sidePanel() =
        group(constrain(0.px, (TOP_H + 1).px, LIST_W.px, Copying - (TOP_H + 1).px)) {
            configBar()
            button("+  New ring", ButtonStyle.PRIMARY, constrain(12.px, 56.px, Copying - 24.px, 36.px)) {
                root.ui.unfocus()
                mode = Mode.PICK_TYPE
                fieldError = null
                undoVisible = false
                refreshAll()
            }
            listGroup = refreshableGroup(constrain(12.px, 104.px, Copying - 24.px, Copying - 116.px)) { ringList() }
        }

    private fun ElementScope<*>.configBar() = block(
        constrain(12.px, 12.px, Copying - 24.px, 36.px),
        colour = theme.surfaceContainerHigh,
        radius = 8.radius()
    ) {
        outline(colour { if (mode == Mode.CONFIGS) theme.primary.rgb else theme.outlineVariant.rgb }, 1.px)
        text(string = "Config", size = SMALL_FONT.px, colour = theme.onSurfaceVariant, pos = at(12.px, Centre))
        val name = { configs?.active?.name.orEmpty() }
        label(name, FONT, { theme.onSurface }, constrain(62.px, Centre, Copying - 96.px))
        image(
            theme.chevronImage,
            constrain(10.px.alignOpposite, Centre, 12.px, 12.px),
            colour = theme.onSurfaceVariant
        ) {
            rotation { if (mode == Mode.CONFIGS) 180f else 0f }
        }
        tonalHover()
        cursor(CursorTypes.POINTING_HAND)
        onClick {
            if (mode == Mode.CONFIGS) showRings() else showConfigs()
            true
        }
    }

    private fun ElementScope<RefreshableGroup>.ringList() {
        val offset = listScroll?.scrollOffset ?: 0f
        val pos = player.position()
        val sorted = rings.sortedBy { it.pos.distanceToSqr(pos) }
        val list = scrollable(size(Copying, Copying)) {
            column(size(w = Copying), gap = 4.px) {
                if (sorted.isEmpty()) {
                    paragraph({ "No rings in this config yet." }, SMALL_FONT, { theme.onSurfaceVariant }, size(Copying))
                }
                sorted.forEach { ringRow(it, sqrt(it.pos.distanceToSqr(pos))) }
            }
        }
        listScroll = list.element
        list.scroll(offset)
        onScroll { (amount) -> list.scroll(amount * -60f) }
    }

    private fun ElementScope<*>.ringRow(ring: ActionRing, distance: Double) {
        val isSelected = ring === selected && mode == Mode.RING
        block(
            size(Copying, ROW_H.px),
            colour = if (isSelected) theme.surfaceContainerHighest else theme.surface,
            radius = 8.radius()
        ) {
            if (!isSelected) tonalHover()
            block(constrain(10.px, Centre, 4.px, 24.px), colour = ActionRings.colourOf(ring), radius = 2.radius())
            val detail = ring.describe()
            val top = if (detail.isEmpty()) Centre else 9.px
            label({ displayName(ring.typeName) }, FONT, { theme.onSurface }, constrain(24.px, top, Copying - 84.px))
            if (detail.isNotEmpty()) {
                label({ detail }, SMALL_FONT, { theme.onSurfaceVariant }, constrain(24.px, 28.px, Copying - 32.px))
            }
            text(
                string = "${distance.fmt(1)} m",
                size = SMALL_FONT.px,
                colour = theme.onSurfaceVariant,
                pos = at(10.px.alignOpposite, if (detail.isEmpty()) Centre else 9.px)
            )
            cursor(CursorTypes.POINTING_HAND)
            onClick {
                select(ring)
                true
            }
        }
    }

    private fun ElementScope<RefreshableGroup>.inspector() {
        val configs = configs ?: return
        val ring = selected
        when {
            mode == Mode.CONFIGS -> configList(configs)
            mode == Mode.PICK_TYPE || ring == null -> typePicker()
            else -> ringDetails(ring)
        }
        if (undoVisible && RingEditing.canRestore(configs)) undoToast()
    }

    private fun ElementScope<*>.undoToast() = block(
        constrain(Centre, 16.px.alignOpposite, Bounding, 38.px),
        colour = theme.surfaceContainerHighest,
        radius = 10.radius()
    ) {
        outline(theme.outline, 1.px)
        row(constrain(16.px, Centre, Bounding, Bounding), gap = 0.px) {
            val message = if (mode == Mode.CONFIGS) "Config deleted" else "Ring deleted"
            text(string = message, size = FONT.px, colour = theme.onSurface, pos = at(y = Centre))
            group(size(84.px, 38.px)) {
                text(string = "Undo", size = FONT.px, colour = theme.primary, pos = at(Centre, Centre))
                cursor(CursorTypes.POINTING_HAND)
                onClick {
                    undo()
                    true
                }
            }
        }
        val shownAt = System.currentTimeMillis()
        operation {
            if (!undoVisible) return@operation true
            if (System.currentTimeMillis() - shownAt < UNDO_MILLIS) return@operation false
            undoVisible = false
            inspectorGroup.refresh()
            true
        }
    }

    private fun ElementScope<*>.configList(configs: RingConfigs) {
        val title = "Configs for ${WorldKey.displayName()}"
        label({ title }, 16f, { theme.onSurface }, constrain(0.px, 4.px, Copying - 130.px))
        button(
            "+  New config",
            ButtonStyle.OUTLINE,
            constrain(0.px.alignOpposite, 0.px, Bounding + 20.px, 30.px),
            fontSize = SMALL_FONT
        ) {
            renaming = RingEditing.createConfig(configs)
            refreshPage()
        }
        val list = scrollable(constrain(0.px, 44.px, Copying, Copying - 44.px)) {
            column(size(w = Copying), gap = 6.px) {
                configs.configs.forEach { config ->
                    configRow(configs, config)
                    if (config === renaming) fieldError?.let { errorText(it.message) }
                }
                // room for the undo toast
                group(size(Copying, 56.px))
            }
        }
        onScroll { (amount) -> list.scroll(amount * -60f) }
    }

    private fun ElementScope<*>.configRow(configs: RingConfigs, config: RingConfig) {
        val active = config === configs.active
        block(
            size(Copying, ROW_H.px),
            colour = if (active) theme.surfaceContainerHighest else theme.surfaceContainerLow,
            radius = 8.radius()
        ) {
            if (config === renaming) {
                renameField(configs, config)
                return@block
            }
            val count = ringCount(config.rings.size)
            val detail = if (active) "Active, $count" else count
            label({ config.name }, FONT, { theme.onSurface }, constrain(24.px, 9.px, Copying - 190.px))
            label({ detail }, SMALL_FONT, { theme.onSurfaceVariant }, constrain(24.px, 28.px, Copying - 190.px))
            tonalHover()
            cursor(CursorTypes.POINTING_HAND)
            onClick {
                RingEditing.activate(configs, config)
                showRings()
                true
            }
            if (active) block(constrain(10.px, Centre, 4.px, 24.px), colour = theme.primary, radius = 2.radius())
            row(constrain(10.px.alignOpposite, Centre, Bounding, 30.px), gap = 6.px) {
                button("Rename", ButtonStyle.OUTLINE, size(Bounding + 20.px, 30.px), fontSize = SMALL_FONT) {
                    renaming = config
                    refreshPage()
                }
                if (configs.configs.size > 1) {
                    button("Delete", ButtonStyle.DANGER, size(Bounding + 20.px, 30.px), fontSize = SMALL_FONT) {
                        // the next config moves under the cursor, so a double click cannot delete two
                        val now = System.currentTimeMillis()
                        if (now - configDeletedAt < DOUBLE_CLICK_MILLIS) return@button
                        configDeletedAt = now
                        RingEditing.removeConfig(configs, config)
                        renaming = null
                        fieldError = null
                        undoVisible = true
                        refreshAll()
                    }
                }
            }
        }
    }

    private fun ElementScope<*>.renameField(configs: RingConfigs, config: RingConfig) {
        val error = fieldError?.takeIf { it.key == "config" }
        val before = config.name
        block(
            constrain(10.px, Centre, Copying - 20.px, 32.px),
            colour = theme.surfaceContainerHigh,
            radius = 7.radius()
        ) {
            outline(if (error != null) theme.error else theme.primary, 1.px)
            val input = textInput(
                string = error?.text ?: config.name,
                placeholder = "Config name",
                pos = at(10.px, Centre),
                size = FONT.px,
                colour = theme.onSurface,
                placeHolderColour = theme.onSurfaceVariant.withAlpha(0.7f),
                caretColour = theme.primary
            ) {
                maxWidth(Copying - 20.px)
                onKeyPressed { (pressed, _) ->
                    if (pressed != Keybinds.KEY_ESCAPE) return@onKeyPressed false
                    // the input already lost focus here, which saved the typed name
                    RingEditing.renameConfig(configs, config, before)
                    renaming = null
                    fieldError = null
                    root.operation {
                        inspectorGroup.refresh()
                        true
                    }
                    true
                }
                onFocusLost {
                    val text = element.text
                    val message = RingEditing.renameConfig(configs, config, text)
                    fieldError = message?.let { FieldError("config", it, text) }
                    if (message == null) renaming = null
                    // a click that took the focus still needs the current elements
                    var waited = false
                    operation {
                        if (waited) inspectorGroup.refresh()
                        waited.also { waited = true }
                    }
                }
                // selecting needs the laid out width
                if (error == null) operation {
                    if (element.width <= 0f) return@operation false
                    ui.focus(element)
                    element.selectAll()
                    true
                }
            }.element
            cursor(CursorTypes.IBEAM)
            onClick {
                ui.focus(input)
                true
            }
        }
    }

    private fun showConfigs() {
        renaming = null
        mode = Mode.CONFIGS
        refreshPage()
    }

    private fun showRings() {
        pickRing()
        refreshPage()
    }

    private fun pickRing() {
        if (selected !in rings) selected = nearestToPlayer()
        mode = if (selected == null) Mode.PICK_TYPE else Mode.RING
    }

    private fun refreshPage() {
        fieldError = null
        undoVisible = false
        inspectorScroll = null
        listScroll = null
        refreshAll()
    }

    private fun ElementScope<*>.typePicker() {
        text(string = "New ring at your feet", size = 16.px, colour = theme.onSurface, pos = at(0.px, 4.px))
        val types = RingRegistry.types
        val rows = (types.size + COLUMNS - 1) / COLUMNS
        val list = scrollable(constrain(0.px, 40.px, Copying, Copying - 40.px)) {
            group(size(Copying, (rows * (TILE_H + TILE_GAP)).px)) {
                types.forEachIndexed { i, type ->
                    val column = i % COLUMNS
                    block(
                        constrain(
                            Computed { (it.parent!!.width + TILE_GAP) / COLUMNS * column },
                            ((i / COLUMNS) * (TILE_H + TILE_GAP)).px,
                            Computed { (it.parent!!.width + TILE_GAP) / COLUMNS - TILE_GAP },
                            TILE_H.px
                        ),
                        colour = theme.surfaceContainerHigh,
                        radius = 10.radius()
                    ) {
                        tonalHover()
                        block(
                            constrain(12.px, Centre, 4.px, 22.px),
                            colour = ActionRings.colourOfType(type),
                            radius = 2.radius()
                        )
                        val name = displayName(type)
                        label({ name }, FONT, { theme.onSurface }, constrain(26.px, Centre, Copying - 34.px))
                        cursor(CursorTypes.POINTING_HAND)
                        onClick {
                            addRing(type)
                            true
                        }
                    }
                }
            }
        }
        onScroll { (amount) -> list.scroll(amount * -60f) }
    }

    private fun ElementScope<*>.ringDetails(ring: ActionRing) {
        header(ring)
        val offset = inspectorScroll?.scrollOffset ?: 0f
        val scroll = scrollable(constrain(0.px, HEADER_H.px, Copying, Copying - HEADER_H.px)) {
            column(size(w = Copying), gap = 12.px) {
                val (advancedArgs, mainArgs) = ring.args.filter { shows(ring, it) }
                    .partition { "${ring.typeName}.$it" in ADVANCED }
                val capture = CAPTURE_LABELS[ring.typeName]?.takeIf { ring !is AlignRing || ring.look }
                if (mainArgs.isNotEmpty() || capture != null) card(
                    "Settings",
                    capture?.let { label ->
                        label to {
                            val error = ring.recapture(player)
                            ActionRings.ringConfigs.save()
                            fieldError = error?.let { FieldError("capture", it) }
                            refreshAll()
                        }
                    }
                ) {
                    if (ring is EtherwarpRing) infoRow("Target", ring.describe().removePrefix("to "))
                    mainArgs.forEach { field(ring, it) }
                    fieldError?.takeIf { it.key == "capture" }?.let { errorText(it.message) }
                }
                card("Position") {
                    field(ring, "pos_x")
                    field(ring, "pos_y")
                    field(ring, "pos_z")
                }
                card("Size") {
                    field(ring, "radius")
                    field(ring, "height")
                }
                val advancedSet = ring.delay != 0 || ring.ground || advancedArgs.any { value(ring, it).isNotEmpty() }
                advancedCard(advancedSet) {
                    advancedArgs.forEach { field(ring, it) }
                    field(ring, "delay")
                    field(ring, "ground")
                }
                // room for the undo toast
                group(size(Copying, 56.px))
            }
        }
        inspectorScroll = scroll.element
        scroll.scroll(offset)
        onScroll { (amount) -> scroll.scroll(amount * -60f) }
    }

    private fun ElementScope<*>.header(ring: ActionRing) = group(constrain(0.px, 0.px, Copying, (HEADER_H - 12).px)) {
        block(constrain(0.px, 3.px, 4.px, 36.px), colour = ActionRings.colourOf(ring), radius = 2.radius())
        text(string = displayName(ring.typeName), size = 20.px, colour = theme.onSurface, pos = at(14.px, 0.px))
        label(
            { "${sqrt(ring.pos.distanceToSqr(player.position())).fmt(1)} m away" },
            SMALL_FONT,
            { theme.onSurfaceVariant },
            constrain(14.px, 25.px, 160.px)
        )
        row(constrain(0.px.alignOpposite, 4.px, Bounding, 30.px), gap = 6.px) {
            button("Move to me", ButtonStyle.OUTLINE, size(Bounding + 20.px, 30.px), fontSize = SMALL_FONT) {
                RingEditing.moveToPlayer(ring, player)
                refreshAll()
            }
            button("Duplicate", ButtonStyle.OUTLINE, size(Bounding + 20.px, 30.px), fontSize = SMALL_FONT) {
                duplicate(ring)
            }
            button("Delete", ButtonStyle.DANGER, size(Bounding + 20.px, 30.px), fontSize = SMALL_FONT) {
                delete(ring)
            }
        }
    }

    private fun ElementScope<*>.card(
        title: String,
        action: Pair<String, () -> Unit>? = null,
        content: ElementScope<*>.() -> Unit
    ) = block(size(Copying, Bounding + 12.px), colour = theme.surfaceContainerLow, radius = 10.radius()) {
        column(constrain(PAD.px, 10.px, Copying - (2 * PAD).px, Bounding), gap = 2.px) {
            group(size(Copying, 28.px)) {
                text(string = title, size = SMALL_FONT.px, colour = theme.onSurfaceVariant, pos = at(0.px, Centre))
                action?.let { (label, run) ->
                    button(
                        label,
                        ButtonStyle.OUTLINE,
                        constrain(0.px.alignOpposite, Centre, Bounding + 20.px, 26.px),
                        fontSize = SMALL_FONT
                    ) {
                        run()
                    }
                }
            }
            content()
        }
    }

    private fun ElementScope<*>.advancedCard(anySet: Boolean, content: ElementScope<*>.() -> Unit) =
        block(size(Copying, Bounding + 12.px), colour = theme.surfaceContainerLow, radius = 10.radius()) {
            column(constrain(PAD.px, 10.px, Copying - (2 * PAD).px, Bounding), gap = 2.px) {
                group(size(Copying, 28.px)) {
                    row(constrain(0.px, Centre, Bounding, Bounding), gap = 8.px) {
                        text(
                            string = "Advanced",
                            size = SMALL_FONT.px,
                            colour = theme.onSurfaceVariant,
                            pos = at(y = Centre)
                        )
                        if (anySet && !showAdvanced) {
                            block(
                                constrain(y = Centre, w = 6.px, h = 6.px),
                                colour = theme.primary,
                                radius = 3.radius()
                            )
                        }
                    }
                    text(
                        string = if (showAdvanced) "−" else "+",
                        size = 16.px,
                        colour = theme.onSurfaceVariant,
                        pos = at(4.px.alignOpposite, Centre)
                    )
                    cursor(CursorTypes.POINTING_HAND)
                    onClick {
                        showAdvanced = !showAdvanced
                        inspectorGroup.refresh()
                        true
                    }
                }
                if (showAdvanced) content()
            }
        }

    private fun ElementScope<*>.infoRow(title: String, value: String) = group(size(Copying, FIELD_H.px)) {
        text(string = title, size = FONT.px, colour = theme.onSurface, pos = at(0.px, Centre))
        text(string = value, size = FONT.px, colour = theme.onSurfaceVariant, pos = at(0.px.alignOpposite, Centre))
    }

    private fun ElementScope<*>.errorText(message: String) =
        paragraph({ message }, SMALL_FONT, { theme.error }, size(Copying))

    private fun ElementScope<*>.field(ring: ActionRing, key: String) {
        val def = FIELDS["${ring.typeName}.$key"] ?: FIELDS[key] ?: Field(displayName(key), Kind.TEXT)
        group(size(Copying, FIELD_H.px)) {
            label({ def.label }, FONT, { theme.onSurface }, constrain(0.px, Centre, Copying - (CONTROL_W + 8).px))
            when (def.kind) {
                Kind.SWITCH -> {
                    val toggle = Toggle({ RingArgs.bool(value(ring, key)) ?: false }) {
                        commit(ring, key, it.toString())
                    }
                    group(constrain(0.px.alignOpposite, Centre, Bounding, FIELD_H.px)) {
                        switch(toggle::value, size = 20.px, pos = at(0.px, Centre))
                    }
                    cursor(CursorTypes.POINTING_HAND)
                    onClick {
                        toggle.value = !toggle.value
                        true
                    }
                }
                Kind.CHOICE -> choicePicker(ring, key, def.options)
                Kind.STEPPER -> stepper(ring, key, def)
                Kind.TEXT, Kind.COORDINATE ->
                    textField(ring, key, def, constrain(0.px.alignOpposite, Centre, CONTROL_W.px, 30.px))
            }
        }
        fieldError?.takeIf { it.key == key }?.let { errorText(it.message) }
    }

    private fun ElementScope<*>.stepper(ring: ActionRing, key: String, def: Field) =
        row(constrain(0.px.alignOpposite, Centre, Bounding, 30.px), gap = 4.px) {
            var input: TextInput? = null
            fun step(up: Boolean) {
                val current = value(ring, key).toDoubleOrNull() ?: 0.0
                val next = if (up) {
                    def.ladder.firstOrNull { it > current + 1e-6 }
                } else {
                    def.ladder.lastOrNull { it < current - 1e-6 }
                }
                if (next != null) {
                    commit(ring, key, next.plain())
                    input?.text = shown(ring, key, def)
                }
            }
            iconButton("−", size(30.px, 30.px)) { step(false) }
            input = textField(ring, key, def, size((CONTROL_W - 68).px, 30.px))
            iconButton("+", size(30.px, 30.px)) { step(true) }
        }

    private fun ElementScope<*>.textField(
        ring: ActionRing,
        key: String,
        def: Field,
        constraints: Constraints,
    ): TextInput {
        lateinit var input: TextInput
        val error = fieldError?.takeIf { it.key == key }
        // a degree sign follows the number, unit words take room at the right edge
        val unitWidth = if (def.unit.length >
            1
        ) UIRenderer.textWidth(def.unit, UNIT_FONT, UIRenderer.defaultFont) + 6f else 0f
        block(constraints, colour = theme.surfaceContainerHigh, radius = 7.radius()) {
            outline(if (error != null) theme.error else theme.outlineVariant, 1.px)
            input = textInput(
                string = error?.text ?: shown(ring, key, def),
                placeholder = def.empty,
                pos = at(10.px, Centre),
                size = FONT.px,
                colour = theme.onSurface,
                placeHolderColour = theme.onSurfaceVariant.withAlpha(0.7f),
                caretColour = theme.primary
            ) {
                maxWidth(Copying - (20f + unitWidth).px)
                onKeyPressed { (pressed, _) ->
                    if (pressed != Keybinds.KEY_ESCAPE) return@onKeyPressed false
                    element.text = shown(ring, key, def)
                    if (fieldError?.key == key) {
                        fieldError = null
                        root.operation {
                            inspectorGroup.refresh()
                            true
                        }
                    }
                    ui.unfocus()
                    true
                }
                onFocusLost {
                    val text = element.text.trim().ifEmpty { if (def.kind == Kind.STEPPER) "0" else "" }
                    // the field shows a rounded value, so only a real edit is committed
                    if (text != shown(ring, key, def) && text != value(ring, key)) commit(ring, key, text)
                    element.text = shown(ring, key, def)
                }
            }.element
            if (def.unit.isNotEmpty()) UnitSuffix(input, def.unit, constrain(0.px, 0.px, Copying, Copying)).add()
            cursor(CursorTypes.IBEAM)
            // the text line is shorter than the box, so clicks on the padding focus the field too
            onClick {
                ui.focus(input)
                true
            }
        }
        return input
    }

    private fun ElementScope<*>.choicePicker(ring: ActionRing, key: String, options: List<String>) =
        row(constrain(0.px.alignOpposite, Centre, Bounding, 28.px), gap = 3.px) {
            val compact = options.all { it.length == 1 }
            options.forEach { option ->
                val active = { value(ring, key).equals(option, ignoreCase = true) }
                block(
                    if (compact) size(26.px, 28.px) else size(Bounding + 28.px, 28.px),
                    colour = colour { if (active()) theme.primary.rgb else theme.surfaceContainerHigh.rgb },
                    radius = 6.radius()
                ) {
                    outline(theme.outlineVariant, 1.px)
                    text(
                        string = if (compact) option else displayName(option),
                        size = SMALL_FONT.px,
                        colour = colour { if (active()) theme.onPrimary.rgb else theme.onSurface.rgb }
                    )
                    cursor(CursorTypes.POINTING_HAND)
                    onClick {
                        commit(ring, key, option)
                        true
                    }
                }
            }
        }

    private fun shows(ring: ActionRing, key: String): Boolean = when ("${ring.typeName}.$key") {
        // without silent rotations the camera always turns
        "walk.look", "use_item.look", "etherwarp.look" -> ActionRings.silent
        "align.yaw", "align.pitch" -> (ring as AlignRing).look
        "sneak.ticks" -> !(ring as SneakRing).off
        else -> true
    }

    private fun value(ring: ActionRing, key: String): String = ring.argValue(key).orEmpty()

    private fun shown(ring: ActionRing, key: String, def: Field): String {
        val text = value(ring, key)
        val digits = when (def.kind) {
            Kind.STEPPER -> 2
            Kind.COORDINATE -> 3
            else -> return text
        }
        val number = text.toDoubleOrNull() ?: return text
        if (number == 0.0 && def.empty.isNotEmpty()) return ""
        return number.fmt(digits).trimEnd('0').trimEnd('.')
    }

    private fun commit(ring: ActionRing, key: String, text: String) {
        val error = RingEditing.edit(ring, RingArgs.Arg(key, text))
        val hadError = fieldError != null
        fieldError = error?.let { FieldError(key, it, text) }
        root.operation {
            listGroup.refresh()
            if (key in REBUILDS || error != null || hadError) inspectorGroup.refresh()
            true
        }
    }

    // delete opens the type picker instead of the next ring, so a double click cannot delete two
    private fun delete(ring: ActionRing) {
        val configs = configs ?: return
        root.ui.unfocus()
        RingEditing.remove(configs, ring)
        selected = null
        mode = Mode.PICK_TYPE
        fieldError = null
        undoVisible = true
        inspectorScroll = null
        refreshAll()
    }

    private fun undo() {
        val configs = configs?.takeIf(RingEditing::canRestore) ?: return
        selected = RingEditing.restore(configs)
        undoVisible = false
        renaming = null
        mode = if (selected == null) Mode.CONFIGS else Mode.RING
        refreshAll()
    }

    private fun duplicate(ring: ActionRing) {
        val configs = configs ?: return
        selected = RingEditing.duplicate(configs, ring, player)
        refreshAll()
    }

    private fun shortcut(key: Int, ctrl: Boolean): Boolean {
        if (root.ui.eventManager.focused != null) return false
        val ring = selected?.takeIf { mode == Mode.RING }
        when {
            key == Keybinds.KEY_DELETE && ring != null -> delete(ring)
            ctrl && key == Keybinds.KEY_Z && configs?.let(RingEditing::canRestore) == true -> undo()
            ctrl && key == Keybinds.KEY_D && ring != null -> duplicate(ring)
            else -> return false
        }
        return true
    }

    private fun addRing(type: String) {
        val configs = configs ?: return
        undoVisible = false
        val (ring, error) = RingEditing.place(configs, type, player)
        selected = ring
        fieldError = error?.let { FieldError("capture", it) }
        mode = Mode.RING
        inspectorScroll = null
        refreshAll()
    }

    private fun select(ring: ActionRing) {
        if (selected === ring && mode == Mode.RING) return
        root.ui.unfocus()
        undoVisible = false
        selected = ring
        mode = Mode.RING
        fieldError = null
        inspectorScroll = null
        refreshAll()
    }

    private fun refreshAll() {
        listGroup.refresh()
        inspectorGroup.refresh()
    }

    private fun nearestToPlayer(): ActionRing? {
        if (!inGame) return null
        val pos = player.position()
        return rings.filter {
            it.pos.distanceToSqr(pos) <= PICK_RANGE * PICK_RANGE
        }.minByOrNull { it.pos.distanceToSqr(pos) }
    }

    private fun ringCount(count: Int) = if (count == 1) "1 ring" else "$count rings"

    private fun displayName(type: String) =
        type.split('_').joinToString(" ") { part -> part.replaceFirstChar { it.titlecase(Locale.ROOT) } }

    private fun Double.fmt(digits: Int) = String.format(Locale.ROOT, "%.${digits}f", this)

    private fun Double.plain() = if (this == Math.floor(this)) toLong().toString() else toString()

    private class UnitSuffix(private val input: TextInput, private val unit: String, constraints: Constraints) :
        Element(constraints) {
        override fun drawCustom() {
            val font = UIRenderer.defaultFont
            val shown = if (input.text == "1" && unit.length > 2 && unit.endsWith("s")) unit.dropLast(1) else unit
            if (input.text.isEmpty() && input !== ui.eventManager.focused) return
            val x = if (unit.length == 1) input.x + UIRenderer.textWidth(input.text, FONT, font) + 1f
            else this.x + width - 10f - UIRenderer.textWidth(shown, UNIT_FONT, font)
            val y = if (unit.length == 1) input.y + (FONT - UNIT_FONT) * 0.7f else this.y + (height - UNIT_FONT) / 2f
            UIRenderer.text(shown, x, y, UNIT_FONT, theme.onSurfaceVariant.rgb, font)
        }
    }

    private class Toggle(private val read: () -> Boolean, private val write: (Boolean) -> Unit) {
        var value: Boolean
            get() = read()
            set(v) = write(v)
    }

    private enum class Kind { TEXT, COORDINATE, STEPPER, CHOICE, SWITCH }

    private class Field(
        val label: String,
        val kind: Kind,
        val unit: String = "",
        val empty: String = "",
        val ladder: List<Double> = emptyList(),
        val options: List<String> = emptyList(),
    )

    private fun stepper(label: String, unit: String, ladder: List<Double>, zero: String = "") =
        Field(label, Kind.STEPPER, unit, zero, ladder)

    private fun range(from: Int, to: Int, step: Int) = (from..to step step).map { it.toDouble() }

    private val BLOCKS = listOf(0.1, 0.25, 0.5, 0.75, 1.0, 1.5, 2.0, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0, 12.0, 16.0)
    private val TICKS = listOf(0, 1, 2, 3, 4, 5, 10, 15, 20, 30, 40, 60, 80, 100, 150, 200, 300, 400, 600, 800, 1200)
        .map { it.toDouble() }
    private val MILLIS = listOf(0, 50, 100, 150, 200, 250, 300, 400, 500, 750, 1000, 1500, 2000).map { it.toDouble() }

    private val FIELDS = mapOf(
        "pos_x" to Field("X", Kind.COORDINATE),
        "pos_y" to Field("Y", Kind.COORDINATE),
        "pos_z" to Field("Z", Kind.COORDINATE),
        "radius" to stepper("Radius", "blocks", BLOCKS),
        "height" to stepper("Height", "blocks", BLOCKS),
        "delay" to stepper("Delay", "ticks", TICKS),
        "ground" to Field("Wait until on ground", Kind.SWITCH),
        "yaw" to stepper("Yaw", "°", range(-180, 180, 15)),
        "pitch" to stepper("Pitch", "°", range(-90, 90, 15)),
        "x" to Field("Target X", Kind.TEXT, empty = "Ring centre"),
        "z" to Field("Target Z", Kind.TEXT, empty = "Ring centre"),
        "look" to Field("Turn camera", Kind.SWITCH),
        "sprint" to Field("Sprint", Kind.SWITCH),
        "jump" to Field("Jump while walking", Kind.SWITCH),
        "ticks" to stepper("Duration", "ticks", TICKS, "Until stopped"),
        "edge_jump.ticks" to stepper("Watch for edge", "ticks", TICKS.drop(1)),
        "wait" to stepper("Wait for landing", "ticks", TICKS),
        "brake" to Field("Brake", Kind.SWITCH),
        "hold" to stepper("Stand still", "ticks", TICKS),
        "smooth" to stepper("Turn time", "ms", MILLIS),
        "off" to Field("Stop sneaking instead", Kind.SWITCH),
        "item" to Field("Item", Kind.TEXT, empty = "Held item"),
        "swap.item" to Field("Or item", Kind.TEXT, empty = "Item ID"),
        "slot" to Field("Slot", Kind.CHOICE, options = (1..9).map { it.toString() }),
        "timer.action" to Field("Action", Kind.CHOICE, options = listOf("start", "stop")),
        "cmd" to Field("Command", Kind.TEXT, empty = "/command"),
        "side" to Field("Run on", Kind.CHOICE, options = listOf("server", "client")),
    )

    private val ADVANCED = setOf("align.x", "align.z")

    /**
     * Changing these shows, hides or clears other fields
     */
    private val REBUILDS = setOf("look", "off", "item", "slot")

    private val CAPTURE_LABELS = mapOf(
        "walk" to "Use my view",
        "rotate" to "Use my view",
        "align" to "Use my view",
        "use_item" to "Use my view",
        "swap" to "Use held item",
        "etherwarp" to "Use looked-at block",
    )
    private const val PANEL_W = 760f
    private const val PANEL_H = 560f
    private const val LIST_W = 240
    private const val TOP_H = 52
    private const val HEADER_H = 52
    private const val PAD = 16
    private const val ROW_H = 48
    private const val COLUMNS = 3
    private const val TILE_H = 44
    private const val TILE_GAP = 8f
    private const val FIELD_H = 38
    private const val CONTROL_W = 190
    private const val PICK_RANGE = 8.0
    private const val UNDO_MILLIS = 8000L
    private const val DOUBLE_CLICK_MILLIS = 500L
    private const val FONT = 14f
    private const val SMALL_FONT = 12.5f
    private const val UNIT_FONT = 12.5f
}
