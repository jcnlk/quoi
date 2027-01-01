package quoi.module.impl.mining

import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.monster.Creeper
import quoi.api.colour.Colour
import quoi.api.colour.withAlpha
import quoi.api.events.EntityEvent
import quoi.api.events.RenderEvent
import quoi.api.events.core.on
import quoi.api.skyblock.location.Island
import quoi.module.Module
import quoi.module.trackEntities
import quoi.utils.EntityUtils.interpolatedBox

object GhostESP : Module(
    "Ghost ESP",
    area = Island.DwarvenMines,
    subarea = "The Mist"
) {
    private val hideGhost by switch("Hide Ghost")

    private val highlight = highlight(
        colour = Colour.RGB(0, 200, 200),
        fillColour = Colour.RGB(0, 200, 200).withAlpha(0.5f),
    )

    private val ghosts = trackEntities<Creeper> { it.isInvisible && it.isPowered && it.health != 20f }

    init {
        on<EntityEvent.ForceGlow> {
            if (!hideGhost && entity in ghosts && entity.isInMist) highlight.draw(this)
        }

        on<RenderEvent.Entity> {
            if (hideGhost && entity in ghosts && entity.isInMist) cancel()
        }

        on<RenderEvent.World> {
            ghosts.forEach { if (it.isInMist) highlight.draw(ctx, it.interpolatedBox) }
        }
    }

    private val Entity.isInMist get() = y in 76.0..100.0
}
