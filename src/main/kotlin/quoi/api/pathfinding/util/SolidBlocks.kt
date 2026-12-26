package quoi.api.pathfinding.util

import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.block.state.BlockState

/**
 * Blocks that stop an etherwarp, read once per chunk section
 * Thread safe, but doesn't see later block changes. Create one per search.
 */
class SolidBlocks(private val world: BlockGetter) {
    // racing writers store equal sections
    private val sections = arrayOfNulls<Section>(SLOTS)

    fun section(x: Int, y: Int, z: Int): Section {
        val slot = (y and 15 shl 8) or (z and 15 shl 4) or (x and 15)
        sections[slot]?.let { if (it.x == x && it.y == y && it.z == z) return it }
        return Section(x, y, z, read(x, y, z)).also { sections[slot] = it }
    }

    private fun read(sx: Int, sy: Int, sz: Int): LongArray {
        val client = world as? ClientLevel
        val section = client?.getChunk(sx, sz)?.sections?.getOrNull(sy - client.minSectionY)
        if (client != null && (section == null || section.hasOnlyAir())) return EMPTY

        val bits = LongArray(WORDS)
        val mut = BlockPos.MutableBlockPos()
        var last: BlockState? = null
        var dynamic = false
        var passable = false
        for (i in 0 until WORDS * 64) {
            val x = i and 15
            val y = i shr 8
            val z = i shr 4 and 15
            val state = section?.getBlockState(x, y, z)
                ?: world.getBlockState(mut.set((sx shl 4) + x, (sy shl 4) + y, (sz shl 4) + z))
            if (state.isAir) continue
            if (state !== last || dynamic) {
                mut.set((sx shl 4) + x, (sy shl 4) + y, (sz shl 4) + z)
                passable = EtherwarpRaycaster.isPassable(world, mut, state)
                dynamic = state.block.hasDynamicShape()
                last = state
            }
            if (!passable) bits[i shr 6] = bits[i shr 6] or (1L shl i)
        }
        return bits
    }

    class Section(val x: Int, val y: Int, val z: Int, private val bits: LongArray) {
        fun contains(bx: Int, by: Int, bz: Int): Boolean = (bx shr 4 xor x) or (by shr 4 xor y) or (bz shr 4 xor z) == 0

        fun isSolid(bx: Int, by: Int, bz: Int): Boolean {
            val i = (by and 15 shl 8) or (bz and 15 shl 4) or (bx and 15)
            return bits[i shr 6] ushr i and 1L != 0L
        }
    }

    private companion object {
        const val SLOTS = 4096
        const val WORDS = 64
        val EMPTY = LongArray(WORDS)
    }
}
