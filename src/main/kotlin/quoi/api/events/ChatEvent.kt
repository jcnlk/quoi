package quoi.api.events

import net.minecraft.network.chat.Component
import quoi.api.events.core.CancellableEvent

abstract class ChatEvent {
    class Receive(val message: String, val text: Component, val id: Int) : CancellableEvent()
    class Packet(val message: String, val unformatted: String, val text: Component) : CancellableEvent()
    class Sent(val message: String, val isCommand: Boolean) : CancellableEvent()
    class ActionBar(val message: String, val text: Component) : CancellableEvent()
}
