package quoi.api.pathfinding.util

import net.minecraft.core.BlockPos
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import quoi.utils.skyblock.item.TeleportUtils
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Fast [TeleportUtils.traverseVoxels] for the etherwarp pathfinder
 * Stops on the same block, but reads from [SolidBlocks].
 */
object EtherwarpRaycaster {
    const val NO_HIT = Long.MIN_VALUE

    private const val UNKNOWN: Byte = 0
    private const val PASSABLE: Byte = 1
    private const val SOLID: Byte = 2
    private const val DYNAMIC: Byte = 3

    // by block state id, racing writers store the same value
    @Volatile
    private var passability = ByteArray(0)

    fun isPassable(world: BlockGetter, pos: BlockPos, state: BlockState): Boolean {
        if (state.isAir) return true
        val id = Block.getId(state)
        var cache = passability
        if (id >= cache.size) {
            cache = cache.copyOf(max(id + 1, Block.BLOCK_STATE_REGISTRY.size()))
            passability = cache
        }
        return when (cache[id]) {
            PASSABLE -> true
            SOLID -> false
            DYNAMIC -> TeleportUtils.isEtherwarpPassable(world, pos, state)
            else -> {
                val passable = TeleportUtils.isEtherwarpPassable(world, pos, state)
                cache[id] = when {
                    state.block.hasDynamicShape() -> DYNAMIC
                    passable -> PASSABLE
                    else -> SOLID
                }
                passable
            }
        }
    }

    /**
     * Etherwarp range along the unit vector (lookX, lookY, lookZ)
     * Hypixel counts whole blocks on the dominant axis
     *
     * based on NoammAddons (CC0-1.0)
     * author: jcnlk
     * original: https://github.com/Noamm9/NoammAddons/pull/669
     */
    fun reach(x: Double, y: Double, z: Double, lookX: Double, lookY: Double, lookZ: Double, distance: Double): Double {
        val absX = abs(lookX)
        val absY = abs(lookY)
        val absZ = abs(lookZ)
        val start: Double
        val look: Double
        when {
            absX >= absY && absX >= absZ -> {
                start = x
                look = lookX
            }

            absY >= absZ -> {
                start = y
                look = lookY
            }

            else -> {
                start = z
                look = lookZ
            }
        }
        if (look == 0.0) return 0.0
        val lastBlock = floor(start) + (distance * look).roundToInt()
        return (lastBlock + 0.5 + sign(look) * 0.499999 - start) / look
    }

    /**
     * Returns the first non passable block from (x0, y0, z0) along the unit vector (lookX, lookY, lookZ)
     * @return packed [BlockPos] or [NO_HIT]
     */
    fun cast(
        blocks: SolidBlocks,
        x0: Double,
        y0: Double,
        z0: Double,
        lookX: Double,
        lookY: Double,
        lookZ: Double,
        distance: Double,
    ): Long {
        val reach = reach(x0, y0, z0, lookX, lookY, lookZ, distance)

        var x = floor(x0).toInt()
        var y = floor(y0).toInt()
        var z = floor(z0).toInt()

        val stepX = sign(lookX).toInt()
        val stepY = sign(lookY).toInt()
        val stepZ = sign(lookZ).toInt()

        val tDeltaX = if (stepX != 0) abs(1.0 / lookX) else Double.POSITIVE_INFINITY
        val tDeltaY = if (stepY != 0) abs(1.0 / lookY) else Double.POSITIVE_INFINITY
        val tDeltaZ = if (stepZ != 0) abs(1.0 / lookZ) else Double.POSITIVE_INFINITY

        var tMaxX = if (stepX != 0) abs(x + max(stepX, 0) - x0) * tDeltaX else Double.POSITIVE_INFINITY
        var tMaxY = if (stepY != 0) abs(y + max(stepY, 0) - y0) * tDeltaY else Double.POSITIVE_INFINITY
        var tMaxZ = if (stepZ != 0) abs(z + max(stepZ, 0) - z0) * tDeltaZ else Double.POSITIVE_INFINITY

        var section = blocks.section(x shr 4, y shr 4, z shr 4)

        while (true) {
            if (!section.contains(x, y, z)) section = blocks.section(x shr 4, y shr 4, z shr 4)
            if (section.isSolid(x, y, z)) return BlockPos.asLong(x, y, z)

            when {
                tMaxX <= tMaxY && tMaxX <= tMaxZ -> {
                    if (tMaxX > reach) return NO_HIT
                    tMaxX += tDeltaX
                    x += stepX
                }

                tMaxY <= tMaxZ -> {
                    if (tMaxY > reach) return NO_HIT
                    tMaxY += tDeltaY
                    y += stepY
                }

                else -> {
                    if (tMaxZ > reach) return NO_HIT
                    tMaxZ += tDeltaZ
                    z += stepZ
                }
            }
        }
    }
}
