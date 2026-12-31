package quoi.module.impl.dungeon.autoroutes

import quoi.config.TypeName
import quoi.module.impl.dungeon.autoroutes.awaits.RaycastAwait
import quoi.module.impl.dungeon.autoroutes.awaits.SecretAwait
import quoi.module.impl.dungeon.autoroutes.nodes.BoomNode
import quoi.module.impl.dungeon.autoroutes.nodes.BreakerNode
import quoi.module.impl.dungeon.autoroutes.nodes.EtherwarpNode
import quoi.module.impl.dungeon.autoroutes.nodes.RotateNode
import quoi.module.impl.dungeon.autoroutes.nodes.UseItemNode
import kotlin.error
import kotlin.reflect.full.createInstance
import kotlin.reflect.full.findAnnotation

object RouteRegistry {
    val registeredNodeTypes = listOf(
        RotateNode::class,
        BoomNode::class,
        BreakerNode::class,
        UseItemNode::class,
        EtherwarpNode::class
    )

    val awaitTypes = listOf(
        SecretAwait::class,
        RaycastAwait::class
    )

    val nodeEntries by lazy { getNodeEntries() }
    val nodeTypes by lazy { nodeEntries.map { it.first } }

    @JvmName("getNodeEntries_")
    private fun getNodeEntries(): List<Pair<String, () -> RouteNode>> = registeredNodeTypes.map { kClass ->
        val name = kClass.findAnnotation<TypeName>()?.value ?: error("this should never happen")
        val instance = {
            runCatching {
                kClass.createInstance()
            }.getOrNull() ?: error("no good. ensure all constructors have default params (x: Int = 0, etc)")
        }
        name to instance
    }
}
