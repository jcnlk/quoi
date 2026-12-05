package quoi.api.events

import quoi.api.events.core.CancellableEvent
import quoi.api.events.core.Event
import quoi.api.input.Mouse
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.world.inventory.ContainerInput

abstract class GuiEvent {
    class Open(val screen: Screen) : CancellableEvent() {
        class Post(val screen: Screen) : CancellableEvent()
    }

    class Close(val screen: Screen) : CancellableEvent()

    class Removed(val screen: Screen) : Event()

    class Click(val screen: Screen, val mx: Double, val my: Double, val button: Int, val state: Boolean) :
        CancellableEvent() {
        val key get() = Mouse.key(button)
    }

    abstract class Key {
        class Press(val screen: Screen, val key: Int) : CancellableEvent()
        class Release(val screen: Screen, val key: Int) : CancellableEvent()
    }

    class Char(val screen: Screen, val char: kotlin.Char) : CancellableEvent()

    class Draw(val screen: Screen, val ctx: GuiGraphicsExtractor, val mx: Int, val my: Int) : CancellableEvent()
    class DrawPost(val screen: Screen, val ctx: GuiGraphicsExtractor, val mx: Int, val my: Int) : Event()
    class DrawBackground(val screen: Screen, val ctx: GuiGraphicsExtractor, val mx: Int, val my: Int) :
        CancellableEvent() {
        class Post(val screen: Screen, val ctx: GuiGraphicsExtractor) : Event()
    }

    abstract class Slot {
        class Click(
            val screen: Screen,
            val slot: net.minecraft.world.inventory.Slot,
            val slotId: Int,
            val button: Int,
            val actionType: ContainerInput
        ) : CancellableEvent()

        class Draw(val screen: Screen, val ctx: GuiGraphicsExtractor, val slot: net.minecraft.world.inventory.Slot) :
            CancellableEvent()
    }

    class DrawTooltip(val screen: Screen, val ctx: GuiGraphicsExtractor, val mouseX: Int, val mouseY: Int) :
        CancellableEvent()
}
