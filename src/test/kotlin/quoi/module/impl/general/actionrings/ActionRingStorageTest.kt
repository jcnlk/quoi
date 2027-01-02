package quoi.module.impl.general.actionrings

import com.google.gson.reflect.TypeToken
import net.minecraft.world.phys.Vec3
import org.junit.jupiter.api.Test
import quoi.config.ConfigSystem
import quoi.config.typeName
import quoi.module.impl.general.actionrings.rings.AlignRing
import quoi.module.impl.general.actionrings.rings.CommandRing
import quoi.module.impl.general.actionrings.rings.StopRing
import quoi.module.impl.general.actionrings.rings.SwapRing
import quoi.module.impl.general.actionrings.rings.WalkRing
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ActionRingStorageTest {
    private val type = object : TypeToken<MutableMap<String, MutableList<ActionRing>>>() {}.type

    private fun arg(text: String) = RingArgs.Arg(text.substringBefore(':'), text.substringAfter(':', ""))

    @Test
    fun `every ring type survives a save and load`() {
        val rings = RingRegistry.entries.map { (_, factory) ->
            factory().apply {
                moveTo(Vec3(1.5, 64.0, -2.5))
                radius = 1.25f
                delay = 3
            }
        }
        val json = ConfigSystem.gson.toJson(
            mutableMapOf("singleplayer:test:minecraft:overworld" to rings.toMutableList()),
            type
        )
        val loaded: Map<String, List<ActionRing>> = ConfigSystem.gson.fromJson(json, type)
        val back = loaded.getValue("singleplayer:test:minecraft:overworld")

        assertEquals(RingRegistry.types, back.map { it.typeName })
        back.forEach {
            assertEquals(Vec3(1.5, 64.0, -2.5), it.pos)
            assertEquals(1.25f, it.radius)
            assertEquals(3, it.delay)
            assertFalse(it.triggered)
            assertFalse("triggered" in json || "box" in json || "args" in json)
        }
    }

    @Test
    fun `rings saved by older versions still load`() {
        val json = """{"w":[{"type":"jump","pos":{"x":1.5,"y":64.0,"z":2.5},"chain":{"name":"route","index":2},""" +
            """"args":[{"key":"wait","suggestions":["1"],"flag":false}]}]}"""
        val loaded: Map<String, List<ActionRing>> = ConfigSystem.gson.fromJson(json, type)
        assertEquals("jump", loaded.getValue("w").single().typeName)
    }

    @Test
    fun `type specific fields are stored`() {
        val walk = WalkRing().apply {
            applyArg(arg("yaw:90"))
            applyArg(arg("sprint:false"))
            applyArg(arg("ticks:40"))
        }
        val command = CommandRing().apply { applyArg(RingArgs.Arg("cmd", "/warp hub")) }
        val align = AlignRing().apply {
            applyArg(arg("x:10.25"))
            applyArg(arg("look"))
        }

        val copies = listOf(walk, command, align).map { RingRegistry.copy(it) }
        assertIs<WalkRing>(copies[0]).let {
            assertEquals(90f, it.yaw)
            assertFalse(it.sprint)
            assertEquals(40, it.ticks)
        }
        assertEquals("warp hub", assertIs<CommandRing>(copies[1]).command)
        assertIs<AlignRing>(copies[2]).let {
            assertEquals(10.25, it.x)
            assertNull(it.z)
            assertTrue(it.look)
        }
    }

    @Test
    fun `shown argument values parse back to the same value`() {
        RingRegistry.entries.forEach { (type, factory) ->
            val ring = factory()
            ring.applyArg(arg("radius:1.25"))
            if (ring is SwapRing) ring.applyArg(arg("slot:3"))
            if (ring is CommandRing) ring.applyArg(arg("cmd:warp hub"))
            (ActionRing.COMMON_ARGS + ring.args).forEach { key ->
                val shown = assertNotNull(ring.argValue(key), "$type $key has no value")
                assertNull(ring.applyArg(RingArgs.Arg(key, shown)), "$type $key:$shown")
                assertEquals(shown, ring.argValue(key), "$type $key")
            }
        }
    }

    @Test
    fun `align target can be reset to the ring centre`() {
        val align = AlignRing().apply { moveTo(Vec3(4.5, 0.0, 7.5)) }
        assertNull(align.applyArg(arg("x:3.2")))
        assertEquals(3.2, align.targetX)
        assertNull(align.applyArg(RingArgs.Arg("x", "")))
        assertEquals(4.5, align.targetX)
    }

    @Test
    fun `position can be edited per axis`() {
        val ring = StopRing().apply { moveTo(Vec3(10.5, 64.0, 20.5)) }
        // caches the old bounds
        assertFalse(ring.contains(Vec3(-3.0, 64.0, 21.0)))

        assertNull(ring.applyArg(arg("pos_x:-3")))
        assertNull(ring.applyArg(arg("pos_z:21")))
        assertNotNull(ring.applyArg(arg("pos_y:")))
        assertNotNull(ring.applyArg(arg("pos_y:abc")))
        assertEquals(Vec3(-3.0, 64.0, 21.0), ring.pos)
        assertTrue(ring.contains(Vec3(-3.0, 64.0, 21.0)))
    }

    @Test
    fun `arguments are validated`() {
        val stop = StopRing()
        assertNull(stop.applyArg(arg("hold:5")))
        assertNull(stop.applyArg(arg("brake:false")))
        assertNotNull(stop.applyArg(arg("hold:-1")))
        assertNotNull(stop.applyArg(arg("radius:0")))
        assertNotNull(stop.applyArg(arg("speed:3")))
        assertEquals(5, stop.hold)
        assertFalse(stop.brake)
        assertNotNull(CommandRing().validate())
        assertNotNull(SwapRing().validate())
        assertNull(SwapRing().apply { applyArg(arg("slot:2")) }.validate())
    }

    @Test
    fun `ring bounds follow position, radius and height`() {
        val ring = StopRing().apply { moveTo(Vec3(0.5, 10.0, 0.5)) }
        assertTrue(ring.contains(Vec3(0.9, 10.05, 0.1)))
        assertFalse(ring.contains(Vec3(1.1, 10.0, 0.5)))
        assertFalse(ring.contains(Vec3(0.5, 10.2, 0.5)))

        ring.applyArg(arg("height:2"))
        assertTrue(ring.contains(Vec3(0.5, 11.5, 0.5)))

        // passing through between two ticks still counts as entering
        assertTrue(ring.entered(Vec3(-1.0, 10.05, 0.5), Vec3(2.0, 10.05, 0.5)))
        assertFalse(ring.entered(Vec3(-50.0, 10.05, 0.5), Vec3(50.0, 10.05, 0.5)))
        assertFalse(ring.entered(null, Vec3(2.0, 10.05, 0.5)))
    }
}
