package quoi.api.events

import quoi.api.events.core.UnfilteredEvent
import quoi.api.skyblock.location.Area
import quoi.api.skyblock.location.Island

abstract class AreaEvent {
    /**
     * Posted when something an [Area] depends on changed, like the island, floor or room.
     * Everything is already set by then, the more specific events follow.
     *
     * Dungeon state that is reset by a [WorldEvent.Change] isn't announced again.
     */
    class Update : UnfilteredEvent()

    class Main(val area: Island?) : UnfilteredEvent()
    class Sub(val subarea: String?) : UnfilteredEvent()
}
