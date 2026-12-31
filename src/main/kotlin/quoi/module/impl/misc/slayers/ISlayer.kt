package quoi.module.impl.misc.slayers

import net.minecraft.world.entity.LivingEntity
import quoi.api.colour.Colour

interface ISlayer {
    val entitiesForRender: List<Pair<LivingEntity, Colour?>>
        get() = emptyList()

    val debugString: String
        get() = ""
}
