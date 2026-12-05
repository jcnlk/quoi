package quoi.api.events

import quoi.api.events.core.CancellableEvent
import quoi.api.input.Mouse

abstract class MouseEvent {
    class Click(val button: Int, val state: Boolean) : CancellableEvent() {
        val key get() = Mouse.key(button)
    }

    class Scroll(val horizontal: Double, val vertical: Double) : CancellableEvent()
    class Move(val mx: Double, val my: Double) : CancellableEvent()
}
