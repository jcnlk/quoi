package quoi.module.settings.impl

import com.google.gson.JsonObject
import com.mojang.blaze3d.platform.cursor.CursorTypes
import quoi.api.abobaui.constraints.impl.positions.Centre
import quoi.api.abobaui.constraints.impl.size.Bounding
import quoi.api.abobaui.constraints.impl.size.Copying
import quoi.api.abobaui.dsl.*
import quoi.api.abobaui.elements.ElementScope
import quoi.api.abobaui.elements.impl.Text.Companion.maxWidth
import quoi.api.abobaui.elements.impl.Text.Companion.string
import quoi.api.abobaui.elements.impl.TextInput
import quoi.api.colour.Colour
import quoi.api.customtriggers.ui.Computed
import quoi.api.customtriggers.ui.label
import quoi.api.input.Keybinds
import quoi.module.impl.render.clickgui.ClickGui.description
import quoi.module.settings.UIComponent
import quoi.utils.ThemeManager.theme
import quoi.utils.ui.cursor
import quoi.utils.ui.elements.themedInput
import quoi.api.abobaui.elements.impl.TextInput.Companion.maxWidth as inputMaxWidth

/**
 * A list of named presets for a set of settings.
 *
 * Presets are saved through the input below the list (Enter or the plus button)
 * and loaded, overwritten or deleted with the buttons next to each preset.
 * Names are case-insensitive, so saving under an existing name overwrites that preset.
 *
 * The preset that matches the current settings is highlighted and has no load or save button.
 * If the settings are changed after loading, the preset stays marked until they match one again.
 *
 * The presets aren't saved with the module, [store] has to save them itself, e.g. a `configMap`.
 *
 * @param store Saved presets by name.
 * @param maxLength Maximum length of a preset name.
 * @param capture Returns the current settings as a preset.
 * @param apply Applies a preset to the settings.
 */
