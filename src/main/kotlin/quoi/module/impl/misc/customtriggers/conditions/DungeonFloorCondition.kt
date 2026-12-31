package quoi.module.impl.misc.customtriggers.conditions

import quoi.api.abobaui.elements.ElementScope
import quoi.api.skyblock.dungeon.Dungeon
import quoi.api.skyblock.dungeon.enums.Floor
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.TriggerContext
import quoi.module.impl.misc.customtriggers.choiceField

@TypeName("dungeon_floor")
class DungeonFloorCondition(var floor: Floor = Floor.F7) : TriggerCondition() {
    override fun matches(ctx: TriggerContext) = Dungeon.inDungeons && Dungeon.floor == floor
    override fun displayString() = "Dungeon floor: ${floor.name}"
    override fun invertedString() = "Not on floor ${floor.name}"
    override fun ElementScope<*>.draw() = choiceField("Floor", { floor }, Floor.entries) { floor = it }
}
