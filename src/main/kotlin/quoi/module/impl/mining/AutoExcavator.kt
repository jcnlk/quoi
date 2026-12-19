package quoi.module.impl.mining

import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import quoi.api.events.TickEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.Event
import quoi.api.events.core.on
import quoi.api.skyblock.location.Island
import quoi.module.Module
import quoi.utils.ChatUtils.modMessage
import quoi.utils.StringUtils.noControlCodes
import quoi.utils.skyblock.item.ItemUtils.cleanName
import quoi.utils.skyblock.item.ItemUtils.skyblockId
import quoi.utils.skyblock.player.container.ContainerUtils
import quoi.utils.skyblock.player.container.ContainerUtils.clickSlot

/**
 * based on CatgirlAddons (Unlicense)
 * author: CatgirlAddons contributors
 * original: https://github.com/Noamm9/CatgirlAddons/blob/ac425312ab5437ef535fdca1eecf284ab2510925/src/main/kotlin/catgirlroutes/module/impl/misc/AutoExcavator.kt
 */
object AutoExcavator : Module(
    "Auto Excavator",
    area = Island.DwarvenMines,
    desc = "Automatically loads supplies and digs in the Fossil Excavator.",
) {
    private const val MENU_TITLE = "Fossil Excavator"
    private const val CHISEL_SLOT = 12
    private const val SCRAP_SLOT = 14
    private const val START_SLOT = 31
    private const val OPEN_DELAY = 300L
    private const val SCRAP_ID = "SUSPICIOUS_SCRAP"

    private val clickDelay by slider("Click delay", 150L, 0L, 300L, 10L, unit = "ms")

    private var excavation: Excavation? = null

    init {
        on<TickEvent.End> {
            val container = ContainerUtils.current
            val menu = container?.menu as? ChestMenu
            if (container == null || menu == null || container.title.noControlCodes != MENU_TITLE ||
                player.containerMenu !== menu
            ) {
                excavation = null
                return@on
            }
            if (!container.itemsLoaded || (mc.gui.screen() as? ContainerScreen)?.menu !== menu) return@on

            val now = System.currentTimeMillis()
            val run = excavation?.takeIf { it.menu === menu }
                ?: Excavation(menu, now + OPEN_DELAY + clickDelay).also { excavation = it }
            if (now < run.nextClickAt) return@on

            val slot = run.nextSlot() ?: return@on
            player.clickSlot(slot.index, menu.containerId, button = 2)
            run.nextClickAt = now + clickDelay
        }

        on<WorldEvent.Change> { excavation = null }
    }

    override fun shouldHandle(event: Event): Boolean = event is WorldEvent.Change || super.shouldHandle(event)

    override fun onDisable() {
        excavation = null
    }

    private class Excavation(val menu: ChestMenu, var nextClickAt: Long) {
        private val board = menu.slots.subList(0, menu.rowCount * 9)
        private val inventory = menu.slots.subList(board.size, menu.slots.size)
        private val clickedTiles = mutableSetOf<Pair<Int, Item>>()
        private var lastSetupTarget: Int? = null
        private var warnedAboutSupplies = false
        private var finished = false

        fun nextSlot(): Slot? {
            if (finished) return null
            val start = board.getOrNull(START_SLOT)
            if (start != null && start.item.cleanName == "Start Excavator") return nextSetupSlot(start)

            val panes = Items.STAINED_GLASS_PANE
            if (board.any { it.item.item == panes.yellow() }) {
                finished = true
                return null
            }

            val tile = findTile(panes.lime()) ?: findTile(panes.brown()) ?: return null
            clickedTiles.add(tile.index to tile.item.item)
            return tile
        }

        private fun nextSetupSlot(start: Slot): Slot? {
            val needsScrap = board[SCRAP_SLOT].item.isEmpty
            val needsChisel = board[CHISEL_SLOT].item.isEmpty
            val target = when {
                needsScrap -> SCRAP_SLOT
                needsChisel -> CHISEL_SLOT
                else -> START_SLOT
            }
            if (target == lastSetupTarget) return null
            lastSetupTarget = null

            val scrap = if (needsScrap) inventory.firstOrNull { it.item.skyblockId == SCRAP_ID } else null
            val chisel = if (needsChisel) findChisel() else null
            if ((needsScrap && scrap == null) || (needsChisel && chisel == null)) {
                if (!warnedAboutSupplies) modMessage("&cNo Suspicious Scrap or Chisel found!")
                warnedAboutSupplies = true
                return null
            }
            lastSetupTarget = target
            return scrap ?: chisel ?: start
        }

        private fun findChisel(): Slot? = inventory.firstOrNull {
            val id = it.item.skyblockId
            id == "CHISEL" || id?.endsWith("_CHISEL") == true
        }

        private fun findTile(item: Item): Slot? = board.firstOrNull {
            it.item.item == item && (it.index to item) !in clickedTiles
        }
    }
}
