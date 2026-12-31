package quoi.module.impl.general.actionrings

import quoi.QuoiMod.mc
import quoi.api.skyblock.dungeon.Dungeon
import quoi.api.skyblock.dungeon.enums.Floor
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
            if (area == Island.Dungeon) return Dungeon.floor?.let(::dungeon) ?: "skyblock:dungeon:unknown"
            return "skyblock:${area.name.lowercase()}"
        }

        mc.singleplayerServer?.let { return "singleplayer:${it.worldData.levelName}:$dimension" }
        val address = mc.currentServer?.ip?.lowercase() ?: "unknown"
        return "server:$address:$dimension"
    }

    fun displayName(): String = when {
        !Location.inSkyblock -> "this world"
        Location.currentArea == Island.Dungeon -> Dungeon.floor?.let(::floorName) ?: "this floor"
        else -> Location.currentArea.displayName
    }

    fun floorName(floor: Floor): String = if (floor == Floor.E) "Entrance" else "Floor ${floor.floorNumber}"

    /**
     * Master Mode shares the rings of the normal floor
     */
    fun dungeon(floor: Floor): String = "skyblock:dungeon:${if (floor == Floor.E) "e" else "f${floor.floorNumber}"}"
}
