package quoi.module.settings.group

import quoi.api.skyblock.location.Area
import quoi.api.skyblock.location.Location
import quoi.module.Feature
import quoi.module.Module
import quoi.module.impl.render.clickgui.ClickGui
import quoi.module.settings.Setting
import quoi.module.settings.Setting.Companion.json
import quoi.module.settings.UIComponent
import quoi.module.settings.UIComponent.Companion.childOf
import quoi.module.settings.impl.KeybindComponent
import quoi.module.settings.impl.TextComponent
import kotlin.reflect.KProperty0

/**
 * A [SettingGroup] acts as a logical and visual container for related settings
 * rendering them as a collapsible dropdown within the [ClickGui].
 *
 * It's purely organisational and for categorising settings.
 *
 * @param parent The [Feature] that owns this group. Must be [Module] or [SettingGroup]
 * @param component The [UIComponent] that serves as the header and UI parent for this group.
 * @param area Optional [Area] condition for this group to run, on top of its parent's.
 * @param subarea Optional [Location.subarea] string condition for this group to run, on top of its parent's.
 */
open class SettingGroup(parent: Feature, val component: UIComponent<*>, area: Area? = null, subarea: String? = null) :
    Feature(parent, area, subarea) {

    /**
     * Creates a [SettingGroup] with a [TextComponent] as the header
     */
    constructor(
        parent: Feature,
        name: String,
        desc: String = "",
        area: Area? = null,
        subarea: String? = null
    ) : this(parent, TextComponent(name, desc), area, subarea)

    val module: Module = (parent as? Module)
        ?: (parent as? SettingGroup)?.module
        ?: error("parent must be a module or a settinggroup. got ${parent::class.simpleName}")

    override var enabled: Boolean = true

    private val settings: ArrayList<Setting<*>> = ArrayList()

    init {
        component.apply {
            module.register(this)
            asParent()

            val parent = this@SettingGroup.parent

            if (parent is SettingGroup) {
                json("${parent.component.jsonName}.$name")
                childOf(parent.component)
            }
        }
    }

    override val hudModule: Module
        get() = module

    override fun toString() = "$parent > ${component.name}"

    override fun <K : Setting<T>, T> register(setting: K): K {
        if (setting.jsonName == setting.name) {
            setting.json("${component.jsonName}.${setting.name}")
        }

        if (setting is KeybindComponent) setting.owner = this
        settings.add(setting)
        module.register(setting)

        if (setting is UIComponent<*> && setting.parent == null) {
            setting.childOf(component)
        }

        return setting
    }

    companion object {
        fun <T : SettingGroup> T.hide() = apply {
            component.hide()
        }

        fun <T : SettingGroup> T.json(name: String) = apply {
            val old = component.jsonName
            if (old == name) return@apply

            component.json(name)

            settings.forEach { setting ->
                if (setting.jsonName.startsWith("$old.")) {
                    val s = setting.jsonName.substring(old.length + 1)
                    setting.json("$name.$s")
                }
            }
        }

        fun <T : SettingGroup> T.childOf(
            parent: UIComponent<*>?,
            condition: () -> Boolean = { (parent?.value as? Boolean) ?: true }
        ) = apply {
            component.childOf(parent, condition)
        }

        fun <T : SettingGroup> T.childOf(parent: KProperty0<*>?) = apply {
            component.childOf(parent)
        }

        fun <T : SettingGroup, P> T.childOf(parent: KProperty0<P>?, condition: (P) -> Boolean) = apply {
            component.childOf(parent, condition)
        }

        @JvmName("childOfBooleanGroup")
        fun <T : SettingGroup> T.childOf(parent: KProperty0<Boolean>) = apply {
            component.childOf(parent)
        }
    }
}
