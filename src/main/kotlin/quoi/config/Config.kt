package quoi.config

import com.google.gson.*
import quoi.QuoiMod.logger
import quoi.QuoiMod.mc
import quoi.api.events.GameEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.once
import quoi.module.ModuleManager
import quoi.module.settings.Saving
import java.io.File
import java.io.IOException

/**
 * This class handles loading and saving Modules and their settings.
 *
 * @author Stivais
 */
object Config : EventListener {

    private val gson = GsonBuilder().setPrettyPrinting().create()
    private var loaded = false

    private val configFile = File(mc.gameDirectory, "config/quoi!/quoi-config.json").apply {
        try {
            parentFile?.mkdirs()
            createNewFile()
        } catch (e: IOException) {
            println("Error initializing module config\n${e.message}")
            logger.error("Error initializing module config", e)
        }
    }

    init {
        once<GameEvent.Unload> { save() }
    }

    fun load() {
        loaded = false
        // a malformed config shouldn't crash the game
        @Suppress("TooGenericExceptionCaught")
        try {
            with(configFile.bufferedReader().use { it.readText() }) {
                if (isEmpty()) {
                    loaded = true
                    return
                }

                val jsonElement = JsonParser.parseString(this)
                val jsonArray = if (jsonElement.isJsonArray) jsonElement.asJsonArray else return

                for (entry in jsonArray) {
                    val moduleObj = entry as? JsonObject ?: continue
                    val name = (moduleObj.get("name") as? JsonPrimitive)
                        ?.takeIf { it.isString }?.asString ?: continue
                    val module = ModuleManager.getModuleByName(name) ?: continue
                    val enabled = (moduleObj.get("enabled") as? JsonPrimitive)
                        ?.asString?.lowercase()?.toBooleanStrictOrNull() ?: module.enabled
                    if (enabled != module.enabled) module.toggle()
                    val settingsElement = moduleObj.get("settings") ?: continue

                    when {
                        settingsElement.isJsonArray -> {
                            for (j in settingsElement.asJsonArray) {
                                val settingObj = j?.asJsonObject?.entrySet() ?: continue
                                val setting = module.getSettingByName(settingObj.firstOrNull()?.key) ?: continue
                                if (setting is Saving) setting.read(settingObj.first().value)
                            }
                        }

                        settingsElement.isJsonObject -> {
                            val settingObj = settingsElement.asJsonObject.entrySet()
                            for ((key, value) in settingObj) {
                                val setting = module.getSettingByName(key) ?: continue
                                if (setting is Saving) setting.read(value)
                            }
                        }
                    }
                }
                loaded = true
            }
        } catch (e: Exception) {
            println("Error loading config.\n${e.message}")
            logger.error("Error initializing module config", e)
        }
    }

    fun save() {
        if (!loaded) return
        // report any save failure instead of crashing the game
        @Suppress("TooGenericExceptionCaught")
        try {
            // reason doing this is better is that
            // using like a custom serializer leaves 'null' in settings that don't save
            // code looks hideous tho, but it fully works
            val jsonArray = JsonArray().apply {
                for (module in ModuleManager.modules) {
                    add(JsonObject().apply {
                        add("name", JsonPrimitive(module.name))
                        add("enabled", JsonPrimitive(module.enabled))
                        add("settings", JsonObject().apply {
                            for (setting in module.settings) {
                                if (setting is Saving) add(setting.jsonName, setting.write())
                            }
                        })
                    })
                }
            }
            writeConfigAtomically(configFile) { gson.toJson(jsonArray, it) }
        } catch (e: Exception) {
            println("Error saving config.\n${e.message}")
            logger.error("Error saving config.", e)
        }
    }
}
