package quoi.module.impl.misc.dojo.impl

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import quoi.api.abobaui.dsl.ms
import quoi.api.animations.Animation
import quoi.api.events.BlockEvent
import quoi.api.events.core.on
import quoi.api.events.core.wait
import quoi.module.impl.misc.dojo.Dojo
import quoi.module.impl.misc.dojo.DojoType
import quoi.module.settings.group.ToggleableGroup
import quoi.utils.addVec
import quoi.utils.center
import quoi.utils.getDirection
import quoi.utils.skyblock.player.MovementUtils.fullStop
import quoi.utils.skyblock.player.MovementUtils.moveTo
import quoi.utils.skyblock.player.RotationUtils.rotateSmoothly

// parkour shit, kinda rng but good enough for 2-3k

// todo fix it randomly stopping
object Swiftness : ToggleableGroup(Dojo, "Swiftness", area = DojoType.SWIFTNESS, subarea = "dojo arena") {
    private val fullStop by switch(
        "Full stop",
        desc = "Fully stops after walking."
    ) // doesn't really change anything lowkey
    private val magicNumber by slider(
        "Magic number",
        0.3,
        0.0,
        0.5,
        0.05,
        desc = "Adjust it and maybe it will suck less."
    )
    private val magicNumber2 by slider(
        "Magic number 2",
        9,
        4,
        9,
        0.5,
        desc = "Adjust it and maybe it will suck less 2."
    ) // todo maybe get rid of these and fucking improve moveto.
    private val speed by slider(
        "Rotation speed",
        150,
        0,
        300,
        50,
        desc = "Lower = better but less legit looking idk",
        unit = "ms"
    )
    private val style by selector("Style", Animation.Style.Linear, desc = "Rotation style")

    private val blocks = ArrayDeque<Vec3>()
    private var walk: Job? = null

    private val centre = BlockPos(-207, 99, -598)

    init {
        on<BlockEvent.Update> {
            if (updated.block != Blocks.WOOL.lime()) return@on

            if (pos == centre) return@on

            val target = pos.center.addVec(y = 0.5)

            if (blocks.contains(target)) return@on

            blocks.add(target)
            if (walk?.isActive != true) walk = asyncScope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    walkBlocks()
                } finally {
                    blocks.clear()
                }
            }
        }
    }

    private suspend fun walkBlocks() {
        while (blocks.isNotEmpty()) {
            if (!player.onGround()) {
                wait(1)
                continue
            }

            val pos = blocks.removeFirst()
            val dir = pos.subtract(player.position()).normalize()
            val to = pos.add(dir.scale(magicNumber))

            if (player.blockPosition().center.distanceToSqr(pos) > magicNumber2) {
                val direction = getDirection(pos).withPitch(90)
                asyncScope.launch { player.rotateSmoothly(direction, speed.ms, style = style.selected) }
            }

            player.moveTo(to)
            // runs until the next walk replaces it, so it has to start before that
            if (fullStop) asyncScope.launch(start = CoroutineStart.UNDISPATCHED) { player.fullStop() }
        }
    }
}
