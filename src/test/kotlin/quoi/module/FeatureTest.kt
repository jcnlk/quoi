package quoi.module

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import quoi.api.events.AreaEvent
import quoi.api.events.DungeonEvent
import quoi.api.events.TickEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.Event
import quoi.api.events.core.EventListener
import quoi.api.events.core.EventManager
import quoi.api.events.core.Priority
import quoi.api.events.core.await
import quoi.api.events.core.every
import quoi.api.events.core.on
import quoi.api.events.core.once
import quoi.api.events.core.until
import quoi.api.skyblock.dungeon.odonscanning.tiles.OdonRoom
import quoi.api.skyblock.location.Area
import quoi.module.settings.group.SettingGroup
import quoi.module.settings.group.ToggleableGroup
import quoi.module.settings.impl.KeybindComponent
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class FeatureTest {
    private class TestEvent : Event()

    private class TestArea(var inside: Boolean = false) : Area {
        override fun inArea() = inside

        fun move(inside: Boolean) {
            this.inside = inside
            AreaEvent.Update().post()
        }
    }

    private val calls = mutableListOf<String>()
    private val rooms = mutableListOf<OdonRoom?>()
    private val outer = TestArea()
    private val inner = TestArea(inside = true)

    private inner class TestModule(area: Area?) : Module("Feature test", area) {
        val section = SettingGroup(this, "Section")
        val group = TestGroup(section)
        var failing = false

        init {
            on<TestEvent> { calls += "module" }
            on<WorldEvent.Change> { calls += "module change" }
            on<DungeonEvent.Room.Enter> { rooms += room }
        }

        override fun onEnable() {
            calls += "module on"
            if (failing) error("broken")
        }

        override fun onDisable() {
            calls += "module off"
        }
    }

    private inner class TestGroup(parent: Feature) : ToggleableGroup(parent, "Group", default = true, area = inner) {
        init {
            on<TestEvent> { calls += "group" }
        }

        override fun onEnable() {
            calls += "group on"
        }

        override fun onDisable() {
            calls += "group off"
        }
    }

    private val module = TestModule(outer)
    private val group = module.group

    @BeforeEach
    fun add() {
        ModuleManager.modules += module
    }

    @AfterEach
    fun remove() {
        if (module.enabled) module.toggle()
        ModuleManager.modules -= module
        assertEquals(0, handlers<TestEvent>())
    }

    private inline fun <reified T : Event> handlers(): Int =
        EventManager.getRegistry<T>(T::class.java).dispatchSnapshot.count { it.listener is Feature }

    private fun callsOf(block: () -> Unit): List<String> {
        calls.clear()
        block()
        return calls.toList()
    }

    private fun start() {
        outer.inside = true
        module.toggle()
    }

    private fun Feature.launchForever(): Job = asyncScope.launch(Dispatchers.Unconfined) { awaitCancellation() }

    @Test
    fun `handlers are only registered while switched on and in the area`() {
        assertEquals(0, handlers<TestEvent>())

        module.toggle()
        assertFalse(module.running)
        assertEquals(0, handlers<TestEvent>())

        outer.move(inside = true)
        assertTrue(module.running)
        assertEquals(2, handlers<TestEvent>())
        assertEquals(listOf("group", "module"), callsOf { TestEvent().post() })

        outer.move(inside = false)
        assertTrue(module.enabled)
        assertFalse(module.running)
        assertEquals(0, handlers<TestEvent>())

        outer.move(inside = true)
        module.toggle()
        assertEquals(0, handlers<TestEvent>())
        assertEquals(0, handlers<DungeonEvent.Room.Enter>())
    }

    @Test
    fun `the switch reaches groups, the area does not count as one`() {
        assertEquals(listOf("module on", "group on"), callsOf { start() })
        assertEquals(emptyList(), callsOf { outer.move(inside = false) })
        assertEquals(emptyList(), callsOf { outer.move(inside = true) })
        assertEquals(listOf("group off", "module off"), callsOf { module.toggle() })
    }

    @Test
    fun `a group that is switched off stays off with its module`() {
        group.enabled = false

        assertEquals(listOf("module on"), callsOf { start() })
        assertEquals(listOf("module"), callsOf { TestEvent().post() })
        assertEquals(listOf("group on"), callsOf { group.enabled = true })
        assertTrue(group.running)
        assertEquals(listOf("group off"), callsOf { group.enabled = false })
        assertEquals(listOf("module off"), callsOf { module.toggle() })
    }

    @Test
    fun `a group needs its own area as well`() {
        start()
        inner.move(inside = false)

        assertTrue(module.running)
        assertFalse(group.running)
        assertEquals(listOf("module"), callsOf { TestEvent().post() })
    }

    @Test
    fun `jobs end with the run and cannot start outside of it`() {
        assertTrue(module.launchForever().isCancelled)

        start()
        val moduleJob = module.launchForever()
        val groupJob = group.launchForever()

        inner.move(inside = false)
        assertTrue(groupJob.isCancelled)
        assertTrue(moduleJob.isActive)

        outer.move(inside = false)
        assertTrue(moduleJob.isCancelled)

        outer.move(inside = true)
        assertTrue(module.launchForever().isActive)
    }

    @Test
    fun `a world change restarts what is bound to an area`() {
        start()
        val job = module.launchForever()

        assertEquals(listOf("module change"), callsOf { WorldEvent.Change().post() })

        assertTrue(job.isCancelled)
        assertTrue(module.running)
        assertEquals(listOf("group", "module"), callsOf { TestEvent().post() })
    }

    @Test
    fun `a world change keeps modules without an area but restarts their groups`() {
        val everywhere = TestModule(area = null)
        ModuleManager.modules += everywhere
        everywhere.toggle()
        val moduleJob = everywhere.launchForever()
        val groupJob = everywhere.group.launchForever()

        WorldEvent.Change().post()

        assertTrue(moduleJob.isActive)
        assertTrue(groupJob.isCancelled)
        assertTrue(everywhere.group.running)

        everywhere.toggle()
        ModuleManager.modules -= everywhere
    }

    @Test
    fun `a world change is heard everywhere, even while switched off`() {
        assertEquals(listOf("module change"), callsOf { WorldEvent.Change().post() })
        module.toggle()
        assertEquals(listOf("module change"), callsOf { WorldEvent.Change().post() })
        module.toggle()
        assertEquals(listOf("module change"), callsOf { WorldEvent.Change().post() })
    }

    @Test
    fun `every start tells in which room it is`() {
        start()
        assertEquals(listOf<OdonRoom?>(null), rooms)

        outer.move(false)
        outer.move(true)
        assertEquals(listOf<OdonRoom?>(null, null), rooms)
    }

    @Test
    fun `keys belong to what registers them`() {
        val own = KeybindComponent("Own")
        val grouped = KeybindComponent("Grouped")
        module.register(own)
        group.register(grouped)

        assertSame(module, own.owner)
        assertSame(group, grouped.owner)
    }

    @Test
    fun `the event that starts a module is still delivered to it`() {
        val source = object : EventListener {}
        val sub = source.on<TestEvent>(Priority.HIGH) {
            calls += "source"
            outer.move(!outer.inside)
        }
        module.toggle()

        assertEquals(listOf("source", "group", "module"), callsOf { TestEvent().post() })
        assertEquals(listOf("source"), callsOf { TestEvent().post() })
        sub.unregister()
    }

    @Test
    fun `a module that fails to start is switched off and leaves the others alone`() {
        module.failing = true
        outer.inside = true

        // the chat message needs a client
        assertFails { module.toggle() }

        assertFalse(module.enabled)
        assertFalse(module.running)
        assertFalse(group.running)
        assertEquals(0, handlers<TestEvent>())
        assertEquals(0, handlers<DungeonEvent.Room.Enter>())
    }

    @Test
    fun `handlers added while running end with that run`() {
        start()
        module.once<TestEvent> { calls += "once" }
        module.until<TestEvent> {
            calls += "until"
            false
        }

        outer.move(inside = false)
        outer.move(inside = true)

        assertEquals(listOf("group", "module"), callsOf { TestEvent().post() })
    }

    @Test
    fun `a loop pauses while it is not running`() {
        module.every(2) { calls += "loop" }
        repeat(4) { TickEvent.End().post() }
        assertEquals(emptyList(), calls)

        start()
        assertEquals(listOf("loop", "loop"), callsOf { repeat(5) { TickEvent.End().post() } })
        outer.move(inside = false)
        assertEquals(emptyList(), callsOf { repeat(4) { TickEvent.End().post() } })
    }

    @Test
    fun `an await ends with its run and leaves no handler behind`() {
        start()
        var result: String? = null
        val job = module.asyncScope.launch(Dispatchers.Unconfined) {
            result = if (module.await<TestEvent>(timeout = 5) == null) "timeout" else "event"
        }

        outer.move(inside = false)

        assertTrue(job.isCancelled)
        assertNull(result)
        assertEquals(0, handlers<TestEvent>())
        repeat(5) { TickEvent.Start().post() }
        assertNull(result)
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun follow() = ModuleManager.start()
    }
}
