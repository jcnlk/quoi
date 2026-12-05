package quoi.api.input

import com.mojang.blaze3d.platform.cursor.CursorType
import com.mojang.blaze3d.platform.cursor.CursorTypes

object CursorShape {
    val ARROW: CursorType get() = CursorTypes.ARROW
    val HAND: CursorType get() = CursorTypes.POINTING_HAND
    val IBEAM: CursorType get() = CursorTypes.IBEAM
    val CROSSHAIR: CursorType get() = CursorTypes.CROSSHAIR
    val HRESIZE: CursorType get() = CursorTypes.RESIZE_EW
    val VRESIZE: CursorType get() = CursorTypes.RESIZE_NS
    val NORMAL: CursorType get() = CursorType.DEFAULT
}
