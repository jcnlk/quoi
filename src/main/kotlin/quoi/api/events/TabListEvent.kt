package quoi.api.events

import net.minecraft.network.chat.Component
import quoi.api.events.core.Event

abstract class TabListEvent {
    /**
     * @param lines all lines whose text or colour changed
     */
    class Update(val lines: List<Component>) : Event()
}
