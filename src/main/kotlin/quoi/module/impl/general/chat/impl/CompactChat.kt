package quoi.module.impl.general.chat.impl

import net.minecraft.network.chat.Component
import net.minecraft.util.Util
import quoi.QuoiMod
import quoi.api.commands.internal.BaseCommand
import quoi.api.events.ChatEvent
import quoi.api.events.ServerEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.Priority
import quoi.api.events.core.on
import quoi.module.impl.general.chat.Chat
import quoi.module.settings.group.ToggleableGroup
import quoi.utils.ChatUtils
import quoi.utils.ChatUtils.literal
import quoi.utils.ChatUtils.modMessage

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

    internal class RecentMessage(val count: Int, val lastTime: Long, var line: Component)

    private val chatList = linkedMapOf<String, RecentMessage>()

    @JvmField val insertingLine = ScopedValue.newInstance<Component>()

    init {
        BaseCommand("clearchat") {
            mc.gui.hud.chat.clearMessages(false)
            chatList.clear()
            modMessage("Cleared chat.")
        }.register()

        QuoiMod.on<TickEvent.End>(Priority.LOWEST) {
            if (chatList.isEmpty()) return@on

            val cutoff = Util.getMillis() - compactWindowMillis
            val entries = chatList.values.iterator()
            while (entries.hasNext() && entries.next().lastTime <= cutoff) {
                entries.remove()
            }
        }

        QuoiMod.on<ServerEvent.Disconnect> { chatList.clear() }

        on<ChatEvent.Receive>(Priority.LOWEST) {
            if (id != 0) return@on

            val msg = this.message.trim()
            if (msg.all { it == '-' || it == '=' || it == '▬' }) return@on

            val now = Util.getMillis()
            val previous = chatList[msg]?.takeIf { now - it.lastTime < compactWindowMillis }
            val entry = RecentMessage((previous?.count ?: 0) + 1, now, previous?.line ?: text)
            chatList.putLast(msg, entry)
            if (previous == null) return@on

            cancel()
            mc.schedule {
                if (chatList[msg] !== entry) return@schedule
                val scrollBefore = mc.gui.hud.chat.chatScrollbarPos
                ChatUtils.removeLines { it.content() === entry.line }
                entry.line = text.copy().append(literal(" &7(${entry.count})"))
                ScopedValue.where(insertingLine, entry.line).run { mc.gui.hud.chat.addClientSystemMessage(entry.line) }
                mc.gui.hud.chat.chatScrollbarPos = scrollBefore
            }
        }
    }
}
