package quoi.module.impl.dungeon.autoroutes.awaits

import quoi.api.vec.MutableVec3
import quoi.config.TypeName
import quoi.module.impl.dungeon.autoroutes.RouteAwait
import quoi.module.impl.dungeon.autoroutes.RouteNode
import quoi.module.impl.dungeon.autoroutes.nodes.EtherwarpNode

@TypeName("raycast")
class RaycastAwait : RouteAwait() {
    override fun check(pos: MutableVec3, node: RouteNode): Boolean {
        if (node !is EtherwarpNode) return true
        val ether = node.raycast(pos)
        return ether.succeeded && ether.pos != null
    }
}
