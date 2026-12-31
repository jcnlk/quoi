package quoi.module.impl.misc.customtriggers.conditions

import quoi.api.abobaui.dsl.*
import quoi.api.abobaui.elements.ElementScope
import quoi.api.skyblock.location.Island
import quoi.api.skyblock.location.Location
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.*

@TypeName("location")
class LocationCondition(var island: Island = Island.Hub, var subarea: String = "") : TriggerCondition() {
    override fun matches(ctx: TriggerContext) = island.inArea() &&
        (subarea.isBlank() || Location.subarea?.subareaName()?.equals(subarea.subareaName(), true) == true)

    override fun displayString() = "In ${island.displayName}${if (subarea.isBlank()) "" else ": $subarea"}"
    override fun invertedString() = "Not in ${island.displayName}${if (subarea.isBlank()) "" else ": $subarea"}"
    override fun ElementScope<*>.draw() = settingRow(
        { choiceField("Island", { island }, Island.entries, { it.displayName }) { island = it } },
        { textField("Subarea (optional)", subarea) { subarea = it } }
    )
}
