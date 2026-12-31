package quoi.api.events

import quoi.api.events.core.CancellableEvent
import quoi.api.events.core.Event
import quoi.api.input.MutableInput
import net.minecraft.world.entity.player.Input as ClientInput

abstract class KeyEvent {
    class Press(val key: Int, val modifiers: Int) : CancellableEvent()
    class Release(val key: Int, val modifiers: Int) : CancellableEvent()

    /**
     * Posted every tick for the movement keys. Change [input] to walk, jump or sneak
     */
    class Input(val clientInput: ClientInput, var input: MutableInput) : Event()

    /**
     * Posted every tick while no screen is open. Change [attack] and [use] to hold or release those keys
     */
    class Hold(var attack: Boolean, var use: Boolean) : Event()
}
