package quoi.config

import com.google.gson.JsonPrimitive
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import quoi.config.Config.ModuleValues
import quoi.module.Module
import quoi.module.ModuleManager
import quoi.module.settings.group.ToggleableGroup
import kotlin.test.assertEquals

class ConfigGroupTest {
    private object TestModule : Module("Config group test") {
        val calls = mutableListOf<String>()
        val group = object : ToggleableGroup(this@TestModule, "Group") {
            override fun onEnable() {
                calls += "enable"
            }

            override fun onDisable() {
                calls += "disable"
            }
        }
    }

    private val defaults = profile(false)

    private fun profile(group: Boolean) =
        mapOf("config group test" to ModuleValues(true, mapOf("group" to JsonPrimitive(group))))

    @BeforeEach
    fun addModule() {
        ModuleManager.modules += TestModule
    }

    @AfterEach
    fun removeModule() {
        ModuleManager.modules -= TestModule
        if (TestModule.enabled) TestModule.toggle()
        TestModule.group.enabled = false
        TestModule.calls.clear()
    }

    @Test
    fun `switching profiles starts and stops groups`() {
        Config.applyModules(profile(true), defaults)
        assertEquals(listOf("enable"), TestModule.calls)

        Config.applyModules(emptyMap(), defaults)
        assertEquals(listOf("enable", "disable"), TestModule.calls)
    }

    @Test
    fun `a group that is on in both profiles is not restarted by the defaults`() {
        Config.applyModules(profile(true), defaults)
        Config.applyModules(profile(true), defaults)

        assertEquals(listOf("enable"), TestModule.calls)
    }
}
