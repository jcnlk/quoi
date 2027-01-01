package quoi.module.impl.general.actionrings

import quoi.config.ConfigSystem
import quoi.config.TypeNameAdapter
import quoi.config.typedEntries
import quoi.module.impl.general.actionrings.rings.AlignRing
import quoi.module.impl.general.actionrings.rings.CommandRing
import quoi.module.impl.general.actionrings.rings.EdgeJumpRing
import quoi.module.impl.general.actionrings.rings.EdgeSneakRing
import quoi.module.impl.general.actionrings.rings.EtherwarpRing
import quoi.module.impl.general.actionrings.rings.JumpRing
import quoi.module.impl.general.actionrings.rings.RotateRing
import quoi.module.impl.general.actionrings.rings.SneakRing
import quoi.module.impl.general.actionrings.rings.StopRing
import quoi.module.impl.general.actionrings.rings.SwapRing
import quoi.module.impl.general.actionrings.rings.TimerRing
import quoi.module.impl.general.actionrings.rings.UseItemRing
import quoi.module.impl.general.actionrings.rings.WalkRing

object RingRegistry {
    val ringClasses = listOf(
        WalkRing::class,
        JumpRing::class,
        EdgeJumpRing::class,
        StopRing::class,
        RotateRing::class,
        AlignRing::class,
        UseItemRing::class,
        CommandRing::class,
        SneakRing::class,
        EdgeSneakRing::class,
        SwapRing::class,
        EtherwarpRing::class,
        TimerRing::class,
    )

    val entries by lazy { typedEntries<ActionRing>(ringClasses) }

    val types: List<String> by lazy { entries.map { it.first } }

    fun create(type: String): ActionRing? = entries.firstOrNull { it.first.equals(type, true) }?.second?.invoke()

    fun copy(ring: ActionRing): ActionRing =
        ConfigSystem.gson.fromJson(ConfigSystem.gson.toJson(ring, ActionRing::class.java), ActionRing::class.java)
}

class ActionRingAdapter : TypeNameAdapter({ RingRegistry.ringClasses })
