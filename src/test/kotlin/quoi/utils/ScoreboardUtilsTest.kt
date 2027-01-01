package quoi.utils

import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket
import net.minecraft.world.scores.PlayerTeam
import net.minecraft.world.scores.Scoreboard
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import quoi.api.events.PacketEvent
import quoi.api.events.ScoreboardEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.on
import kotlin.test.assertEquals

class ScoreboardUtilsTest {
    private val listener = object : EventListener {}
    private val lines = mutableListOf<String>()
    private val subscription = listener.on<ScoreboardEvent.Line> { lines += "$team $text" }

    @Suppress("UNUSED_EXPRESSION")
    @BeforeEach
    fun load() {
        ScoreboardUtils
        WorldEvent.Change().post()
    }

    @AfterEach
    fun unregister() = subscription.unregister()

    private fun team(name: String, prefix: String, suffix: String): PlayerTeam =
        Scoreboard().addPlayerTeam(name).apply {
            setPlayerPrefix(Component.literal(prefix))
            setPlayerSuffix(Component.literal(suffix))
        }

    private fun send(packet: ClientboundSetPlayerTeamPacket) = PacketEvent.ReceivedPost(packet).post()

    private fun line(name: String, prefix: String, suffix: String = "") =
        send(ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(team(name, prefix, suffix), true))

    @Test
    fun `a line is only announced when its text changed`() {
        line("team_1", "§aCleared: ", "§b5%")
        line("team_1", "Cleared: ", "5%")
        line("team_2", "Cleared: 5%")
        line("team_1", "Cleared: ", "6%")

        assertEquals(listOf("team_1 Cleared: 5%", "team_2 Cleared: 5%", "team_1 Cleared: 6%"), lines)
    }

    @Test
    fun `a line starts over when it was removed or the world changed`() {
        line("team_1", "Slay the boss!")
        send(ClientboundSetPlayerTeamPacket.createRemovePacket(team("team_1", "", "")))
        line("team_1", "Slay the boss!")
        WorldEvent.Change().post()
        line("team_1", "Slay the boss!")

        assertEquals(List(3) { "team_1 Slay the boss!" }, lines)
    }
}
