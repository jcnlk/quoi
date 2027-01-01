package quoi.api.skyblock.dungeon.terminals

import net.minecraft.network.protocol.game.ClientboundContainerClosePacket
import net.minecraft.network.protocol.game.ServerboundAttackPacket
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket
import net.minecraft.network.protocol.game.ServerboundInteractPacket
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.inventory.ChestMenu
import quoi.QuoiMod.mc
import quoi.annotations.Init
import quoi.api.events.*
import quoi.api.events.core.*
import quoi.utils.StringUtils.noControlCodes
import quoi.utils.skyblock.player.container.ContainerUtils

/**
 * modified NoammAddons (CC0-1.0)
 * author: Noamm9
 * original: https://github.com/Noamm9/NoammAddons/blob/5dff2334228c6cc78ebace0167052395ee192687/src/main/kotlin/com/github/noamm9/features/impl/floor7/terminals/TerminalListener.kt
 *
 * Tracks terminal metadata and interactions with unopened terminals
 */
@Init
object TerminalUtils : EventListener {
    var current: Terminal? = null
        private set

    val inTerminal: Boolean get() = current != null

    var interactCooldown = 0
        private set

    private var container: ContainerUtils.OpenContainer? = null

    init {
        on<ContainerEvent.Open>(Priority.HIGH) { opened(container) }
        on<ContainerEvent.Items>(Priority.HIGH) {
            loaded(
                container,
                EventDispatcher.totalTicks,
                System.currentTimeMillis()
            )
        }
        on<PacketEvent.ReceivedPost, ClientboundContainerClosePacket>(Priority.HIGH) {
            if (inTerminal) once<TickEvent.End> { reset() }
        }
        on<PacketEvent.Sent, ServerboundContainerClosePacket>(Priority.LOWEST) { if (inTerminal) reset() }
        on<PacketEvent.Sent, ServerboundInteractPacket>(Priority.LOWEST) {
            if (blocksInteract(packet.entityId)) cancel()
        }
        on<PacketEvent.Sent, ServerboundAttackPacket>(Priority.LOWEST) {
            if (blocksInteract(packet.entityId)) cancel()
        }
        on<TickEvent.Server> { if (interactCooldown > 0) interactCooldown-- }
        on<WorldEvent.Change>(Priority.HIGH) { reset() }
    }

    internal fun opened(open: ContainerUtils.OpenContainer) {
        reset()
        val title = open.title.noControlCodes
        val type = TerminalType.fromTitle(title) ?: return
        val menu = open.menu as? ChestMenu ?: return
        if (menu.rowCount * 9 != type.slotCount) return
        val terminal = Terminal(type, title, menu.containerId)
        container = open
        current = terminal
        TerminalEvent.Open(terminal).post()
    }

    internal fun loaded(open: ContainerUtils.OpenContainer, tick: Int, now: Long) {
        val terminal = current ?: return
        if (container !== open || terminal.fullyOpened) return
        terminal.loaded(tick, now)
        TerminalEvent.Open.Full(terminal).post()
    }

    private fun blocksInteract(id: Int): Boolean {
        val entity = mc.level?.getEntity(id) as? ArmorStand ?: return false
        return interact(entity.displayName.string.noControlCodes)
    }

    internal fun interact(name: String): Boolean {
        if (name != "Inactive Terminal") return false
        if (interactCooldown > 0 || inTerminal) return true
        interactCooldown = 15 // TODO: maybe use different cooldown idk (surely term aura delay would work)
        return false
    }

    private fun reset() {
        val terminal = current ?: return
        current = null
        container = null
        terminal.clear()
        TerminalEvent.Close(terminal).post()
    }
}
