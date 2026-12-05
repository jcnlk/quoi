package quoi.api.input

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.blaze3d.platform.cursor.CursorType
import quoi.QuoiMod.mc

object Mouse {
    fun key(button: Int): InputConstants.Key = InputConstants.Type.MOUSE.getOrCreate(button)

    fun getButtonName(code: Int): String = when (code) {
        InputConstants.MOUSE_BUTTON_LEFT -> "Mouse Left"
        InputConstants.MOUSE_BUTTON_RIGHT -> "Mouse Right"
        InputConstants.MOUSE_BUTTON_MIDDLE -> "Mouse Middle"
        InputConstants.MOUSE_BUTTON_4 -> "Mouse 4"
        InputConstants.MOUSE_BUTTON_5 -> "Mouse 5"
        InputConstants.MOUSE_BUTTON_6 -> "Mouse 6"
        InputConstants.MOUSE_BUTTON_7 -> "Mouse 7"
        InputConstants.MOUSE_BUTTON_8 -> "Mouse 8"
        else -> "Unknown"
    }

    fun isButtonDown(code: Int): Boolean {
        // poll the physical button state even if the click event was cancelled
        //? if <26.3 {
        if (code !in InputConstants.MOUSE_BUTTON_LEFT..InputConstants.MOUSE_BUTTON_8) return false
        val state = org.lwjgl.glfw.GLFW.glfwGetMouseButton(mc.window.handle(), code)
        return state == InputConstants.PRESS || state == InputConstants.REPEAT
        //?} else {
        /*
        if (code !in 1..Int.SIZE_BITS) return false
        val state = org.lwjgl.sdl.SDLMouse.SDL_GetMouseState(null, null)
        return state and (1 shl (code - 1)) != 0
        *///?}
    }

    val mx: Float get() = mc.mouseHandler.xpos().toFloat()

    val my: Float get() = mc.mouseHandler.ypos().toFloat()

    fun setCursor(cursor: CursorType) {
        //~ if >=26.3 'cursor.select(mc.window)' -> 'cursor.select()'
        cursor.select(mc.window)
    }
}
