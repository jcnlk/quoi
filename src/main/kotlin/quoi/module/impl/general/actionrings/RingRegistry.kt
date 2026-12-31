package quoi.module.impl.general.actionrings

import quoi.config.ConfigSystem
import quoi.config.TypeName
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
import kotlin.reflect.full.createInstance
import kotlin.reflect.full.findAnnotation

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

    val entries: List<Pair<String, () -> ActionRing>> by lazy {
        ringClasses.map { kClass ->
            val name = kClass.findAnnotation<TypeName>()?.value ?: error("${kClass.simpleName} needs @TypeName")
            name to { kClass.createInstance() }
        }
    }

    val types: List<String> by lazy { entries.map { it.first } }

    fun create(type: String): ActionRing? = entries.firstOrNull { it.first.equals(type, true) }?.second?.invoke()

    fun copy(ring: ActionRing): ActionRing =
        ConfigSystem.gson.fromJson(ConfigSystem.gson.toJson(ring, ActionRing::class.java), ActionRing::class.java)
}
