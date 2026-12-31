package quoi.config

import com.google.gson.*
import net.fabricmc.loader.api.FabricLoader
import quoi.QuoiMod.logger
import quoi.QuoiMod.mc
import quoi.api.events.GameEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.once
import quoi.api.skyblock.dungeon.Dungeon
import quoi.module.ModuleManager
import quoi.module.impl.dungeon.autoclear.executor.ClearExecutor
import quoi.module.impl.dungeon.autoroutes.AutoRoutes
import quoi.module.impl.dungeon.autoroutes.AutoRoutesCommand
import quoi.module.impl.misc.customtriggers.TriggerManager
import quoi.module.impl.render.clickgui.ClickGui
import quoi.module.settings.Saving
import quoi.module.settings.Setting
import quoi.utils.ui.hud.HudManager
import quoi.utils.ui.hud.LegacyPlacement
import quoi.utils.ui.screens.UIScreen
import java.io.File

internal val configProfiles by lazy {
    val gameConfigDirectory = FabricLoader.getInstance().configDir.resolve("quoi!").toFile()
    ConfigProfiles(gameConfigDirectory, configPath) { message, error ->
        logger.warn(message, error)
    }
}

/**
 * modified OdinLegacy (BSD-3-Clause)
 * copyright (c) 2023-2025, odtheking
 * original: https://github.com/odtheking/OdinLegacy/blob/main/src/main/kotlin/me/odinmain/config/Config.kt
 *
 * This class handles loading and saving Modules and their settings.
 *
 * @author Stivais
 */
object Config : EventListener {

    private val gson = GsonBuilder().setPrettyPrinting().create()
    private var loaded = false
    private lateinit var defaults: Map<String, ModuleValues>

    init {
        once<GameEvent.Unload> { save() }
    }

    fun load() {
        loaded = false
        // a malformed config shouldn't crash the game
        @Suppress("TooGenericExceptionCaught")
        try {
            if (!::defaults.isInitialized) defaults = decode(snapshot())
            val file = configProfiles.active.moduleFile
            val values = readModules(file)
            backupOldLayout(file, values)
            applyModules(values)
            loaded = true
        } catch (e: Exception) {
            logger.error("Error loading module config", e)
        }
    }

    fun save() {
        if (!loaded) return
        // report any save failure instead of crashing the game
        @Suppress("TooGenericExceptionCaught")
        try {
            writeTo(configProfiles.active.moduleFile, snapshot())
        } catch (e: Exception) {
            println("Error saving config.\n${e.message}")
            logger.error("Error saving config.", e)
        }
    }

    internal fun createProfile(name: String): String {
        check(loaded) { "Module settings could not be loaded. Fix the config before creating a copy." }
        val created = configProfiles.create(name.removeSuffix(".json")) { writeTo(it, snapshot()) }
        // remove an unused copy if activation fails
        @Suppress("TooGenericExceptionCaught")
        try {
            return switchTo(created)
        } catch (error: Exception) {
            if (configProfiles.active.name != created) {
                runCatching { configProfiles.delete(configProfiles.get(created)) }
                    .onFailure { error.addSuppressed(it) }
            }
            throw error
        }
    }

    internal fun deleteProfile(name: String): String {
        val config = configProfiles.get(name.removeSuffix(".json"))
        if (config == configProfiles.active && config.name != ConfigProfiles.DEFAULT) switchTo(ConfigProfiles.DEFAULT)
        configProfiles.delete(config)
        return config.name
    }

    internal fun switchTo(name: String): String {
        val target = configProfiles.get(name)
        if (target == configProfiles.active) return target.name

        val next = readModules(target.moduleFile)
        backupOldLayout(target.moduleFile, next)
        if (mc.gui.screen() is UIScreen) mc.gui.setScreen(null)
        val changes = configProfiles.prepareReloads(target)
        val previous = snapshot()
        val previouslyLoaded = loaded
        if (previouslyLoaded) writeTo(configProfiles.active.moduleFile, previous)

        val applied = mutableListOf<ConfigChange>()
        loaded = false
        // restore the previous config if applying or saving the selection fails
        @Suppress("TooGenericExceptionCaught")
        try {
            for (change in changes) {
                applied += change
                change.apply()
            }
            applyModules(next, defaults)
            refreshRoutes()
            configProfiles.select(target)
            loaded = true
        } catch (error: Exception) {
            runCatching {
                applied.asReversed().forEach { it.rollback() }
                applyModules(decode(previous))
                refreshRoutes()
                loaded = previouslyLoaded
            }.onFailure { error.addSuppressed(it) }
            throw error
        }
        TriggerManager.reset()
        ClickGui.resetLayout()
        HudManager.reloadLayout()
        return target.name
    }

