package quoi.module.impl.dungeon.puzzlesolvers

import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.minecraft.core.BlockPos
import quoi.api.events.DungeonEvent
import quoi.api.events.KeyEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.await
import quoi.api.events.core.on
import quoi.api.events.core.wait
import quoi.api.skyblock.dungeon.Dungeon
import quoi.api.skyblock.location.Island
import quoi.api.skyblock.location.invoke
import quoi.module.impl.dungeon.autoclear.executor.ClearExecutor
import quoi.module.settings.group.SettingGroup
import quoi.utils.ChatUtils.modMessage
import quoi.utils.player
import quoi.utils.skyblock.item.TeleportUtils.getEtherwarpDirection
import quoi.utils.skyblock.player.MovementUtils.isMoving
import quoi.utils.skyblock.player.PlayerUtils.at
import quoi.utils.skyblock.player.PlayerUtils.useItem
import quoi.utils.skyblock.player.SwapManager

/**
 * Puzzle solver that can etherwarp to the spots it needs
 */
abstract class EtherwarpSolver(name: String, room: String) :
    SettingGroup(PuzzleSolvers, name, area = Island.Dungeon(room = room)) {

    abstract val auto: Boolean

    private var repositionJob: Job? = null
    protected val repositioning get() = repositionJob?.isActive == true
    protected var sneaking = false

    init {
        on<KeyEvent.Input> { if (sneaking && auto && !Dungeon.isDead) input.shift = true }
        on<DungeonEvent.Room.Enter> { stopRepositioning() }
    }

    /**
     * Etherwarps to [spot], ignored while already [repositioning]
     */
    protected fun reposition(spot: BlockPos, bow: Boolean = true, stand: Boolean = false, awaitStand: Boolean = false) {
        if (repositioning) return
        if (stand && player.isMoving) return

        val dir = getEtherwarpDirection(spot) ?: return

        repositionJob = asyncScope.launch {
            val slot = SwapManager.findSlot("ASPECT_OF_THE_VOID", "ASPECT_OF_THE_END")
            if (slot == null) {
                modMessage("&cPut an Etherwarp item in your hotbar.")
                return@launch wait(MISSING_ITEM_DELAY)
            }

            val alreadySneaking = sneaking && player.isShiftKeyDown
            sneaking = true
            if (!alreadySneaking) wait(SNEAK_TICKS)
            if (awaitStand && player.isMoving) await<TickEvent.End> { !player.isMoving }

            val warped = SwapManager.withSlot(slot, swapBack = false) {
                val blocked = PuzzleSolvers.screenBlocksAuto || ClearExecutor.active
                if (!blocked) player.useItem(dir)
                !blocked
            } == true
            val arrived = warped &&
                await<TickEvent.End>(timeout = WARP_TIMEOUT, serverTicks = true) { player.at(spot) } != null

            if (!bow || !warped) sneaking = false
            if (bow && arrived) SwapManager.swapByLore("Shortbow: Instantly shoots!")
            wait(2)
        }
    }

    protected fun stopRepositioning() {
        repositionJob?.cancel()
        sneaking = false
    }

    private companion object {
        // the server has to see the player sneaking first
        const val SNEAK_TICKS = 4

        const val WARP_TIMEOUT = 40
        const val MISSING_ITEM_DELAY = 20
    }
}
