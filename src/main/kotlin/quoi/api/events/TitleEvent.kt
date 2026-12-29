package quoi.api.events

import quoi.api.events.core.Event

// also posted if another mod cancels the packet
class TitleEvent(val unformatted: String) : Event()
