package quoi.module.impl.dungeon.autoroutes

import quoi.config.TypeNameAdapter
import quoi.config.typedEntries
import quoi.module.impl.dungeon.autoroutes.awaits.RaycastAwait
import quoi.module.impl.dungeon.autoroutes.awaits.SecretAwait
import quoi.module.impl.dungeon.autoroutes.nodes.BoomNode
import quoi.module.impl.dungeon.autoroutes.nodes.BreakerNode
import quoi.module.impl.dungeon.autoroutes.nodes.EtherwarpNode
import quoi.module.impl.dungeon.autoroutes.nodes.RotateNode
import quoi.module.impl.dungeon.autoroutes.nodes.UseItemNode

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

    val nodeEntries by lazy { typedEntries<RouteNode>(registeredNodeTypes) }
    val nodeTypes by lazy { nodeEntries.map { it.first } }
}

class RouteNodeAdapter : TypeNameAdapter({ RouteRegistry.registeredNodeTypes })

class RouteAwaitAdapter : TypeNameAdapter({ RouteRegistry.awaitTypes })
