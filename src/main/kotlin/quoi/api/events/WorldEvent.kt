package quoi.api.events

import net.minecraft.world.level.chunk.LevelChunk
import quoi.api.events.core.Event
import quoi.api.events.core.UnfilteredEvent

abstract class WorldEvent {
    abstract class Chunk {
        class Load(val chunk: LevelChunk) : Event()
    }

    class Change : UnfilteredEvent()
    abstract class Load {
        class Start : UnfilteredEvent()
    }
}
