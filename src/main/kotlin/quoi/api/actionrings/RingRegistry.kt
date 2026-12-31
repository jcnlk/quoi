package quoi.api.actionrings

import quoi.api.actionrings.rings.AlignRing
import quoi.api.actionrings.rings.CommandRing
import quoi.api.actionrings.rings.EdgeJumpRing
import quoi.api.actionrings.rings.EdgeSneakRing
import quoi.api.actionrings.rings.EtherwarpRing
import quoi.api.actionrings.rings.JumpRing
import quoi.api.actionrings.rings.RotateRing
import quoi.api.actionrings.rings.SneakRing
import quoi.api.actionrings.rings.StopRing
import quoi.api.actionrings.rings.SwapRing
import quoi.api.actionrings.rings.TimerRing
import quoi.api.actionrings.rings.UseItemRing
import quoi.api.actionrings.rings.WalkRing
import quoi.config.ConfigSystem
import quoi.config.TypeName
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
