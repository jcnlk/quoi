package quoi.api.skyblock.location

import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket
import net.minecraft.world.scores.Scoreboard
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import quoi.api.events.AreaEvent
import quoi.api.events.PacketEvent
import quoi.api.events.ScoreboardEvent
import quoi.api.events.TabListEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.Priority
import quoi.api.events.core.Subscription
import quoi.api.events.core.on
import quoi.api.skyblock.dungeon.enums.Floor
import quoi.utils.ScoreboardUtils
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocationTest {
    private val listener = object : EventListener {}
    private val events = mutableListOf<String>()
    private lateinit var subscriptions: List<Subscription<*>>

    @Suppress("UNUSED_EXPRESSION")
    @BeforeEach
    fun listen() {
        // in the game everything with @Init is loaded at the start
        ScoreboardUtils
        Location.force(skyblock = false, floor = null)
        subscriptions = listOf(
            listener.on<AreaEvent.Update> { events += "update ${Location.inSkyblock} ${Location.subarea}" },
            listener.on<AreaEvent.Sub> { events += "sub $subarea ${Location.subarea}" },
        )
    }

    @AfterEach
    fun reset() {
        subscriptions.forEach { it.unregister() }
        Location.force(skyblock = false, floor = null)
        WorldEvent.Change().post()
    }

    private fun subarea(name: String) = line("team_5", " \uE067 ", name)

    private fun line(name: String, prefix: String, suffix: String = "") {
        val team = Scoreboard().addPlayerTeam(name)
        team.setPlayerPrefix(Component.literal(prefix))
        team.setPlayerSuffix(Component.literal(suffix))
        PacketEvent.ReceivedPost(ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(team, true)).post()
    }

    @Test
    fun `forcing a location announces it once with every value set`() {
        Location.force(skyblock = true, floor = Floor.F7)
        Location.force(skyblock = true, floor = Floor.F7)

        assertEquals(listOf("update true null"), events)
        assertTrue(Island.Skyblock.inArea())
        assertTrue(Island.Dungeon.inArea())

        Location.force(skyblock = false, floor = null)
        assertEquals(listOf("update true null", "update false null"), events)
        assertFalse(Island.Skyblock.inArea())
        assertFalse(Island.Dungeon.inArea())
    }

    @Test
    fun `an area can leave out others`() {
        val area = Island.Skyblock.except(Island.Rift, Island.Dungeon)
        assertFalse(area.inArea())

        Location.force(skyblock = true, floor = null)
        assertTrue(area.inArea())

        Location.force(skyblock = true, floor = Floor.F7)
        assertFalse(area.inArea())
    }

    @Test
    fun `subarea is set before it is announced and repeated lines stay silent`() {
        subarea("Dojo Arena")
        subarea("Dojo Arena")

        val text = " \uE067 Dojo Arena"
        assertEquals(listOf("update false $text", "sub $text $text"), events)
    }

    @Test
    fun `a line is only passed on once the location knows it`() {
        val seen = mutableListOf<Any?>()
        subscriptions = subscriptions + listOf(
            listener.on<TabListEvent.Update>(Priority.HIGH) { seen += Location.currentArea },
            listener.on<ScoreboardEvent.Line>(Priority.HIGH) { seen += Location.subarea },
        )

        TabListEvent.Update(listOf(Component.literal("Area: Dwarven Mines"))).post()
        subarea("Dojo Arena")

        assertEquals(listOf<Any?>(Island.DwarvenMines, " \uE067 Dojo Arena"), seen)
    }

    @Test
    fun `the server is found no matter whether the area is known already`() {
        line("team_1", "01/01/27 ", "m12AB")
        TabListEvent.Update(listOf(Component.literal("Area: Hub"))).post()
        WorldEvent.Change().post()
        TabListEvent.Update(listOf(Component.literal("Area: Hub"))).post()
        line("team_1", "01/01/27 ", "m34CD")

        assertEquals("m34CD", Location.currentServer)
        assertEquals("m12AB", Location.previousServer)
    }

    @Test
    fun `world change clears the subarea before announcing it`() {
        subarea("Dojo Arena")
        events.clear()

        WorldEvent.Change().post()
        WorldEvent.Change().post()

        assertNull(Location.subarea)
        assertEquals(listOf("update false null", "sub null null"), events)
    }
}
