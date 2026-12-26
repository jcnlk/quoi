package quoi.api.pathfinding.util

import net.minecraft.client.multiplayer.ClientLevel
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
 * Allocation free [TeleportUtils.traverseVoxels] for the etherwarp pathfinder
 * Stops on the same block, but skips air and caches passability per block state.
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
     * Returns the first non passable block from (x0, y0, z0) to (x1, y1, z1)
     * @return packed [BlockPos] or [NO_HIT]
     */
    fun cast(
        world: BlockGetter,
        x0: Double,
        y0: Double,
        z0: Double,
        x1: Double,
        y1: Double,
        z1: Double,
        mut: BlockPos.MutableBlockPos = BlockPos.MutableBlockPos(),
    ): Long {
        var x = floor(x0).toInt()
        var y = floor(y0).toInt()
        var z = floor(z0).toInt()

        val endX = floor(x1).toInt()
        val endY = floor(y1).toInt()
        val endZ = floor(z1).toInt()

        val dirX = x1 - x0
        val dirY = y1 - y0
        val dirZ = z1 - z0

        val stepX = sign(dirX).toInt()
        val stepY = sign(dirY).toInt()
        val stepZ = sign(dirZ).toInt()

        val invDirX = if (dirX != 0.0) 1.0 / dirX else Double.MAX_VALUE
        val invDirY = if (dirY != 0.0) 1.0 / dirY else Double.MAX_VALUE
        val invDirZ = if (dirZ != 0.0) 1.0 / dirZ else Double.MAX_VALUE

        val tDeltaX = abs(invDirX * stepX)
        val tDeltaY = abs(invDirY * stepY)
        val tDeltaZ = abs(invDirZ * stepZ)

        var tMaxX = abs((x + max(stepX, 0) - x0) * invDirX)
        var tMaxY = abs((y + max(stepY, 0) - y0) * invDirY)
        var tMaxZ = abs((z + max(stepZ, 0) - z0) * invDirZ)

        val client = world as? ClientLevel
        var lastChunkX = Int.MIN_VALUE
        var lastChunkZ = Int.MIN_VALUE
        var chunk: BlockGetter = world

        repeat(1000) {
            if (client != null) {
                val cx = x shr 4
                val cz = z shr 4
                if (cx != lastChunkX || cz != lastChunkZ) {
                    chunk = client.getChunk(cx, cz)
                    lastChunkX = cx
                    lastChunkZ = cz
                }
            }

            mut.set(x, y, z)
            val state = chunk.getBlockState(mut)
            if (!state.isAir && !isPassable(world, mut, state)) return BlockPos.asLong(x, y, z)

            if (x == endX && y == endY && z == endZ) return NO_HIT

            when {
                tMaxX <= tMaxY && tMaxX <= tMaxZ -> {
                    tMaxX += tDeltaX
                    x += stepX
                }

                tMaxY <= tMaxZ -> {
                    tMaxY += tDeltaY
                    y += stepY
                }

                else -> {
                    tMaxZ += tDeltaZ
                    z += stepZ
                }
            }
        }

        return NO_HIT
    }
}
