package quoi.module.settings.impl

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.util.Objects
import quoi.api.abobaui.constraints.impl.positions.Centre
import quoi.api.abobaui.constraints.impl.size.Bounding
import quoi.api.abobaui.constraints.impl.size.Copying
import quoi.api.abobaui.dsl.*
import quoi.api.abobaui.elements.ElementScope
import quoi.api.abobaui.elements.impl.Block.Companion.outline
import quoi.api.abobaui.elements.impl.Text.Companion.string
import quoi.api.animations.Animation
import quoi.api.colour.Colour
import quoi.api.input.Keyboard
import quoi.api.input.Keyboard.modifierCodes
import quoi.api.input.Mouse
import quoi.api.input.CursorShape
import quoi.api.input.Keybinds
import quoi.config.KeyCodeAdapter
import quoi.module.settings.Saving
import quoi.module.settings.UIComponent
import quoi.utils.ThemeManager.theme
import quoi.utils.ui.cursor

private val keyCodeAdapter = KeyCodeAdapter()

class KeybindComponent(
    name: String,
    override val default: Keybinding = Keybinding(Keybinds.KEY_NONE),
    desc: String = ""
) : UIComponent<Keybinding>(name, desc), Saving {

    constructor(name: String, defaultKeyCode: Int, desc: String = "") : this(name, Keybinding(defaultKeyCode), desc)

    private val initialKey = default.key
    private val initialModifiers = default.modifiers.toSet()

    override var value: Keybinding = default

    private var key: Int
        get() = value.key
        set(newKey) {
            if (newKey == key) return
            value.key = newKey
        }

    fun onPress(block: () -> Unit): KeybindComponent {
        value.onPress = block
        return this
    }

    fun onRelease(block: () -> Unit): KeybindComponent {
        value.onRelease = block
        return this
    }

    override fun write(): JsonElement = JsonObject().apply {
        add("keyName", keyCodeAdapter.toJsonTree(value.key))
        if (value.modifiers.isNotEmpty()) {
            val mods = JsonArray()
            value.modifiers.forEach { mods.add(keyCodeAdapter.toJsonTree(it)) }
            add("modifiers", mods)
        }
    }

    override fun read(element: JsonElement) {
        if (!element.isJsonObject || !element.asJsonObject.has("keyName")) {
            value.clear()
            return
        }
        val obj = element.asJsonObject
        value.key = keyCodeAdapter.fromJsonTree(obj.get("keyName"))
        value.modifiers.clear()
        obj.get("modifiers")?.asJsonArray?.forEach {
            value.modifiers.add(keyCodeAdapter.fromJsonTree(it))
        }
    }

    override fun reset() {
        value.key = initialKey
        value.modifiers.clear()
        value.modifiers.addAll(initialModifiers)
    }

    fun getKeyName(): String {
        if (value.key == -1) return "None"
        val sb = StringBuilder()

        value.modifiers.forEach { mod ->
            val name = Keyboard.getKeyName(mod) ?: "Err" // should never err
            sb.append("$name + ")
        }

        val mainKey = when (val key = value.key) {
            in 1..Int.MAX_VALUE -> Keyboard.getKeyName(key) ?: "Err"
            else -> Mouse.getButtonName(key + 100)
        }
        sb.append(mainKey.replaceFirstChar { it.uppercaseChar() })

        return sb.toString()
    }

    private val excludes = mutableSetOf<Int>()
    private var includesOnly: MutableSet<Int>? = null

    fun excluding(vararg keys: Int): KeybindComponent {
        excludes.addAll(keys.toList())
        return this
    }

    fun includingOnly(vararg keys: Int): KeybindComponent {
        if (includesOnly == null) includesOnly = mutableSetOf()
        includesOnly!!.addAll(keys.toSet())
        return this
    }

    private fun updateBind(mainKey: Int) {
        value.key = mainKey
        value.modifiers.clear()
        if (mainKey in modifierCodes) return

        modifierCodes.forEach { mod ->
            if (Keyboard.isKeyDown(mod)) value.modifiers.add(mod)
        }
    }

    private fun isAllowed(key: Int) = if (includesOnly != null) key in includesOnly!! else key !in excludes

    override fun ElementScope<*>.draw(asSub: Boolean): ElementScope<*> = row(size(w = Copying)) { // todo redesign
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
            cursor(CursorShape.HAND)

            text(
                string = getKeyName(),
                size = theme.textSize,
                colour = theme.onSurfaceVariant
            ) {
                onValueChanged {
                    string = getKeyName()
                }
            }

            onClick(button = 0) {
                ui.focus(element)
            }

            onClick(nonSpecific = true) { (button) ->
                if (ui.eventManager.focused == element) {
                    updateBind(-100 + button)
                    ui.unfocus()
                    true
                } else false
            }

            onKeyPressed { (key, _) ->
                if (key == Keybinds.KEY_ESCAPE) {
                    value.clear()
                    ui.unfocus()
                } else if (key == Keybinds.KEY_ENTER) {
                    ui.unfocus()
                } else if (isAllowed(key)) {
                    updateBind(key)
                    if (key !in modifierCodes) ui.unfocus()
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

class Keybinding(var key: Int, val modifiers: MutableSet<Int> = mutableSetOf()) {

    /**
     * Intended to active when keybind is pressed.
     */
    var onPress: (() -> Unit)? = null

    var onRelease: (() -> Unit)? = null

    private var pressedKey: Int? = null

    internal fun handleInput(key: Int, pressed: Boolean) {
        if (pressed) {
            if (this.key != key || !isModifierDown()) return
            pressedKey = key
            onPress?.invoke()
        } else if (pressedKey == key) {
            pressedKey = null
            onRelease?.invoke()
        }
    }

    /**
     * @return `true` if [key] is held down.
     */
    fun isDown(): Boolean {
        if (key == Keybinds.KEY_NONE) return false
        val mainKeyDown = if (key < 0) Mouse.isButtonDown(key + 100) else Keyboard.isKeyDown(key)
        if (!mainKeyDown) return false

        return isModifierDown()
    }

    fun isModifierDown() = modifiers.all { Keyboard.isKeyDown(it) }

    fun clear() {
        key = Keybinds.KEY_NONE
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
