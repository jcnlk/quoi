package quoi.module.impl.general.chat.impl

import net.minecraft.util.Util
import quoi.QuoiMod
import quoi.api.events.ChatEvent
import quoi.api.events.ServerEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.Priority
import quoi.api.events.core.on
import quoi.module.impl.general.chat.Chat
import quoi.module.settings.group.ToggleableGroup
import quoi.utils.ChatUtils
import quoi.utils.ChatUtils.add
import quoi.utils.ChatUtils.literal
import quoi.utils.Scheduler

object CompactChat : ToggleableGroup(
    Chat,
    "Compact chat",
    desc = "Compacts message duplicates."
) {
    private val compactTime by slider(
        "Compact time",
        60,
        5,
        120,
        desc = "Time until compact chat no longer compacts the same message.",
        unit = "s"
    )

    private val compactWindowMillis get() = compactTime * 1000L

    val chatList = linkedMapOf<String, Pair<Int, Long>>()

    init {
        QuoiMod.on<TickEvent.End>(Priority.LOWEST) {
            if (chatList.isEmpty()) return@on

            val cutoff = Util.getMillis() - compactWindowMillis
            val entries = chatList.values.iterator()
            while (entries.hasNext() && entries.next().second <= cutoff) {
                entries.remove()
            }
        }

        QuoiMod.on<ServerEvent.Disconnect> { chatList.clear() }

        on<ChatEvent.Receive>(Priority.LOWEST) {
            if (id != 0) return@on

            val msg = this.message.trim()
            if (msg.all { it == '-' || it == '=' || it == '▬' }) return@on

            val now = Util.getMillis()
            val previous = chatList[msg]?.takeIf { now - it.second < compactWindowMillis }
            chatList.putLast(msg, Pair((previous?.first ?: 0) + 1, now))
            if (previous == null) return@on

            cancel()
            val id = msg.hashCode()

            Scheduler.scheduleTask {
                val count = chatList[msg]?.first ?: return@scheduleTask
                val scrollBefore = mc.gui.hud.chat.chatScrollbarPos
                ChatUtils.removeLines(id, msg)
                mc.gui.hud.chat.add(text.copy().append(literal(" &7($count)")), id)
                mc.gui.hud.chat.chatScrollbarPos = scrollBefore
            }
        }
    }
}