    /**
     * Older versions can't read the new HUD positions
     */
    private fun backupOldLayout(file: File, values: Map<String, ModuleValues>) {
        val outdated = values.values.any { module ->
            module.settings.values.any { it is JsonObject && LegacyPlacement.isLegacy(it) }
        }
        val backup = File(file.parentFile, "${file.nameWithoutExtension}.before-hud-update.json")
        if (!outdated || backup.exists()) return
        runCatching { file.copyTo(backup) }.onFailure { logger.warn("Could not back up ${file.name}", it) }
    }

    private fun refreshRoutes() {
        if (ClearExecutor.routing) ClearExecutor.cancel()
        AutoRoutesCommand.stopEditing()
        AutoRoutes.editMode = false
        AutoRoutes.currentChain = null
        AutoRoutes.updateCache(Dungeon.currentRoom.takeIf { AutoRoutes.enabled })
    }

    private fun readModules(file: File): Map<String, ModuleValues> {
        if (!file.exists() || (file.length() == 0L && file.isFile)) return emptyMap()
        val json = file.bufferedReader().use { JsonParser.parseReader(it) }
        require(json is JsonArray) { "Invalid module config in ${file.name}." }
        return decode(json)
    }

    private fun decode(json: JsonArray): Map<String, ModuleValues> = buildMap {
        for (entry in json) {
            val module = entry as? JsonObject ?: continue
            val name = (module.get("name") as? JsonPrimitive)?.takeIf { it.isString }?.asString ?: continue
            val enabled = (module.get("enabled") as? JsonPrimitive)?.asString?.lowercase()?.toBooleanStrictOrNull()
            val settings = when (val values = module["settings"]) {
                is JsonObject -> values.asMap()
                is JsonArray -> values.mapNotNull { (it as? JsonObject)?.entrySet()?.firstOrNull() }
                    .associate { it.key to it.value }
                else -> emptyMap()
            }
            put(name.lowercase(), ModuleValues(enabled, settings.mapKeys { (key, _) -> key.lowercase() }))
        }
    }

    internal fun applyModules(values: Map<String, ModuleValues>, fallback: Map<String, ModuleValues> = emptyMap()) {
        Setting.batch {
            for (module in ModuleManager.modules) {
                val name = module.jsonName.lowercase()
                // apply defaults first so partial settings don't carry over from the previous config
                for (settings in listOfNotNull(fallback[name]?.settings, values[name]?.settings)) {
                    for ((key, value) in settings) {
                        (module.getSettingByName(key) as? Saving)?.read(value)
                    }
                }
            }
        }
        for (module in ModuleManager.modules) {
            val name = module.jsonName.lowercase()
            val enabled = values[name]?.enabled ?: fallback[name]?.enabled ?: continue
            if (enabled != module.enabled) module.toggle()
        }
    }

    internal data class ModuleValues(val enabled: Boolean?, val settings: Map<String, JsonElement>)

    private fun snapshot() = JsonArray().apply {
        for (module in ModuleManager.modules) {
            add(
                JsonObject().apply {
                    addProperty("name", module.jsonName)
                    addProperty("enabled", module.enabled)
                    add(
                        "settings",
                        JsonObject().apply {
                            for (setting in module.settings) {
                                if (setting is Saving) add(setting.jsonName, setting.write())
                            }
                        }
                    )
                }
            )
        }
    }

    private fun writeTo(file: File, data: JsonArray) {
        file.parentFile?.mkdirs()
        writeConfigAtomically(file) { gson.toJson(data, it) }
    }
}
