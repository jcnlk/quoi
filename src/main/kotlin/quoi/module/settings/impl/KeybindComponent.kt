package quoi.module.settings.impl

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import com.mojang.blaze3d.platform.InputConstants
import com.mojang.blaze3d.platform.cursor.CursorTypes
import quoi.api.abobaui.constraints.impl.positions.Centre
import quoi.api.abobaui.constraints.impl.size.Bounding
import quoi.api.abobaui.constraints.impl.size.Copying
import quoi.api.abobaui.dsl.*
import quoi.api.abobaui.elements.ElementScope
import quoi.api.abobaui.elements.impl.Block.Companion.outline
import quoi.api.abobaui.elements.impl.Text.Companion.string
import quoi.api.animations.Animation
import quoi.api.colour.Colour
import quoi.api.input.Keybinds
import quoi.api.input.Keyboard
import quoi.api.input.Keyboard.modifierKeys
import quoi.api.input.Mouse
import quoi.config.KeyCodeAdapter
import quoi.module.Feature
import quoi.module.settings.Saving
import quoi.module.settings.UIComponent
import quoi.utils.ThemeManager.theme
import quoi.utils.ui.cursor
import java.util.Objects

private val keyCodeAdapter = KeyCodeAdapter()

class KeybindComponent(name: String, override val default: Keybinding = Keybinding(), desc: String = "") :
    UIComponent<Keybinding>(name, desc),
    Saving {

    constructor(name: String, defaultKeyCode: Int, desc: String = "") : this(name, Keybinding(defaultKeyCode), desc)

    // presses only count while this runs, always if null
    internal var owner: Feature? = null

    private val initialKey = default.key
    private val initialModifiers = default.modifiers.toSet()

    override var value: Keybinding = default
        set(value) {
            field = value
            changed()
        }

    fun onPress(block: () -> Unit): KeybindComponent {
        value.onPress = block
        return this
    }

    fun onRelease(block: () -> Unit): KeybindComponent {
        value.onRelease = block
        return this
    }

    internal fun handleInput(key: InputConstants.Key, pressed: Boolean) =
        value.handleInput(key, pressed, active = owner?.running != false)

    override fun write(): JsonElement = JsonObject().apply {
        add("keyName", keyCodeAdapter.toJsonTree(value.key))
        if (value.modifiers.isNotEmpty()) {
            val mods = JsonArray()
            value.modifiers.forEach { mods.add(keyCodeAdapter.toJsonTree(it)) }
            add("modifiers", mods)
        }
    }

    override fun read(element: JsonElement) {
        val obj = element as? JsonObject ?: return reset()
        val key = obj.get("keyName") as? JsonPrimitive ?: return reset()
        val modifiers = obj.get("modifiers")?.let { it as? JsonArray ?: return reset() }
        if (!key.isString || modifiers?.any { (it as? JsonPrimitive)?.isString != true } == true) return reset()

        val loadedModifiers = modifiers?.map(keyCodeAdapter::fromJsonTree).orEmpty()
        value.key = keyCodeAdapter.fromJsonTree(key)
        value.modifiers.clear()
        value.modifiers.addAll(loadedModifiers)
        changed()
    }

    override fun reset() {
        value.key = initialKey
        value.modifiers.clear()
        value.modifiers.addAll(initialModifiers)
        changed()
    }

    fun getKeyName(): String {
        if (value.key == InputConstants.UNKNOWN) return "None"
        val sb = StringBuilder()

        value.modifiers.forEach { mod ->
            val name = Keyboard.getKeyName(mod) ?: "Err" // should never err
            sb.append("$name + ")
        }

        val mainKey = Keyboard.getKeyName(value.key) ?: "Err"
        sb.append(mainKey.replaceFirstChar { it.uppercaseChar() })

        return sb.toString()
    }

    private val excludes = mutableSetOf<InputConstants.Key>()
    private var includesOnly: MutableSet<InputConstants.Key>? = null

    fun excluding(vararg keys: Int): KeybindComponent {
        excludes.addAll(keys.map(Keyboard::key))
        return this
    }

    fun includingOnly(vararg keys: InputConstants.Key): KeybindComponent {
        if (includesOnly == null) includesOnly = mutableSetOf()
        includesOnly!!.addAll(keys.toSet())
        return this
    }

    private fun updateBind(mainKey: InputConstants.Key) {
        value.key = mainKey
        value.modifiers.clear()
        if (mainKey !in modifierKeys) modifierKeys.filterTo(value.modifiers, Keyboard::isKeyDown)
        changed()
    }

    private fun isAllowed(key: InputConstants.Key) = includesOnly?.contains(key) ?: (key !in excludes)

    override fun ElementScope<*>.draw(asSub: Boolean): ElementScope<*> = row(size(w = Copying)) {
        // todo redesign
        text(
            string = name,
            size = theme.textSize,
            colour = theme.onSurfaceVariant,
            pos = at(y = Centre)
        )
        val w = Bounding + 5.px
        block(
            constrain(
                x = 0.px.alignOpposite,
                w = if (asSub) w else w.coerceAtLeast(32.5.px),
                h = if (asSub) Bounding else 20.px
            ),
            colour = theme.surfaceContainerHighest,
            5.radius()
        ) {
            val outlineCol = Colour.Animated(
                from = theme.outline,
                to = theme.primary
            )
            outline(outlineCol, thickness = 2.px)
//            tonalHover()
            cursor(CursorTypes.POINTING_HAND)

            text(
                string = getKeyName(),
                size = theme.textSize,
                colour = theme.onSurfaceVariant
            ) {
                onValueUpdated {
                    string = getKeyName()
                }
            }

            onClick {
                ui.focus(element)
            }

            onClick(nonSpecific = true) { (button) ->
                if (ui.eventManager.focused == element) {
                    updateBind(Mouse.key(button))
                    ui.unfocus()
                    true
                } else false
            }

            onKeyPressed { (key, _) ->
                val input = Keyboard.key(key)
                if (key == Keybinds.KEY_ESCAPE) {
                    value.clear()
                    changed()
                    ui.unfocus()
                } else if (key == Keybinds.KEY_ENTER) {
                    ui.unfocus()
                } else if (isAllowed(input)) {
                    updateBind(input)
                    if (input !in modifierKeys) ui.unfocus()
                } else {
                    ui.unfocus()
                }
                true
            }

            onKeyReleased {
                ui.unfocus()
                true
            }

            onFocusChanged {
                outlineCol.animate(0.25.seconds, style = Animation.Style.EaseInOutQuint)
            }
        }
    }
}

