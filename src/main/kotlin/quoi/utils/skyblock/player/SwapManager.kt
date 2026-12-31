package quoi.utils.skyblock.player

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket
import net.minecraft.world.item.ItemStack
import quoi.annotations.Init
import quoi.api.events.PacketEvent
import quoi.api.events.TickEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.Priority
import quoi.api.events.core.await
import quoi.api.events.core.on
import quoi.api.events.core.wait
import quoi.utils.ChatUtils.modMessage
import quoi.utils.Shortcuts
import quoi.utils.StringUtils.noControlCodes
import quoi.utils.skyblock.item.ItemUtils.cleanName
import quoi.utils.skyblock.item.ItemUtils.loreString
import quoi.utils.skyblock.item.ItemUtils.skyblockId

@Init
object SwapManager : EventListener, Shortcuts {
    private var lastKnownServerSlot: Int = -1
    private var hasSwappedThisTick: Boolean = false
    private val slotInUse = Mutex()

    init {
        on<TickEvent.Start>(Priority.HIGHEST) { hasSwappedThisTick = false }

        on<WorldEvent.Change> {
            lastKnownServerSlot = -1
            hasSwappedThisTick = false
        }

        on<PacketEvent.ReceivedPost, ClientboundSetHeldSlotPacket> {
            lastKnownServerSlot = packet.slot()
        }

        on<PacketEvent.Sent, ServerboundSetCarriedItemPacket>(Priority.HIGHEST) {
            if (packet.slot == lastKnownServerSlot) {
                cancel()
                return@on
            }

            if (hasSwappedThisTick) {
                cancel()
                if (packet.slot != lastKnownServerSlot) {
                    player.inventory.selectedSlot = lastKnownServerSlot
                }
                return@on
            }

            lastKnownServerSlot = packet.slot
            hasSwappedThisTick = true
        }
    }

    fun swapToSlot(slot: Int) = when {
        mc.player == null -> SwapResult.FAILED
        slot !in 0..8 -> SwapResult.FAILED
        player.inventory.selectedSlot == slot -> SwapResult.ALREADY_SELECTED
        hasSwappedThisTick -> SwapResult.TOO_FAST
        else -> {
            player.inventory.selectedSlot = slot
            connection.send(ServerboundSetCarriedItemPacket(slot))
            SwapResult.SUCCESS
        }
    }

    /**
     * Swaps to [slot], runs [use] and swaps back a tick later, even if it fails or gets cancelled.
     * Selecting another slot meanwhile skips [use] and the swap back.
     *
     * Calls wait for each other, so [use] must not call this again.
     *
     * @param delay ticks between the swap and [use], skipped if [slot] is already selected
     * @param retry waits if there was already a swap in this tick, otherwise nothing happens
     * @return the result of [use], `null` if it didn't run
     */
    suspend fun <T : Any> withSlot(
        slot: Int,
        delay: Int = 1,
        swapBack: Boolean = true,
        retry: Boolean = true,
        use: suspend () -> T
    ): T? {
        val player = mc.player ?: return null
        val level = mc.level
        fun sameWorld() = mc.player === player && mc.level === level
        fun held() = sameWorld() && player.inventory.selectedSlot == slot

        return slotInUse.withLock {
            while (retry && hasSwappedThisTick && !held()) wait(1)
            if (!sameWorld()) return null

            val previousSlot = player.inventory.selectedSlot
            val swap = swapToSlot(slot)
            if (!swap.success) return null
            if (swap.already) return use()

            try {
                waitWholeTicks(delay)
                if (held()) use() else null
            } finally {
                if (swapBack) {
                    // the caller may be cancelled already
                    withContext(NonCancellable) {
                        do waitWholeTicks(1) while (held() && swapToSlot(previousSlot) == SwapResult.TOO_FAST)
                    }
                }
            }
        }
    }

    // wait alone can end within the current tick
    private suspend fun waitWholeTicks(ticks: Int) {
        if (ticks <= 0) return
        await<TickEvent.End>()
        wait(ticks)
    }

    fun swapByLore(lore: String) = findAndSwap(lore) { it.loreString.noControlCodes.contains(lore, true) }

    fun swapByName(name: String) = findAndSwap(name) { it.cleanName.contains(name, true) }

    fun swapById(vararg skyblockIds: String, reportMissing: Boolean = true) =
        findAndSwap(*skyblockIds, reportMissing = reportMissing) { it.hasId(skyblockIds) }

    fun findSlot(vararg skyblockIds: String): Int? = findSlot { it.hasId(skyblockIds) }

    private fun ItemStack.hasId(ids: Array<out String>) =
        skyblockId?.let { id -> ids.any { it.equals(id, true) } } == true

    private inline fun findSlot(predicate: (ItemStack) -> Boolean): Int? = (0..8).firstOrNull { slot ->
        val stack = player.inventory.getItem(slot)
        !stack.isEmpty && predicate(stack)
    }

    private inline fun findAndSwap(
        vararg items: String,
        reportMissing: Boolean = true,
        predicate: (ItemStack) -> Boolean
    ): SwapResult {
        findSlot(predicate)?.let { return swapToSlot(it) }

        if (reportMissing) modMessage("Could not find ${items.joinToString(", ")}")
        return SwapResult.NOT_FOUND
    }
}

enum class SwapResult(val success: Boolean, val already: Boolean = false) {
    SUCCESS(true),
    ALREADY_SELECTED(true, true),
    TOO_FAST(false),
    NOT_FOUND(false),
    FAILED(false)
}
