package quoi.config

import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import net.minecraft.world.phys.Vec3
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import quoi.api.skyblock.SkyblockPlayer.InvincibilityType
import quoi.api.skyblock.dungeon.terminals.TerminalType
import quoi.module.impl.dungeon.autoroutes.RouteNode
import quoi.module.impl.dungeon.autoroutes.RouteRegistry
import quoi.module.impl.dungeon.autoroutes.awaits.SecretAwait
import quoi.module.impl.dungeon.autoroutes.nodes.RotateNode
import quoi.module.impl.general.actionrings.RingRegistry
import quoi.module.impl.misc.customtriggers.TriggerRule
import quoi.module.impl.misc.customtriggers.actions.DelayAction
import quoi.module.impl.misc.customtriggers.actions.TriggerAction
import quoi.module.impl.misc.customtriggers.conditions.HealthCondition
import quoi.module.impl.misc.customtriggers.conditions.TriggerCondition
import quoi.module.impl.misc.customtriggers.triggers.ChatTrigger
import quoi.module.impl.misc.customtriggers.triggers.DungeonSecretTrigger
import quoi.module.impl.misc.customtriggers.triggers.InvincibilityTrigger
import quoi.module.impl.misc.customtriggers.triggers.TerminalTrigger
import quoi.module.impl.misc.customtriggers.triggers.Trigger
import java.io.File
import java.lang.reflect.Modifier
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertIs

class TypeNameAdapterTest {
    private val gson = ConfigSystem.gson
    private val routes = object : TypeToken<Map<String, List<RouteNode>>>() {}.type

    @Test
    fun `saved routes load with their type and awaits`() {
        val json = """{"Altar":[{"type":"rotate","yaw":90.0,"pitch":10.0,"relative":{"x":1.5,"y":70.0,"z":2.5},""" +
            """"awaits":[{"type":"secret","amount":3}],"chain":{"name":"a","index":1}}]}"""
        val node = gson.fromJson<Map<String, List<RouteNode>>>(json, routes).getValue("Altar").single()

        assertIs<RotateNode>(node)
        assertEquals(90f, node.yaw)
        assertEquals(Vec3(1.5, 70.0, 2.5), node.relative)
        assertEquals("a", node.chain?.name)
        assertEquals(3, assertIs<SecretAwait>(node.awaits!!.single()).amount)
    }

    @Test
    fun `every route type survives a save and load`() {
        val nodes = RouteRegistry.nodeEntries.map { (_, create) ->
            create().apply { awaits = mutableListOf(SecretAwait(2)) }
        }
        val json = gson.toJson(mapOf("Altar" to nodes), routes)
        val loaded = gson.fromJson<Map<String, List<RouteNode>>>(json, routes).getValue("Altar")

        assertEquals(RouteRegistry.nodeTypes, loaded.map { it.typeName })
        assertEquals(nodes.map { it::class }, loaded.map { it::class })
        loaded.forEach { assertEquals(2, assertIs<SecretAwait>(it.awaits!!.single()).amount) }
    }

    @Test
    fun `a saved file keeps the types`(@TempDir directory: File) {
        val file = File(directory, "route_nodes.json")
        ConfigSystem.save(file, mutableMapOf("Altar" to mutableListOf<RouteNode>(RotateNode()))).getOrThrow()

        val loaded = ConfigSystem.load<Map<String, List<RouteNode>>>(file) { error("Could not load the saved file") }
        assertIs<RotateNode>(loaded.getValue("Altar").single())
    }

    @Test
    fun `saved triggers load with every part`() {
        val json = """{"id":"1","name":"a","enabled":true,"trigger":{"matcher":{"pattern":"hi","mode":"CONTAINS"},""" +
            """"type":"chat_received"},"cooldownSeconds":0.0,"conditions":[{"comparison":"ABOVE","percent":20,""" +
            """"expected":false,"type":"health"}],"actions":[{"ticks":5,"server":true,"type":"delay"}]}"""
        val rule = gson.fromJson(json, TriggerRule::class.java)

        assertEquals("hi", assertIs<ChatTrigger>(rule.trigger).matcher.pattern)
        val condition = assertIs<HealthCondition>(rule.conditions.single())
        assertEquals(20 to false, condition.percent to condition.expected)
        assertEquals(5 to true, assertIs<DelayAction>(rule.actions.single()).let { it.ticks to it.server })
    }

    @Test
    fun `every trigger part survives a save and load`() {
        val rules = typedEntries<Trigger>().map { (name, create) ->
            TriggerRule(name).apply { trigger = create() }
        }
        val parts = TriggerRule(
            name = "parts",
            conditions = typedEntries<TriggerCondition>().map { it.second() }.toMutableList(),
            actions = typedEntries<TriggerAction>().map { it.second() }.toMutableList()
        )
        fun TriggerRule.types() = (listOf(trigger) + conditions + actions).map { it.typeName }

        for (rule in rules + parts) {
            assertEquals(rule.types(), gson.fromJson(gson.toJson(rule), TriggerRule::class.java).types())
        }
    }

    @Test
    fun `no stored part has a field that replaces its type`() {
        val parts = (
            typedEntries<Trigger>() + typedEntries<TriggerCondition>() + typedEntries<TriggerAction>() +
                RouteRegistry.nodeEntries + RingRegistry.entries
            ).map { it.second() }

        // null isn't written, so a default value would hide it
        val stored = parts.flatMap { part -> part.javaClass.declaredFields.map { part.typeName to it } }
            .filterNot { (_, field) -> Modifier.isStatic(field.modifiers) || Modifier.isTransient(field.modifiers) }
            .map { (type, field) -> type to (field.getAnnotation(SerializedName::class.java)?.value ?: field.name) }

        assertEquals(emptyList(), stored.filter { it.second == "type" })
    }

    @Test
    fun `a trigger keeps its filter`() {
        fun reload(trigger: Trigger) = gson.fromJson(
            gson.toJson(
                TriggerRule("a").apply {
                    this.trigger = trigger
                }
            ),
            TriggerRule::class.java
        ).trigger

        assertEquals(
            TerminalType.MELODY,
            assertIs<TerminalTrigger>(reload(TerminalTrigger(type = TerminalType.MELODY))).type
        )
        val secret = reload(DungeonSecretTrigger(DungeonSecretTrigger.SecretType.BAT))
        assertEquals(DungeonSecretTrigger.SecretType.BAT, assertIs<DungeonSecretTrigger>(secret).type)
        val proc = reload(InvincibilityTrigger(InvincibilityType.PHOENIX))
        assertEquals(InvincibilityType.PHOENIX, assertIs<InvincibilityTrigger>(proc).type)
    }

    @Test
    fun `an unknown type is rejected`() {
        assertFails { gson.fromJson("""{"Altar":[{"type":"nope"}]}""", routes) }
        assertFails { gson.fromJson("""{"Altar":[{"yaw":1.0}]}""", routes) }
    }
}
