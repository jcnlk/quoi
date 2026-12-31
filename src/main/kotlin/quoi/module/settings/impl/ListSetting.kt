package quoi.module.settings.impl

import com.google.gson.JsonElement
import com.google.gson.reflect.TypeToken
import quoi.module.settings.Saving
import quoi.module.settings.Setting
import java.lang.reflect.Type

/**
 * modified Odin (BSD-3-Clause)
 * copyright (c) 2025, odtheking
 * original: https://github.com/odtheking/Odin/blob/main/src/main/kotlin/com/odtheking/odin/clickgui/settings/impl/ListSetting.kt
 *
 * This setting is only designed to store values as a list.
 *
 * Reset restores a shallow snapshot of the construction-time contents in the current collection.
 *
 * @author Stivais
 */
class ListSetting<E, T : MutableCollection<E>>(name: String, override val default: T, private val type: Type) :
    Setting<T>(name, ""),
    Saving {

    private val initialContents = default.toList()

    override var value: T = default
        set(value) {
            field = value
            changed()
        }

    override fun reset() {
        value.clear()
        value.addAll(initialContents)
        changed()
    }

    override fun write(): JsonElement = gson.toJsonTree(value)

    override fun read(element: JsonElement) {
        element.asJsonArray?.let {
            val temp = gson.fromJson<T>(it, type)
            value.clear()
            value.addAll(temp)
            changed()
        }
    }
}

inline fun <reified E : Any, reified T : MutableCollection<E>> ListSetting(
    name: String,
    default: T,
): ListSetting<E, T> = ListSetting(name, default, object : TypeToken<T>() {}.type)
