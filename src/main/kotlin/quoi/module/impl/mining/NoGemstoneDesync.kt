package quoi.module.impl.mining

import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.StainedGlassBlock
import net.minecraft.world.level.block.StainedGlassPaneBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import quoi.api.events.BlockEvent
import quoi.api.events.core.on
import quoi.api.skyblock.location.Area
import quoi.api.skyblock.location.Island
import quoi.api.skyblock.location.Location.currentArea
import quoi.module.Module

private val affectedIslands = setOf(
    Island.DwarvenMines,
    Island.CrystalHollows,
    Island.Mineshaft,
    Island.CrimsonIsle,
    Island.Rift,
)

object NoGemstoneDesync : Module(
    "No Gemstone Desync",
    area = Area { currentArea in affectedIslands },
    desc = "Fixes adjacent gemstone blocks not updating correctly after mining."
) {
    init {
        on<BlockEvent.Update> {
            if (!updated.isAir || !isStainedGlass(old)) return@on
            updated.updateNeighbourShapes(level, pos, Block.UPDATE_ALL)
        }
    }

    @JvmStatic
    fun shouldFillDisconnectedPane(state: BlockState): Boolean = active &&
        state.block is StainedGlassPaneBlock &&
        !state.getValue(BlockStateProperties.NORTH) &&
        !state.getValue(BlockStateProperties.EAST) &&
        !state.getValue(BlockStateProperties.SOUTH) &&
        !state.getValue(BlockStateProperties.WEST)

    @JvmStatic
    fun fillDisconnectedPane(state: BlockState): BlockState = state
        .setValue(BlockStateProperties.NORTH, true)
        .setValue(BlockStateProperties.EAST, true)
        .setValue(BlockStateProperties.SOUTH, true)
        .setValue(BlockStateProperties.WEST, true)

    @JvmStatic
    fun isStainedGlass(state: BlockState): Boolean =
        state.block is StainedGlassBlock || state.block is StainedGlassPaneBlock
}
