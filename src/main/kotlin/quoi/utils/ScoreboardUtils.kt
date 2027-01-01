package quoi.utils

import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundResetScorePacket
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket
import net.minecraft.network.protocol.game.ClientboundSetScorePacket
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.PlayerTeam
import quoi.QuoiMod.mc
import quoi.annotations.Init
import quoi.api.events.PacketEvent
import quoi.api.events.ScoreboardEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.Priority
import quoi.api.events.core.on
import quoi.utils.StringUtils.noControlCodes

/**
 * modified NoammAddons (CC0-1.0)
 * author: Noamm9
 * original: https://github.com/Noamm9/NoammAddons/blob/b631da0640f9ca0ae7b35f4d37dc3fc801a36e97/src/main/kotlin/com/github/noamm9/utils/ScoreboardUtils.kt
 */
@Init
object ScoreboardUtils : EventListener {
    private var cachedLines: List<Component> = emptyList()
    private var listDirty = true
    private val texts = mutableMapOf<String, String>()

    init {
        on<PacketEvent.ReceivedPost, ClientboundSetScorePacket>(Priority.HIGHEST) { listDirty = true }
        on<PacketEvent.ReceivedPost, ClientboundResetScorePacket>(Priority.HIGHEST) { listDirty = true }
        on<PacketEvent.ReceivedPost, ClientboundSetObjectivePacket>(Priority.HIGHEST) { listDirty = true }
        on<PacketEvent.ReceivedPost, ClientboundSetDisplayObjectivePacket>(Priority.HIGHEST) { listDirty = true }

        on<PacketEvent.ReceivedPost, ClientboundSetPlayerTeamPacket>(Priority.HIGHEST) {
            listDirty = true
            if (packet.teamAction == ClientboundSetPlayerTeamPacket.Action.REMOVE) texts.remove(packet.name)
            val team = packet.parameters.orElse(null) ?: return@on
            val text = (team.playerPrefix.string + team.playerSuffix.string).noControlCodes
            if (texts.put(packet.name, text) != text) ScoreboardEvent.Line(packet.name, text).post()
        }

        on<WorldEvent.Change>(Priority.HIGHEST) { texts.clear() }
    }

    fun getLines(): List<Component> {
        if (listDirty) {
            cachedLines = fetchScoreboard()
            listDirty = false
        }
        return cachedLines
    }

    private fun fetchScoreboard(): List<Component> {
        val scoreboard = mc.level?.scoreboard ?: return emptyList()
        val objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR) ?: return emptyList()
        return buildList {
            add(objective.displayName)
            scoreboard.listPlayerScores(objective).sortedByDescending { it.value }.take(15).forEach {
                val name = it.ownerName().string
                add(PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(name), Component.literal(name)).copy())
            }
        }
    }
}
