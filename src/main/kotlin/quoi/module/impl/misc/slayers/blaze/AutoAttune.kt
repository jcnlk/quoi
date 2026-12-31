//~ swing_packet

package quoi.module.impl.misc.slayers.blaze

import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.minecraft.network.protocol.game.ServerboundSwingPacket
import net.minecraft.world.InteractionHand
import quoi.api.events.*
import quoi.api.events.core.on
import quoi.api.events.core.wait
import quoi.module.impl.misc.slayers.QuestState
import quoi.module.settings.group.ToggleableGroup
import quoi.utils.skyblock.item.ItemUtils.getCleanLore
import quoi.utils.skyblock.player.PlayerUtils.rightClick
import quoi.utils.skyblock.player.SwapManager

object AutoAttune : ToggleableGroup(BlazeSlayer, "Auto attune", area = QuestState.KILLING) {
    private var swapJob: Job? = null
    private val pendingAttunements = mutableMapOf<String, Pair<Attunement, Long>>()

    init {
        on<PacketEvent.Sent, ServerboundSwingPacket> {
            //? if <26.3
            if (packet.hand != InteractionHand.MAIN_HAND) return@on
            if (swapJob?.isActive == true) return@on
            if (BlazeSlayer.attune == null) return@on

            swapJob = asyncScope.launch {
                wait(1)
                val attunement = BlazeSlayer.attune ?: return@launch
                val result = SwapManager.swapById(*attunement.daggers)

                if (!result.success) return@launch

                val attuned = player.mainHandItem.getCleanLore()
                    .firstOrNull { it.startsWith("Attuned: ") }
                    ?.removePrefix("Attuned: ")
                    ?.trim()
                    ?.uppercase()

                val family = attunement.daggers.first()
                val now = System.currentTimeMillis()
                pendingAttunements[family]?.let { (expected, clickedAt) ->
                    if (attuned != expected.name && now - clickedAt < 1_000L) return@launch
                    pendingAttunements.remove(family)
                }

                if (attuned != attunement.name) {
                    pendingAttunements[family] = attunement to now
                    player.rightClick()
                }
            }
        }

        on<ChatEvent.Packet> {
            if (unformatted.startsWith("Strike using the") ||
                unformatted.startsWith("Your hit was reduced by Hellion Shield!")
            ) cancel()
        }
    }
}
