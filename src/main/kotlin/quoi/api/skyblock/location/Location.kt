package quoi.api.skyblock.location

import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket
import quoi.QuoiMod.mc
import quoi.annotations.Init
import quoi.api.events.AreaEvent
import quoi.api.events.PacketEvent
import quoi.api.events.ServerEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.Priority
import quoi.api.events.core.on
import quoi.api.skyblock.dungeon.enums.Floor
import quoi.utils.StringUtils.noControlCodes
import quoi.utils.StringUtils.startsWithOneOf
import quoi.utils.equalsOneOf

/**
 * modified Odin (BSD-3-Clause)
 * copyright (c) 2025, odtheking
 * original: https://github.com/odtheking/Odin/blob/main/src/main/kotlin/com/odtheking/odin/utils/skyblock/LocationUtils.kt
 */
@Init
object Location : EventListener {
    var onHypixel: Boolean = false
        private set
    var onP3Sim: Boolean = false
        private set
    var onAlpha: Boolean = false
        private set
    var currentArea: Island = Island.Unknown
        private set
    var subarea: String? = null
        private set
    var currentServer: String? = null
        private set
    var previousServer: String? = null
        private set

    private var skyblockDetected = false
    private var skyblockForced = false

    // floor of a dungeon simulated through the ClickGui
    var forcedFloor: Floor? = null
        private set

    // additional address treated as hypixel
    var hypixelProxy = ""

    val inSkyblock: Boolean
        get() = skyblockDetected || skyblockForced

    val dungeonForced: Boolean
        get() = onP3Sim || forcedFloor != null

    private val teamRegex = Regex("^team_(\\d+)$")
    private val subAreaRegex = Regex("^ ([\uE067\uE020]) .*")
    private val serverIdRegex = Regex("\\d\\d/\\d\\d/\\d\\d (\\w{0,6}) *")

    init {
        on<PacketEvent.ReceivedPost> {
            when (packet) {
                is ClientboundPlayerInfoUpdatePacket -> {
                    if (!currentArea.isArea(Island.Unknown) || packet.actions()
                            .none { it.equalsOneOf(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME) }
                    ) return@on
                    val area = packet.entries().find {
                        it.displayName?.string?.startsWithOneOf("Area: ", "Dungeon: ") == true
                    }?.displayName?.string ?: return@on
                    update {
                        currentArea = Island.entries
                            .filter { area.contains(it.displayName, true) }
                            .maxByOrNull { it.displayName.length }
                            ?: Island.Unknown
                    }
                }

                is ClientboundSetObjectivePacket ->
                    if ((onHypixel && packet.objectiveName == "SBScoreboard") || onP3Sim) {
                        update { skyblockDetected = true }
                    }

                is ClientboundSetPlayerTeamPacket -> {
                    val team = packet.parameters.orElse(null) ?: return@on
                    val text = (team.playerPrefix.string + team.playerSuffix.string).noControlCodes

                    if (packet.name.matches(teamRegex) && text.matches(subAreaRegex)) update { subarea = text }

                    if (currentArea == Island.Unknown) serverIdRegex.find(text)?.groupValues?.getOrNull(1)?.let {
                        if (currentServer == it) return@let
                        previousServer = currentServer
                        currentServer = it
                    }
                }
            }
        }

        on<WorldEvent.Change>(Priority.LOW) {
            update {
                currentArea = Island.Unknown
                subarea = null
                skyblockDetected = false
            }
        }

        on<ServerEvent.Connect> {
            update {
                if (mc.hasSingleplayerServer()) {
                    currentArea = Island.SinglePlayer
                    return@update
                }
                onP3Sim = ip.contains("p3sim", true)
                onHypixel = ip.contains("hypixel", true) || onP3Sim ||
                    (hypixelProxy.isNotBlank() && ip.equals(hypixelProxy.trim(), true))
                onAlpha = ip == "alpha.hypixel.net"
            }
        }

        on<ServerEvent.Disconnect> {
            update {
                currentArea = Island.Unknown
                subarea = null
                currentServer = null
                previousServer = null
                skyblockDetected = false
                onHypixel = false
                onP3Sim = false
                onAlpha = false
            }
        }
    }

    /**
     * Pretends to be in SkyBlock or on a dungeon [floor] to test features
     */
    fun force(skyblock: Boolean, floor: Floor?) = update {
        skyblockForced = skyblock
        forcedFloor = floor
    }

    /**
     * Applies [change] completely before posting the events for it
     */
    private inline fun update(change: () -> Unit) {
        val oldArea = currentArea
        val oldSubarea = subarea
        val wasInSkyblock = inSkyblock
        val wasDungeonForced = dungeonForced
        change()

        val areaChanged = currentArea !== oldArea
        val subareaChanged = subarea != oldSubarea
        if (areaChanged || subareaChanged || inSkyblock != wasInSkyblock || dungeonForced != wasDungeonForced) {
            AreaEvent.Update().post()
        }
        if (areaChanged) AreaEvent.Main(currentArea).post()
        if (subareaChanged) AreaEvent.Sub(subarea).post()
    }
}
