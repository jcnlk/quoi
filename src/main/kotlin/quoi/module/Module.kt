package quoi.module

import com.google.gson.JsonObject
import quoi.api.commands.QuoiCommand
import quoi.api.input.Keybinds
import quoi.api.skyblock.location.Area
import quoi.api.skyblock.location.Island
import quoi.module.settings.Saving
import quoi.module.settings.Setting
import quoi.module.settings.impl.KeybindComponent
import quoi.module.settings.impl.Keybinding
import quoi.module.settings.impl.PresetComponent
import quoi.utils.ui.notifications.Notifications

/**
 * @param area where the module runs. defaults to [Island.Skyblock],
 * pass `null` for modules that must also run outside skyblock
 * @param jsonName key in the config file. keep the old name here when renaming a module
 */
abstract class Module(
    val name: String,
    area: Area? = Island.Skyblock,
    subarea: String? = null,
    val key: Int = Keybinds.KEY_NONE,
    @Transient val desc: String = "",
    toggled: Boolean = false,
    val tag: Tag = Tag.NONE,
    val jsonName: String = name
) : Feature(null, area, subarea) {

    inline val active: Boolean
        get() = running

    @Transient
    val category: Category = getCategory(this::class.java) ?: Category.RENDER

    val keybinding: Keybinding = Keybinding(key).apply { onPress = ::onKeybind } // todo on press/release/hold

    override var enabled: Boolean = toggled

    protected inline val command get() = QuoiCommand.command

    val settings: ArrayList<Setting<*>> = ArrayList()

    open fun onKeybind() {
        if (mc.gui.screen() != null) return
        toggle()
        toggleMessage()
    }

    fun toggleMessage() {
        if (enabled) Notifications.success(name, "Enabled", duration = 2000L)
        else Notifications.error(name, "Disabled", duration = 2000L)
    }

    fun toggle() {
        enabled = !enabled
        update()
    }

    fun addSettings(vararg setArray: Setting<*>) {
        setArray.forEach {
            settings.add(it)
        }
    }

    override fun <K : Setting<T>, T> register(setting: K): K {
        addSettings(setting)
        if (setting is KeybindComponent && setting.owner == null) setting.owner = this
        return setting
    }

    fun getSettingByName(name: String?): Setting<*>? = settings.firstOrNull { it.jsonName.equals(name, true) }

    /**
     * Presets of this module's settings backed by [store]. See [PresetComponent].
     */
    protected fun presets(name: String, store: MutableMap<String, JsonObject>, desc: String = "", maxLength: Int = 32) =
        PresetComponent(
            name,
            store,
            desc,
            maxLength,
            capture = {
                JsonObject().apply {
                    settings.forEach { if (it is Saving) add(it.jsonName, it.write()) }
                }
            },
            apply = { preset ->
                Setting.batch {
                    preset.entrySet().forEach { (settingName, value) ->
                        (getSettingByName(settingName) as? Saving)?.read(value)
                    }
                }
            },
        )

    override fun toString() = name

    enum class Tag(val desc: String = "") {
        NONE,
        LEGACY("A rewrite is currently planned. This module is no longer updated."),
        BETA("This feature is in beta. Issues may occur; no need to report bugs.")
    }

    private companion object {
        private fun getCategory(clazz: Class<out Module>): Category? =
            Category.entries.find { clazz.`package`.name.contains(it.name, true) }
    }
}
