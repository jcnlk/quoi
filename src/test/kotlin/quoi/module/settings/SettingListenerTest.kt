package quoi.module.settings

import com.google.gson.JsonArray
import com.google.gson.JsonPrimitive
import org.junit.jupiter.api.Test
import quoi.module.Module
import quoi.module.settings.group.ToggleableGroup
import quoi.module.settings.impl.MultiSelectComponent
import quoi.module.settings.impl.OrderComponent
import quoi.module.settings.impl.SelectorComponent
import quoi.module.settings.impl.SliderComponent
import quoi.module.settings.impl.StringListComponent
import quoi.module.settings.impl.SwitchComponent
import kotlin.test.assertEquals

class SettingListenerTest {
    private object TestModule : Module("Setting listener test")

    private class TestGroup : ToggleableGroup(TestModule, "Group") {
        val calls = mutableListOf<String>()

        override fun onEnable() {
            calls += "enable"
        }

        override fun onDisable() {
            calls += "disable"
        }
    }

    @Test
    fun `every listener hears real changes from code and config`() {
        val setting = SwitchComponent("Switch")
        val first = mutableListOf<Boolean>()
        val second = mutableListOf<Boolean>()
        setting.onValueChanged { first += it }
        setting.onValueChanged { second += it }

        setting.value = true
        setting.value = true
        setting.read(JsonPrimitive(false))
        setting.reset()

        assertEquals(listOf(true, false), first)
        assertEquals(first, second)
    }

    @Test
    fun `settings that are their own value notify about their contents`() {
        val selector = SelectorComponent("Selector", "a", listOf("a", "b"))
        val multiSelect = MultiSelectComponent("Multi", setOf("a"), listOf("a", "b"))
        val order = OrderComponent("Order", listOf("a", "b"))
        val list = StringListComponent("List", mutableListOf<String>(), defaults = listOf("a", "b"))
        val slider = SliderComponent("Slider", 1, 0, 10)
        val calls = mutableListOf<String>()
        listOf<Setting<*>>(selector, multiSelect, order, list, slider).forEach { setting ->
            setting.onValueChanged { calls += setting.name }
        }

        selector.selected = "b"
        multiSelect.read(JsonArray().apply { add("b") })
        order.move(0, 1)
        list.addDefaults()
        slider.set(4)
        assertEquals(listOf("Selector", "Multi", "Order", "List", "Slider"), calls)

        calls.clear()
        selector.selected = "b"
        multiSelect.read(JsonArray().apply { add("b") })
        order.move(0, 0)
        list.add("a")
        slider.set(4.2)
        assertEquals(emptyList(), calls)
    }

    @Test
    fun `a batch only reports the final value`() {
        val changed = SwitchComponent("Changed")
        val unchanged = SwitchComponent("Unchanged", true)
        val calls = mutableListOf<String>()
        changed.onValueChanged { calls += "changed $it" }
        unchanged.onValueChanged { calls += "unchanged $it" }

        Setting.batch {
            unchanged.value = false
            Setting.batch { changed.value = true }
            unchanged.value = true
            assertEquals(emptyList(), calls)
        }

        assertEquals(listOf("changed true"), calls)
    }

    @Test
    fun `a failing listener does not stop the others`() {
        val setting = SwitchComponent("Switch")
        var called = false
        setting.onValueChanged { error("expected") }
        setting.onValueChanged { called = true }

        setting.value = true

        assertEquals(true, called)
    }

    @Test
    fun `loading a value starts and stops a group`() {
        val group = TestGroup()
        val switch = group.component as SwitchComponent
        TestModule.toggle()

        switch.read(JsonPrimitive(true))
        switch.read(JsonPrimitive(true))
        switch.read(JsonPrimitive(false))
        TestModule.toggle()

        assertEquals(listOf("enable", "disable"), group.calls)
    }
}
