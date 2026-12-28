@file:Suppress("ktlint:standard:import-ordering") // Stonecutter directives are part of the import list.

package quoi.api.input

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.input.InputQuirks
//? if <26.3
import org.lwjgl.glfw.GLFW
import quoi.QuoiMod.mc

object Keyboard {
    val modifierKeys = intArrayOf(
        Keybinds.KEY_LEFT_CONTROL,
        Keybinds.KEY_RIGHT_CONTROL,
        Keybinds.KEY_LEFT_SHIFT,
        Keybinds.KEY_RIGHT_SHIFT,
        Keybinds.KEY_LEFT_ALT,
        Keybinds.KEY_RIGHT_ALT
    ).map(::key).toTypedArray()

    interface ModState {
        val isCtrlDown: Boolean
        val isShiftDown: Boolean
        val isAltDown: Boolean
        val isEditKeyDown
            get() = if (!InputQuirks.REPLACE_CTRL_KEY_WITH_CMD_KEY) isCtrlDown
            else isKeyDown(Keybinds.KEY_LEFT_SUPER) || isKeyDown(Keybinds.KEY_RIGHT_SUPER)

        val isLeftCtrlDown: Boolean
        val isLeftShiftDown: Boolean
        val isLeftAltDown: Boolean

        val isRightCtrlDown: Boolean
        val isRightShiftDown: Boolean
        val isRightAltDown: Boolean
    }

    object Modifier : ModState {
        override val isLeftCtrlDown get() = isKeyDown(Keybinds.KEY_LEFT_CONTROL)
        override val isRightCtrlDown get() = isKeyDown(Keybinds.KEY_RIGHT_CONTROL)

        override val isLeftShiftDown get() = isKeyDown(Keybinds.KEY_LEFT_SHIFT)
        override val isRightShiftDown get() = isKeyDown(Keybinds.KEY_RIGHT_SHIFT)

        override val isLeftAltDown get() = isKeyDown(Keybinds.KEY_LEFT_ALT)
        override val isRightAltDown get() = isKeyDown(Keybinds.KEY_RIGHT_ALT)

        override val isCtrlDown get() = isLeftCtrlDown || isRightCtrlDown
        override val isShiftDown get() = isLeftShiftDown || isRightShiftDown
        override val isAltDown get() = isLeftAltDown || isRightAltDown
    }

    fun key(code: Int): InputConstants.Key = InputConstants.Type.KEYSYM.getOrCreate(code)

    fun getKeyName(key: InputConstants.Key): String? = when {
        key == InputConstants.UNKNOWN -> "None"
        key.type == InputConstants.Type.MOUSE -> Mouse.getButtonName(key.value)
        else -> getKeyName(key.value)
    }

    @JvmStatic
    fun getKeyName(key: Int): String? {
        if (key == Keybinds.KEY_NONE) return "None"

        //? if <26.3 {
        val scancode = GLFW.glfwGetKeyScancode(key)
        if (scancode == -1) return null

        return GLFW.glfwGetKeyName(key, scancode) ?: when (key) {
            //?} else {
            /*return InputConstants.Type.KEYSYM.getOrCreate(key).displayName.string.ifBlank { null } ?: when (key) {
            *///?}
            Keybinds.KEY_SPACE -> "Space"
            Keybinds.KEY_ENTER -> "Enter"
            Keybinds.KEY_TAB -> "Tab"
            Keybinds.KEY_BACKSPACE -> "Backspace"
            Keybinds.KEY_INSERT -> "Insert"
            Keybinds.KEY_DELETE -> "Delete"
            Keybinds.KEY_RIGHT -> "Arrow Right"
            Keybinds.KEY_LEFT -> "Arrow Left"
            Keybinds.KEY_DOWN -> "Arrow Down"
            Keybinds.KEY_UP -> "Arrow Up"
            Keybinds.KEY_LEFT_SHIFT -> "LShift"
            Keybinds.KEY_RIGHT_SHIFT -> "RShift"
            Keybinds.KEY_LEFT_CONTROL -> "LCtrl"
            Keybinds.KEY_RIGHT_CONTROL -> "RCtrl"
            Keybinds.KEY_LEFT_ALT -> "LAlt"
            Keybinds.KEY_RIGHT_ALT -> "RAlt"
            //? if <26.3 {
            in Keybinds.KEY_F1..GLFW.GLFW_KEY_F25 -> "F${key - Keybinds.KEY_F1 + 1}"
            //?} else {
            /*in Keybinds.KEY_F1..Keybinds.KEY_F12 ->
                "F${key - Keybinds.KEY_F1 + 1}"
            in InputConstants.KEY_F13..InputConstants.KEY_F24 ->
                "F${key - InputConstants.KEY_F13 + 13}"
            *///?}
            // keys like caps lock or page up are only named by the game
            else -> InputConstants.Type.KEYSYM.getOrCreate(key).displayName.string.ifBlank { null }
        }
    }

    @JvmStatic
    fun isKeyDown(key: InputConstants.Key): Boolean {
        if (key == InputConstants.UNKNOWN) return false
        return when (key.type) {
            InputConstants.Type.MOUSE -> Mouse.isButtonDown(key.value)
            InputConstants.Type.KEYSYM -> isKeyDown(key.value)
            //? if <26.3
            InputConstants.Type.SCANCODE -> false
        }
    }

    @JvmStatic
    fun isKeyDown(key: Int): Boolean {
        //? if <26.3 {
        val state = GLFW.glfwGetKey(mc.window.handle(), key)
        return state == GLFW.GLFW_PRESS || state == GLFW.GLFW_REPEAT
        //?} else {
        /*return InputConstants.isKeyDown(key)
        *///?}
    }
}
