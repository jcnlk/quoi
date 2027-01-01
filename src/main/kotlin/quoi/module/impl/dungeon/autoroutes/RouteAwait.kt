package quoi.module.impl.dungeon.autoroutes

import com.google.gson.annotations.JsonAdapter
import quoi.api.vec.MutableVec3
import quoi.config.TypeNamed

@JsonAdapter(RouteAwaitAdapter::class)
abstract class RouteAwait : TypeNamed {

    abstract fun check(pos: MutableVec3, node: RouteNode): Boolean

    open fun reset() {}

    open fun onSecret() {}
}
