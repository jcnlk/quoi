package quoi.module.impl.general.actionrings

import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import java.lang.reflect.Type

class RingConfig(var name: String = "Default", val rings: MutableList<ActionRing> = mutableListOf())

/**
 * Only the rings of the active config run
 */
@JsonAdapter(RingConfigsAdapter::class)
class RingConfigs(
    @SerializedName("active") private var activeName: String = "Default",
    val configs: MutableList<RingConfig> = mutableListOf(RingConfig())
) {
    var active: RingConfig
        get() = configs.firstOrNull { it.name == activeName } ?: configs.first()
        set(value) {
            activeName = value.name
        }

    fun create(): RingConfig = RingConfig(freeName()).also {
        configs.add(it)
        active = it
    }

    /**
     * Gives the config a new name if its own is taken
     */
    fun add(index: Int, config: RingConfig) {
        if (find(config.name) != null) config.name = freeName()
        configs.add(index, config)
    }

    fun rename(config: RingConfig, name: String): String? {
        val new = name.trim()
        if (new.isEmpty() || new.length > MAX_NAME) return "Enter a name with 1 to $MAX_NAME characters."
        if (find(new).let { it != null && it !== config }) return "There is already a config called $new."
        val wasActive = config === active
        config.name = new
        if (wasActive) active = config
        return null
    }

    private fun freeName() = generateSequence(2) { it + 1 }.map { "Config $it" }.first { find(it) == null }

    private fun find(name: String) = configs.firstOrNull { it.name.equals(name, ignoreCase = true) }

    private companion object {
        const val MAX_NAME = 32
    }
}

/**
 * Older versions stored the rings of Master Mode floors separately
 */
fun MutableMap<String, RingConfigs>.mergeMasterMode(world: String) {
    if (!world.startsWith("skyblock:dungeon:f")) return
    val oldKey = world.replace(":f", ":m")
    val old = this[oldKey]?.active?.rings ?: return
    val configs = getOrPut(world) { RingConfigs() }
    if (configs.active.rings.isEmpty()) configs.active.rings.addAll(old)
    else if (old.isNotEmpty()) configs.configs.add(RingConfig("Master Mode", old))
    // removed last, so an interrupted save never loses rings
    remove(oldKey)
}

/**
 * Older versions stored only the list of rings
 */
private class RingConfigsAdapter : JsonDeserializer<RingConfigs> {
    override fun deserialize(json: JsonElement, type: Type, context: JsonDeserializationContext): RingConfigs {
        if (json.isJsonArray) {
            val rings = object : TypeToken<MutableList<ActionRing>>() {}.type
            return RingConfigs(configs = mutableListOf(RingConfig(rings = context.deserialize(json, rings))))
        }
        val stored = json.asJsonObject
        val configs = object : TypeToken<MutableList<RingConfig>>() {}.type
        return RingConfigs(stored["active"].asString, context.deserialize(stored["configs"], configs))
    }
}
