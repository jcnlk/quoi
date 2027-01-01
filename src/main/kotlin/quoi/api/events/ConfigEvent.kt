package quoi.api.events

import quoi.api.events.core.Event

abstract class ConfigEvent {
    /**
     * Posted after another config profile was applied
     */
    class Switch : Event()
}
