package quoi.module.impl.dungeon.puzzlesolvers

import net.minecraft.core.BlockPos
import quoi.api.events.DungeonEvent
import quoi.api.events.KeyEvent
import quoi.api.events.core.on
import quoi.api.skyblock.dungeon.Dungeon
import quoi.api.skyblock.location.Island
import quoi.api.skyblock.location.invoke
import quoi.module.settings.group.SettingGroup
import quoi.utils.Ticker
import quoi.utils.player
import quoi.utils.skyblock.item.TeleportUtils.getEtherwarpDirection
import quoi.utils.skyblock.player.MovementUtils.isMoving
import quoi.utils.skyblock.player.PlayerUtils.at
import quoi.utils.skyblock.player.PlayerUtils.useItem
import quoi.utils.skyblock.player.SwapManager
import quoi.utils.ticker

/**
 * Puzzle solver that can etherwarp to the spots it needs
 */
abstract class EtherwarpSolver(name: String, room: String) :
    SettingGroup(PuzzleSolvers, name, area = Island.Dungeon(room = room)) {

    abstract val auto: Boolean

    protected var repositionTicker: Ticker? = null
    protected var sneaking = false

    init {
        on<KeyEvent.Input> { if (sneaking && auto && !Dungeon.isDead) input.shift = true }
        on<DungeonEvent.Room.Enter> { stopRepositioning() }
    }

    protected fun reposition(spot: BlockPos, bow: Boolean = true, stand: Boolean = false, awaitStand: Boolean = false) {
        if (repositionTicker != null) return
        if (stand && player.isMoving) return

        val dir = getEtherwarpDirection(spot) ?: return

        repositionTicker = ticker {
            val r = SwapManager.swapById("ASPECT_OF_THE_VOID", "ASPECT_OF_THE_END").success
            if (!sneaking) {
                action { sneaking = true }
                delay(2)
            }

            if (awaitStand) await { !player.isMoving }

            action {
                if (!r) {
                    sneaking = false
                    cancel()
                }
                player.useItem(dir)
            }
            await { player.at(spot) }

            if (bow) {
                action { SwapManager.swapByLore("Shortbow: Instantly shoots!") }
            } else {
                action { sneaking = false }
                delay(2)
            }
            repositionTicker = null
        }
    }

    protected fun stopRepositioning() {
        repositionTicker = null
        sneaking = false
    }
}
