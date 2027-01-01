package quoi.module.impl.misc.slayers

import quoi.api.events.core.Event

abstract class SlayerEvent {
    class State(val old: QuestState, val new: QuestState) : Event()
}
