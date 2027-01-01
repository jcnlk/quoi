package quoi.module.impl.dungeon.map

import quoi.api.colour.Colour
import quoi.api.colour.mix
import quoi.api.colour.multiply
import quoi.api.skyblock.dungeon.odonscanning.ScanUtils
import quoi.api.skyblock.dungeon.odonscanning.tiles.DoorType
import quoi.api.skyblock.dungeon.odonscanning.tiles.OdonDoor
import quoi.api.skyblock.dungeon.odonscanning.tiles.OdonRoom
import quoi.api.skyblock.dungeon.odonscanning.tiles.RoomState
import quoi.api.skyblock.dungeon.odonscanning.tiles.RoomType
import quoi.utils.equalsOneOf

internal val OdonDoor.colour: Colour
    get() {
        val colour = when (type) {
            DoorType.BLOOD -> DungeonMap.bloodDoor
            DoorType.WITHER if (mapLocked) -> DungeonMap.witherDoor
            DoorType.ENTRANCE -> DungeonMap.entranceDoor
            else -> DungeonMap.normalDoor
        }
        return if (state == RoomState.UNDISCOVERED) colour.darkened() else colour
    }

internal val OdonRoom.colour: Colour
    get() {
        val base = when (data.type) {
            RoomType.ENTRANCE -> DungeonMap.entranceRoom
            RoomType.BLOOD -> DungeonMap.bloodRoom
            RoomType.FAIRY -> DungeonMap.fairyRoom
            RoomType.PUZZLE -> DungeonMap.puzzleRoom
            RoomType.TRAP -> DungeonMap.trapRoom
            RoomType.CHAMPION -> DungeonMap.miniRoom
            RoomType.RARE -> DungeonMap.rareRoom
            RoomType.UNKNOWN -> DungeonMap.unknownRoom
            else -> DungeonMap.normalRoom
        }
        val colour = if (data.state.equalsOneOf(RoomState.UNDISCOVERED, RoomState.UNOPENED)) base.darkened() else base
        return if (this === ScanUtils.mimicRoom) colour.mix(DungeonMap.mimicRoom) else colour
    }

internal val OdonRoom.textColour: Colour
    get() = when (data.state) {
        RoomState.CLEARED -> Colour.WHITE
        RoomState.GREEN -> Colour.MINECRAFT_GREEN
        RoomState.FAILED -> Colour.MINECRAFT_RED
        else -> Colour.MINECRAFT_GRAY
    }

private fun Colour.darkened() = Colour.RGB(rgb.multiply(1f - DungeonMap.darkenMultiplier))
