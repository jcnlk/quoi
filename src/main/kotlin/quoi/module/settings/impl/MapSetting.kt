package quoi.module.settings.impl

import com.google.gson.JsonElement
import com.google.gson.reflect.TypeToken
import quoi.module.settings.Saving
import quoi.module.settings.Setting
import java.lang.reflect.Type

/**
 * This [Setting] is designed to store values within a [map][MutableMap].
 *
 * Reset restores a shallow snapshot of the construction-time entries in the current map.
 *
 * @param name Name of the setting (This is required to identify it while saving/loading)
 * @param default The map instance
 * @param type Type of the map (This is required due to kotlin erasing types, you can avoid this by using the Function)
 */
class MapSetting<K : Any, V : Any, T : MutableMap<K, V>>(
    name: String,
    override val default: T,
    private val type: Type,
) : Setting<T>(name, description = ""),
    Saving {

    private val initialContents = default.toMap()

    override var value: T = default
        set(value) {
            field = value
            changed()
        }

    override fun reset() {
        value.clear()
        value.putAll(initialContents)
        changed()
    }

    override fun write(): JsonElement = gson.toJsonTree(value)

    override fun read(element: JsonElement) {
        val temp = gson.fromJson<Map<K, V>>(element, type)
        value.clear()
        value.putAll(temp)
        changed()
    }
}

inline fun <reified K : Any, reified V : Any, reified T : MutableMap<K, V>> MapSetting(
    name: String,
    default: T,
): MapSetting<K, V, T> = MapSetting(name, default, object : TypeToken<T>() {}.type)
