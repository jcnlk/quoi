package quoi.module.impl.dungeon.autoroutes.awaits

import quoi.api.vec.MutableVec3
import quoi.config.TypeName
import quoi.module.impl.dungeon.autoroutes.RouteAwait
import quoi.module.impl.dungeon.autoroutes.RouteNode

@TypeName("secret")
class SecretAwait(var amount: Int = 1) : RouteAwait() {

    @Transient
    var current = 0

    override fun check(pos: MutableVec3, node: RouteNode): Boolean {
        return current >= amount
    }

    override fun reset() {
        current = 0
    }

    override fun onSecret() {
        current++
    }
}
