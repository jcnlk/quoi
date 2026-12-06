package quoi.module.impl.general.chat.impl

import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket
import quoi.api.events.ChatEvent
import quoi.api.events.core.on
import quoi.module.impl.general.chat.Chat
import quoi.module.settings.group.ToggleableGroup
import quoi.utils.StringUtils.noControlCodes

object AutoDialogue : ToggleableGroup(Chat, "Auto dialogue", desc = "Automatically continues dialogues with NPCs.") {
    private val manualOptions = setOf(
        "[buy tip]",
        "[trade]",
        "[deal.]",
        "[give materials]",
        "[enter time chamber]",
        "[start contest]",
        "[leave]",
        "[the high level]",
        "[❈]", // Geo's gemstone quiz
    )

    init {
        on<ChatEvent.Packet> {
            if (!unformatted.startsWith("Select an option: ")) return@on
            if ("[BARBARIANS] [MAGES]" in unformatted || "🡺" in unformatted) return@on

            val options = text.siblings.filter { it.style.clickEvent is ClickEvent.Custom }
            val first = options.getOrNull(0)?.string.noControlCodes.trim().lowercase()
            val second = options.getOrNull(1)?.string.noControlCodes.trim().lowercase()
            val index = when {
                "here to cause trouble" in first -> {
                    if (second == "[i have a letter of recommendation]") 1 else return@on
                }
                first == "[no]" && second == "[yes]" -> 1
                first == "[chocolate?]" && second == "[caramel?]" -> 1
                first == "[30]" && second == "[40]" -> 1
                first == "[3]" && second == "[4]" -> return@on
                first == "[5,000]" && second == "[26,000]" -> return@on
                first.startsWith("[they go from 0 to ") -> return@on
                first.startsWith("[from first to last they are ") -> return@on
                first.startsWith("[teleport ") -> return@on
                first in manualOptions || (first == "[yes]" && second == "[no]") -> return@on
                else -> 0
            }
            val click = options.getOrNull(index)?.style?.clickEvent as? ClickEvent.Custom ?: return@on
            connection.send(ServerboundCustomClickActionPacket(click.id, click.payload))
        }
    }
}
