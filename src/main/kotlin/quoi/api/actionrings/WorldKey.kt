package quoi.api.actionrings

import quoi.QuoiMod.mc
import quoi.api.skyblock.dungeon.Dungeon
import quoi.api.skyblock.location.Island
import quoi.api.skyblock.location.Location

/**
 * Returns null while the SkyBlock island is not known yet
 */
object WorldKey {
    fun current(): String? {
        val level = mc.level ?: return null
        val dimension = level.dimension().identifier().toString()

        if (Location.inSkyblock) {
            val area = Location.currentArea
            if (area == Island.Unknown || area == Island.SinglePlayer) return null
            if (area == Island.Dungeon) return "skyblock:dungeon:${Dungeon.floor?.name?.lowercase() ?: "unknown"}"
            return "skyblock:${area.name.lowercase()}"
        }

        mc.singleplayerServer?.let { return "singleplayer:${it.worldData.levelName}:$dimension" }
        val address = mc.currentServer?.ip?.lowercase() ?: "unknown"
        return "server:$address:$dimension"
    }
}
