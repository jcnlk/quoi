package quoi.module.impl.misc.customtriggers.triggers

import quoi.api.abobaui.elements.ElementScope
import quoi.api.skyblock.dungeon.dragons.WitherDragon
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.TriggerContext
import quoi.module.impl.misc.customtriggers.choiceField
import quoi.module.impl.misc.customtriggers.settingRow

/**
 * Matches a Master Mode 7 dragon spawning or dying, optionally of one [dragon].
 */
@TypeName("dragon")
class DragonTrigger(var spawned: Boolean = true, var dragon: WitherDragon? = null) : Trigger {
    override val eventKind get() = TriggerContext.Kind.DRAGON
    override fun matches(ctx: TriggerContext): Boolean {
        if (ctx !is TriggerContext.Dragon || ctx.spawned != spawned) return false
        if (dragon != null && ctx.dragon != dragon) return false
        ctx.data["%dragon%"] = ctx.dragon.name
        return true
    }

    override fun displayString() = "${dragon?.name ?: "Dragon"} ${if (spawned) "spawned" else "killed"}"

    override fun ElementScope<*>.draw() = settingRow(
        { choiceField("When", { spawned }, listOf(true, false), { if (it) "Spawned" else "Killed" }) { spawned = it } },
        {
            choiceField("Dragon", {
                dragon
            }, listOf(null) + WitherDragon.entries, { it?.name ?: "Any" }) { dragon = it }
        },
    )
}
