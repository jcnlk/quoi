package quoi.module.settings.group

import quoi.api.skyblock.location.Area
import quoi.api.skyblock.location.Location
import quoi.module.Feature
import quoi.module.Module
import quoi.module.settings.impl.SwitchComponent

/**
 * Unlike a [SettingGroup], a [ToggleableGroup] has a state that can be toggled on and off
 * controlled by [SwitchComponent]. It only runs while the state and its parent are on,
 * [onEnable] and [onDisable] are called when that changes.
 *
 * ### Example
 * ```kotlin
 *
 * class Test : Module("Test", area = Island.Hub) {
 *     val testGroup = TestGroup(this)
 *
 *     init {
 *         println(testGroup.text)
 *     }
 * }
 *
 * class TestGroup(module: Module) : ToggleableGroup(module, "Test group", subarea = "carnival") { // class makes it reusable
 *     val text by text("text")
 *     val test by switch("test") // saves as "Test group.test" in the config
 *
 *     init {
 *         on<TickEvent.Start> {
 *             println("if you see this the group is enabled, area is Island.Hub and subarea is \"carnival\"")
 *             if (test) println("   this is a test2")
 *         }
 *     }
 * }
 * ```
 * @param parent The [Module] or [SettingGroup] that owns this group
 * @param name The switch display name
 * @param default Initial enabled/disabled state of the switch
 * @param desc Description for the switch.
 * @param area Optional [Area] condition for this group to run, on top of its parent's.
 * @param subarea Optional [Location.subarea] string condition for this group to run, on top of its parent's.
 */
abstract class ToggleableGroup(
    parent: Feature,
    name: String,
    default: Boolean = false,
    desc: String = "",
    area: Area? = null,
    subarea: String? = null
) : SettingGroup(parent, SwitchComponent(name, default, desc), area, subarea) {

    private val switch = (component as SwitchComponent).onValueChanged { update() }

    override var enabled: Boolean
        get() = switch.value
        public set(value) {
            switch.value = value
        }
}
