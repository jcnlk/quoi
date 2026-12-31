package quoi.module.impl.general.actionrings

import com.google.gson.reflect.TypeToken
import org.junit.jupiter.api.Test
import quoi.api.skyblock.dungeon.enums.Floor
import quoi.config.ConfigSystem
import quoi.config.typeName
import quoi.module.impl.general.actionrings.rings.JumpRing
import quoi.module.impl.general.actionrings.rings.StopRing
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

class RingConfigsTest {
    private val type = object : TypeToken<MutableMap<String, RingConfigs>>() {}.type

    private fun load(json: String): Map<String, RingConfigs> = ConfigSystem.gson.fromJson(json, type)

    @Test
    fun `configs and the active one survive a save and load`() {
        val configs = RingConfigs()
        configs.active.rings.add(JumpRing())
        configs.create().rings.add(StopRing())
        assertNull(configs.rename(configs.active, " Mining "))

        val back = load(ConfigSystem.gson.toJson(mapOf("w" to configs), type)).getValue("w")
        assertEquals(listOf("Default", "Mining"), back.configs.map { it.name })
        assertEquals(listOf("jump", "stop"), back.configs.map { it.rings.single().typeName })
        assertSame(back.configs[1], back.active)
    }

    @Test
    fun `rings saved before there were configs become the default config`() {
        val json = """{"w":[{"type":"jump","pos":{"x":1.5,"y":64.0,"z":2.5}}],"empty":[]}"""
        val back = load(json)
        assertEquals("Default", back.getValue("w").active.name)
        assertEquals("jump", back.getValue("w").active.rings.single().typeName)
        assertEquals(0, back.getValue("empty").active.rings.size)
    }

    @Test
    fun `an unknown active config falls back to the first`() {
        val back = load("""{"w":{"active":"gone","configs":[{"name":"One","rings":[]}]}}""")
        assertEquals("One", back.getValue("w").active.name)
    }

    @Test
    fun `names stay unique`() {
        val configs = RingConfigs()
        val second = configs.create()
        assertNotNull(configs.rename(second, "default"))
        assertNotNull(configs.rename(second, "  "))
        assertNull(configs.rename(second, "config 2"))
        assertEquals("Config 3", configs.create().name)

        configs.add(0, RingConfig("Default"))
        assertEquals("Config 4", configs.configs.first().name)
        assertEquals("Config 3", configs.active.name)
    }

    @Test
    fun `master mode floors share the world of the normal floor`() {
        (Floor.entries - Floor.E).forEach {
            assertEquals("skyblock:dungeon:f${it.floorNumber}", WorldKey.dungeon(it))
            assertEquals("Floor ${it.floorNumber}", WorldKey.floorName(it))
        }
        assertEquals("skyblock:dungeon:e", WorldKey.dungeon(Floor.E))
        assertEquals("Entrance", WorldKey.floorName(Floor.E))
    }

    @Test
    fun `old master mode rings are kept as an inactive config`() {
        val jump = """[{"type":"jump","pos":{"x":1.5,"y":64.0,"z":2.5}}]"""
        val stop = """[{"type":"stop","pos":{"x":1.5,"y":64.0,"z":2.5}}]"""
        val worlds = load(
            """{"skyblock:dungeon:f7":$jump,"skyblock:dungeon:m7":$stop,"skyblock:dungeon:m6":$stop,
            "skyblock:dungeon:f5":$jump,"skyblock:dungeon:m5":[],"skyblock:hub":$jump}"""
        ).toMutableMap()
        worlds.keys.toList().forEach(worlds::mergeMasterMode)
        worlds.mergeMasterMode("skyblock:dungeon:f6")

        assertEquals(
            setOf("skyblock:dungeon:f7", "skyblock:dungeon:f6", "skyblock:dungeon:f5", "skyblock:hub"),
            worlds.keys
        )
        val f7 = worlds.getValue("skyblock:dungeon:f7")
        assertEquals(listOf("Default", "Master Mode"), f7.configs.map { it.name })
        assertEquals(listOf("jump", "stop"), f7.configs.map { it.rings.single().typeName })
        assertSame(f7.configs[0], f7.active)
        // nothing to merge with, so the master mode rings stay active
        assertEquals("stop", worlds.getValue("skyblock:dungeon:f6").active.rings.single().typeName)
        assertEquals(1, worlds.getValue("skyblock:dungeon:f5").configs.size)
    }
}