class PresetComponent(
    name: String,
    private val store: MutableMap<String, JsonObject>,
    desc: String = "",
    val maxLength: Int = 32,
    private val capture: () -> JsonObject,
    private val apply: (JsonObject) -> Unit,
) : UIComponent<MutableMap<String, JsonObject>>(name, desc) {

    override val default: MutableMap<String, JsonObject> = store

    override var value: MutableMap<String, JsonObject>
        get() = store
        set(_) {}

    /**
     * The preset that was saved or loaded last.
     */
    var active: String? = null
        private set

    /**
     * Presets that match the current settings.
     * Entries without a setting are ignored, since loading them doesn't change anything.
     */
    fun matching(): List<String> {
        val current = capture()
        return store.filter { (_, preset) ->
            preset.entrySet().all { (setting, value) -> !current.has(setting) || current[setting] == value }
        }.keys.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }

    /**
     * The preset that matches the current settings, preferring [active] if several do.
     */
    val loaded: String?
        get() = matching().let { matches -> active?.takeIf { it in matches } ?: matches.firstOrNull() }

    /**
     * The preset that was loaded last, if the settings were changed since and don't match any preset.
     */
    val changed: String?
        get() = active?.takeIf { matching().isEmpty() }

    override val valueState: Any
        get() = listOf(store.keys.toList(), active, matching())

    /**
     * Keeps the presets, they're user data and not part of the module's settings.
     */
    override fun reset() {}

    private fun key(name: String) = store.keys.firstOrNull { it.equals(name, ignoreCase = true) }

    /**
     * Saves the current settings as [name], overwriting a preset with the same name.
     * Returns the stored name, or `null` if [name] is blank.
     */
    fun save(name: String): String? {
        val trimmed = name.trim().take(maxLength)
        if (trimmed.isEmpty()) return null
        val key = key(trimmed) ?: trimmed
        store[key] = capture()
        active = key
        return key
    }

    /**
     * Applies the preset [name]. Returns `false` if it doesn't exist.
     */
    fun load(name: String): Boolean {
        val key = key(name) ?: return false
        apply(store[key] ?: return false)
        active = key
        return true
    }

    /**
     * Deletes the preset [name]. Returns `false` if it doesn't exist.
     */
    fun delete(name: String): Boolean {
        val key = key(name) ?: return false
        store.remove(key)
        if (active == key) active = null
        return true
    }

    /**
     * Small text button for the actions of a preset.
     */
    private fun ElementScope<*>.pill(
        label: String,
        height: Float,
        colour: Colour,
        textColour: Colour,
        desc: String,
        action: () -> Unit,
    ) = block(
        size(w = Bounding + 12.px, h = height.px),
        colour = colour,
        radius = 4.radius()
    ) {
        tonalHover()
        cursor(CursorTypes.POINTING_HAND)
        text(string = label, size = 14.px, colour = textColour, pos = at(x = 6.px, y = Centre))
        onClick {
            action()
            true
        }
    }.description(desc)

    override fun ElementScope<*>.draw(asSub: Boolean): ElementScope<*> = column(size(w = Copying), gap = 4.px) {
        val rowHeight = if (asSub) 22f else 24f
        val inputHeight = if (asSub) 22f else 25f
        val pillHeight = rowHeight - 6f

        group(size(w = Copying, h = 18.px)) {
            fun rebuild() {
                element.removeAll()
                text(
                    string = if (store.isEmpty()) name else "$name (${store.size})",
                    size = theme.textSize,
                    colour = theme.onSurfaceVariant,
                    pos = at(x = 0.px, y = Centre)
                ) {
                    maxWidth(Copying)
                }
                element.redraw()
            }
            rebuild()
            onValueChanged { rebuild() }
        }

        val list = column(size(w = Copying), gap = 3.px) {}

        fun rebuildList() {
            list.element.removeAll()
            list.apply {
                if (store.isEmpty()) {
                    group(size(w = Copying, h = rowHeight.px)) {
                        text(
                            string = "No presets yet",
                            size = theme.textSize,
                            colour = theme.outline,
                            pos = at(x = 6.px, y = Centre)
                        )
                    }
                }

                val loaded = loaded
                val changed = changed
                store.keys.sortedWith(String.CASE_INSENSITIVE_ORDER).forEach { preset ->
                    val isLoaded = preset == loaded

                    block(
                        size(w = Copying, h = rowHeight.px),
                        colour = theme.surfaceContainerHighest,
                        radius = if (asSub) 4.radius() else 5.radius()
                    ) {
                        // loaded preset, or the last loaded one if it was changed
                        if (isLoaded || preset == changed) {
                            block(
                                constrain(x = 0.px, y = Centre, w = 3.px, h = (rowHeight - 8f).px),
                                colour = if (isLoaded) theme.primary else theme.outline,
                                radius = 2.radius()
                            )
                        }

                        val buttons =
                            row(
                                constrain(x = 3.px.alignOpposite, y = Centre, w = Bounding, h = pillHeight.px),
                                gap = 3.px
                            ) {
                                // would do nothing while the settings match
                                if (!isLoaded) {
                                    pill(
                                        "Load",
                                        pillHeight,
                                        theme.primary,
                                        theme.onPrimary,
                                        "Applies this preset to the current settings."
                                    ) { load(preset) }

                                    pill(
                                        "Save",
                                        pillHeight,
                                        theme.surfaceContainerHigh,
                                        theme.onSurface,
                                        "Overwrites this preset with the current settings."
                                    ) { save(preset) }
                                }

                                block(
                                    size(w = pillHeight.px, h = pillHeight.px),
                                    colour = theme.surfaceContainerHigh,
                                    radius = 4.radius()
                                ) {
                                    tonalHover()
                                    cursor(CursorTypes.POINTING_HAND)
                                    image(
                                        image = theme.closeImage,
                                        constraints = size(w = 9.px, h = 9.px),
                                        colour = theme.onSurfaceVariant
                                    )
                                    onClick {
                                        delete(preset)
                                        true
                                    }
                                }.description("Deletes this preset.")
                            }

                        // the buttons have no width until the first layout
                        label(
                            text = { preset },
                            size = theme.textSize.pixels,
                            colour = { if (isLoaded) theme.primary else theme.onSurface },
                            constraints = constrain(
                                x = 8.px,
                                y = Centre,
                                w = Computed { it.parent!!.width - buttons.element.width - 16f }
                            )
                        )
                    }
                }
            }
            list.element.redraw()
        }

        rebuildList()
        list.onValueChanged { rebuildList() }

        lateinit var input: ElementScope<TextInput>

        fun submit() {
            if (save(input.string) != null) input.string = ""
        }

        row(size(w = Copying), gap = 4.px) {
            input = themedInput(size = size(w = Copying - (inputHeight + 4f).px, h = inputHeight.px)) {
                textInput(
                    placeholder = "New preset name...",
                    size = theme.textSize,
                    colour = theme.onSurface,
                    caretColour = theme.primary,
                    placeHolderColour = theme.onSurfaceVariant,
                    pos = at(x = 3.percent),
                ) {
                    inputMaxWidth(94.percent)
                    // enter also unfocuses the input, but keeps its text
                    onKeyPressed { (key) ->
                        if (key == Keybinds.KEY_ENTER || key == Keybinds.KEY_NUMPAD_ENTER) submit()
                        false
                    }
                }
            }

            block(
                size(w = inputHeight.px, h = inputHeight.px),
                colour = theme.primary,
                radius = 5.radius()
            ) {
                tonalHover()
                cursor(CursorTypes.POINTING_HAND)
                text(string = "+", size = 18.px, colour = theme.onPrimary, pos = at(x = Centre, y = Centre))
                onClick {
                    submit()
                    true
                }
            }.description("Saves the current settings under the typed name. Pressing Enter works too.")
        }
    }
}
