package quoi.module.impl.misc.dojo.impl

import net.minecraft.world.entity.monster.skeleton.WitherSkeleton
import net.minecraft.world.item.Items
import net.minecraft.world.phys.Vec3
import quoi.api.ServerInfo
import quoi.api.abobaui.dsl.ms
import quoi.api.events.RenderEvent
import quoi.api.events.TickEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.on
import quoi.module.impl.misc.dojo.Dojo
import quoi.module.impl.misc.dojo.Dojo.centre
import quoi.module.impl.misc.dojo.DojoType
import quoi.module.settings.Setting.Companion.json
import quoi.module.settings.UIComponent.Companion.childOf
import quoi.module.settings.group.ToggleableGroup
import quoi.utils.EntityUtils.getEntities
import quoi.utils.EntityUtils.helmet
import quoi.utils.EntityUtils.interpolatedBox
import quoi.utils.getDirection
import quoi.utils.skyblock.player.MovementUtils.moveTo
import quoi.utils.skyblock.player.MovementUtils.moving
import quoi.utils.skyblock.player.PlayerUtils.at
import quoi.utils.skyblock.player.RotationUtils.rotateSmoothly

object Control : ToggleableGroup(Dojo, "Control", subarea = "dojo arena") {
    private val highlight by switch("Highlight correct")
    private val style = highlight(glow = false).childOf(::highlight)

    private val aim by switch("Auto aim")
    private val usePing by switch("Use ping").childOf(::aim)
    private val offsetTicks by slider(
        "Offset ticks",
        5,
        -10,
        10,
        1,
        desc = "Fixed lead or adjustment to the average ping in ticks. Total lead is limited to 0–20 ticks.",
        unit = "t"
    ).json("Control.Prediction ticks").childOf(::aim)
    private val keep by switch("Keep in centre")

    private var lastRot = 0L
    private var target: Target? = null

    init {
        on<TickEvent.End> {
            if (keep && !moving() && !player.at(centre)) {
                player.moveTo(centre)
            }

            // ignore mobs on the centre platform
            val candidates = getEntities<WitherSkeleton>(centre, radius = 25.0) {
                it.isAlive && it.helmet.item != Items.REDSTONE_BLOCK &&
                    distanceFromCentreSqr(it) >= 8.0 * 8.0
            }
            val previous = target?.skeleton
            val skeleton = previous?.takeIf { it in candidates } ?: candidates.maxByOrNull(::distanceFromCentreSqr)
            if (skeleton == null) {
                target = null
                return@on
            }

            val changed = skeleton !== previous
            val offset = if (changed) Vec3.ZERO else {
                // the round trip covers incoming positions and outgoing rotations
                val pingTicks = if (usePing) ServerInfo.averagePing / 50.0 else 0.0
                val lead = (offsetTicks + pingTicks).coerceIn(0.0, 20.0)
                skeleton.position().subtract(skeleton.oldPosition()).multiply(lead, 1.0, lead)
            }
            target = Target(skeleton, offset)

            if (!aim) return@on
            val currentTime = System.currentTimeMillis()
            if (!changed && currentTime - lastRot <= 40) return@on
            lastRot = currentTime

            val dir = getDirection(skeleton.position().add(offset).add(0.0, 1.5, 0.0))
            player.rotateSmoothly(dir, 150.ms)
        }

        on<RenderEvent.World> {
            val (skeleton, offset) = target ?: return@on
            if (highlight && skeleton.isAlive && skeleton.helmet.item != Items.REDSTONE_BLOCK) {
                style.draw(ctx, skeleton.interpolatedBox.move(offset))
            }
        }

        on<WorldEvent.Change> { onDisable() }
    }

    private fun distanceFromCentreSqr(skeleton: WitherSkeleton) =
        skeleton.position().subtract(centre).horizontalDistanceSqr()

    override fun onDisable() {
        target = null
        lastRot = 0L
    }

    override val running: Boolean
        get() = super.running && Dojo.dojoType == DojoType.CONTROL

    private data class Target(val skeleton: WitherSkeleton, val offset: Vec3)
}
