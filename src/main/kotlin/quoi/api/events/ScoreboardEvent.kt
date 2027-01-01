package quoi.api.events

import quoi.api.events.core.Event

abstract class ScoreboardEvent {
    /**
     * Posted when the prefix or suffix of [team] changed, which Hypixel uses for the sidebar lines
     */
    class Line(val team: String, val text: String) : Event()
}
