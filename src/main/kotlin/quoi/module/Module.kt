package quoi.module

import com.google.gson.JsonObject
import quoi.api.commands.QuoiCommand
import quoi.api.events.core.AreaBoundListener
import quoi.api.events.core.removeAsyncScope
import quoi.api.input.Keybinds
import quoi.api.skyblock.location.Area
import quoi.api.skyblock.location.Island
import quoi.api.skyblock.location.Location
import quoi.module.settings.Saving
import quoi.module.settings.Setting
import quoi.module.settings.SettingsDSL
import quoi.module.settings.impl.Keybinding
import quoi.module.settings.impl.PresetComponent
import quoi.utils.Shortcuts
import quoi.utils.ui.hud.HudDSL
import quoi.utils.ui.notifications.Notifications

/**
 * @param area where the module handles events. defaults to [Island.Skyblock],
 * pass `null` for modules that must also run outside skyblock
 * @param jsonName key in the config file. keep the old name here when renaming a module
 */
abstract class Module(
    val name: String,
    override val area: Area? = Island.Skyblock,
    override val subarea: String? = null,
    val key: Int = Keybinds.KEY_NONE,
    @Transient val desc: String = "",
    toggled: Boolean = false,
    val tag: Tag = Tag.NONE,
    val jsonName: String = name
) : SettingsDSL(),
    HudDSL,
    Shortcuts,
    AreaBoundListener {

    override val running: Boolean
        get() = enabled

    inline val active: Boolean
        get() = running && inEnvironment()

    // subarea rarely changes but gets checked for every event, so cache the match per subarea string
    @Transient
    private var lastSubarea: String? = null

    @Transient
    private var subareaMatches: Boolean = false

    override fun inSubarea(): Boolean {
        val wanted = subarea ?: return true
        val current = Location.subarea
        if (current !== lastSubarea) {
            subareaMatches = current?.contains(wanted, true) == true
            lastSubarea = current
        }
        return subareaMatches
    }

    @Transient
    val category: Category = getCategory(this::class.java) ?: Category.RENDER

    val keybinding: Keybinding = Keybinding(key).apply { onPress = ::onKeybind } // todo on press/release/hold

    var enabled: Boolean = toggled
        private set

    protected inline val command get() = QuoiCommand.command

    val settings: ArrayList<Setting<*>> = ArrayList()

    open fun onEnable() {}

    open fun onDisable() {}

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
        if (enabled) onEnable()
        else {
            removeAsyncScope()
            onDisable()
        }
    }

    fun addSettings(vararg setArray: Setting<*>) {
        setArray.forEach {
            settings.add(it)
        }
    }

    override fun <K : Setting<T>, T> register(setting: K): K {
        addSettings(setting)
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