class Keybinding(
    var key: InputConstants.Key = InputConstants.UNKNOWN,
    val modifiers: MutableSet<InputConstants.Key> = mutableSetOf()
) {
    constructor(keyCode: Int) : this(Keyboard.key(keyCode))

    /**
     * Intended to active when keybind is pressed.
     */
    var onPress: (() -> Unit)? = null

    var onRelease: (() -> Unit)? = null

    private var pressedKey: InputConstants.Key? = null

    internal fun handleInput(key: InputConstants.Key, pressed: Boolean, active: Boolean) {
        if (pressed) {
            if (this.key != key) return
            // H shouldn't trigger on Ctrl + H
            if (modifierKeys.any { it != key && Keyboard.isKeyDown(it) != (it in modifiers) }) return
            pressedKey = key
            if (active) onPress?.invoke()
        } else if (pressedKey == key) {
            pressedKey = null
            onRelease?.invoke()
        }
    }

    /**
     * @return `true` if [key] is held down.
     */
    fun isDown(): Boolean = Keyboard.isKeyDown(key) && isModifierDown()

    fun isModifierDown() = modifiers.all { Keyboard.isKeyDown(it) }

    fun clear() {
        key = InputConstants.UNKNOWN
        modifiers.clear()
    }

    override fun hashCode(): Int = Objects.hash(key, modifiers, onPress, onRelease)
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as Keybinding

        if (key != other.key) return false
        if (modifiers != other.modifiers) return false
        if (onPress != other.onPress) return false
        if (onRelease != other.onRelease) return false

        return true
    }
}
