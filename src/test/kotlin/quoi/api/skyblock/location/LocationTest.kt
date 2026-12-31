package quoi.api.skyblock.location

import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket
import net.minecraft.world.scores.Scoreboard
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import quoi.api.events.AreaEvent
import quoi.api.events.PacketEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.Subscription
import quoi.api.events.core.on
import quoi.api.skyblock.dungeon.enums.Floor
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocationTest {
    private val listener = object : EventListener {}
    private val events = mutableListOf<String>()
    private lateinit var subscriptions: List<Subscription<*>>

    @BeforeEach
    fun listen() {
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

    private fun subarea(name: String) {
        val team = Scoreboard().addPlayerTeam("team_5")
        team.setPlayerPrefix(Component.literal(" \uE067 "))
        team.setPlayerSuffix(Component.literal(name))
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
    fun `world change clears the subarea before announcing it`() {
        subarea("Dojo Arena")
        events.clear()

        WorldEvent.Change().post()
        WorldEvent.Change().post()

        assertNull(Location.subarea)
        assertEquals(listOf("update false null", "sub null null"), events)
    }
}
