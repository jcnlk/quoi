package quoi.api.customtriggers.triggers

import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName
import com.mojang.blaze3d.platform.InputConstants
import com.mojang.blaze3d.platform.cursor.CursorTypes
import quoi.api.abobaui.constraints.impl.size.Copying
import quoi.api.abobaui.dsl.*
import quoi.api.abobaui.elements.ElementScope
import quoi.api.abobaui.elements.impl.Text.Companion.textSupplied
import quoi.api.customtriggers.TriggerContext
import quoi.api.input.Keybinds
import quoi.api.input.Keyboard
import quoi.api.input.Mouse
import quoi.config.KeyCodeAdapter
import quoi.config.TypeName
import quoi.utils.ThemeManager.theme
import quoi.utils.ui.cursor

@TypeName("key_pressed")
class KeyTrigger(
    @field:SerializedName("keyName")
    @field:JsonAdapter(KeyCodeAdapter::class, nullSafe = false)
    var key: InputConstants.Key = InputConstants.UNKNOWN
) : Trigger {
    override val eventKind get() = TriggerContext.Kind.KEY

    override fun validationError() = if (key == InputConstants.UNKNOWN) "Choose a key or mouse button." else null

    override fun matches(ctx: TriggerContext): Boolean {
        return ctx is TriggerContext.Key && ctx.key == key
    }

    private fun keyName() = Keyboard.getKeyName(key) ?: "Unknown"

    override fun displayString() = "Key [${keyName()}] pressed"

    override fun ElementScope<*>.draw() = column(size(w = Copying), gap = 8.px) {
        block(size(280.px.coerceAtMost(Copying), 32.px), colour = theme.surfaceContainerHighest, radius = 5.radius()) {
            textSupplied(
                supplier = { if (ui.eventManager.focused == element) "Press a key or mouse button..." else keyName() },
                size = theme.textSize, colour = theme.onSurface
            )
            cursor(CursorTypes.POINTING_HAND)
            onClick(nonSpecific = true) { (button) ->
                if (ui.eventManager.focused == element) {
                    key = Mouse.key(button)
                    ui.unfocus()
                } else ui.focus(element)
                true
            }
            onKeyPressed { (pressed, _) ->
                key = if (pressed == Keybinds.KEY_ESCAPE) InputConstants.UNKNOWN else Keyboard.key(pressed)
                ui.unfocus()
                true
            }
        }
    }
}
