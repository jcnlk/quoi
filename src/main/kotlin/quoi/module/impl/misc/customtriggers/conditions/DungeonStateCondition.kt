package quoi.module.impl.misc.customtriggers.conditions

import quoi.api.abobaui.elements.ElementScope
import quoi.api.skyblock.dungeon.Dungeon
import quoi.api.skyblock.dungeon.terminals.TerminalUtils
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.TriggerContext
import quoi.module.impl.misc.customtriggers.choiceField

@TypeName("dungeon_state")
class DungeonStateCondition(var state: State = State.IN_DUNGEON) : TriggerCondition() {
    enum class State(val label: String, val inverted: String) {
        IN_DUNGEON("In dungeon", "Not in a dungeon"),
        CLEAR("In clear", "Not in clear"),
        BOSS("In boss", "Not in boss"),
        TERMINAL("In terminal", "Not in a terminal"),
        DEAD("Player is dead", "Player is not dead"),
    }

    override fun matches(ctx: TriggerContext) = when (state) {
        State.IN_DUNGEON -> Dungeon.inDungeons
        State.CLEAR -> Dungeon.inClear
        State.BOSS -> Dungeon.inBoss
        State.TERMINAL -> TerminalUtils.inTerminal
        State.DEAD -> Dungeon.inDungeons && Dungeon.isDead
    }

    override fun displayString() = state.label
    override fun invertedString() = state.inverted
    override fun ElementScope<*>.draw() = choiceField("State", { state }, State.entries, { it.label }) { state = it }
}
