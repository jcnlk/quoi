package quoi.utils

import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket
import quoi.annotations.Init
import quoi.api.events.PacketEvent
import quoi.api.events.TabListEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.Priority
import quoi.api.events.core.on
import java.util.UUID

/**
 * Reads the tab list packets and posts a [TabListEvent.Update] for every change
 */
@Init
object TabListUtils : EventListener {
    private val texts = mutableMapOf<UUID, Component>()

    /**
     * Every line of the current world in no particular order
     */
    val lines: Collection<Component> get() = texts.values

    init {
        on<WorldEvent.Change>(Priority.HIGHEST) { texts.clear() }

        on<PacketEvent.ReceivedPost, ClientboundPlayerInfoUpdatePacket>(Priority.HIGHEST) {
            if (packet.actions().none {
                    it == ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER ||
                        it == ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME
                }
            ) return@on

            val changed = packet.entries().mapNotNull { entry ->
                entry.displayName?.takeIf { texts.put(entry.profileId, it) != it }
            }
            if (changed.isNotEmpty()) TabListEvent.Update(changed).post()
        }

        on<PacketEvent.ReceivedPost, ClientboundPlayerInfoRemovePacket> {
            packet.profileIds.forEach(texts::remove)
        }
    }
}
