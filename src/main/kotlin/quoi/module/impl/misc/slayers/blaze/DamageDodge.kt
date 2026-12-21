package quoi.module.impl.misc.slayers.blaze

import net.minecraft.core.BlockPos
import net.minecraft.world.entity.monster.Blaze
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import quoi.api.events.AreaEvent
import quoi.api.events.BlockEvent
import quoi.api.events.GuiEvent
import quoi.api.events.KeyEvent
import quoi.api.events.SlayerEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.Priority
import quoi.api.events.core.on
import quoi.module.impl.misc.slayers.QuestState
import quoi.module.impl.misc.slayers.Slayers
import quoi.module.impl.misc.slayers.blaze.BlazeSlayer.blazeBoss
import quoi.module.settings.group.ToggleableGroup
import quoi.utils.ChatUtils.modMessage
import quoi.utils.Scheduler.scheduleTask
import quoi.utils.StringUtils.containsOneOf
import quoi.utils.WorldUtils.blocksAtFeet
import quoi.utils.WorldUtils.nearbyBlocks
import quoi.utils.WorldUtils.registryName
import quoi.utils.WorldUtils.state
import quoi.utils.aabb
import quoi.utils.center
import quoi.utils.distanceToSqr
import quoi.utils.skyblock.player.MovementUtils.cancelMovementTask
import quoi.utils.skyblock.player.MovementUtils.moveTo
import quoi.utils.skyblock.player.simulation.PlayerSimulation

object DamageDodge : ToggleableGroup(
    BlazeSlayer,
    "Damage dodge",
    desc = "Walks off fire pit markings and stops you from walking into fire."
) {
    private val fireBlocks = mutableListOf<BlockPos>()
    private val ddrBlocks = mutableListOf<BlockPos>()

    init {
        on<TickEvent.End> {
            if (Slayers.questState != QuestState.KILLING) return@on
            if (mc.gui.screen() != null) return@on
            if (!blazeBoss.canDDR) return@on

            val danger = player.blocksAtFeet(-1) { it in ddrBlocks }.firstOrNull()
                ?: player.blocksAtFeet { it in fireBlocks }.firstOrNull()?.below()
                ?: return@on

            val safePos = player.position().nearbyBlocks(2.0f) {
                it !in ddrBlocks && it !in fireBlocks && it.above() !in fireBlocks && !it.state.isAir
            }.minByOrNull { it.center.distanceToSqr(player.position()) }?.center
                ?: return@on modMessage("no safe blocks")

            // moveTo stops 0.5 short of its target
            val dir = safePos.subtract(danger.center).normalize()
            player.moveTo(safePos.add(dir.scale(0.8)))
        }

        on<BlockEvent.Update> {
            if (Slayers.questState != QuestState.KILLING) return@on

            if (old.isFire && !updated.isFire) fireBlocks.remove(pos)
            if (!old.isFire && updated.isFire) fireBlocks.add(pos)

            if (pos in ddrBlocks && old.isTerra && !updated.isTerra) {
                scheduleTask {
                    val ddr = pos.nearbyBlocks(3f) { it in ddrBlocks }
                    if (ddr.size > 3) ddrBlocks.removeAll(ddr)
                }
                return@on
            }

            if (!old.isTerra && updated.isTerra) {
                scheduleTask {
                    val ddr = pos.nearbyBlocks(3f) { it.state.isTerra }
                    if (ddr.size > 3) ddrBlocks.addAll(ddr)
                }
            }
        }

        on<KeyEvent.Input>(Priority.LOW) {
            if (Slayers.questState != QuestState.KILLING || !input.moving) return@on
            if (player.blocksAtFeet { it in fireBlocks }.any()) return@on

            val nearby = player.position().nearbyBlocks(5f) { it in fireBlocks }
            if (nearby.isNotEmpty() && willTouchFire(nearby)) input.stop()
        }

        on<SlayerEvent.State> {
            if (new != QuestState.KILLING) onDisable()
        }

        on<AreaEvent.Sub> {
            onDisable()
        }

        on<GuiEvent.Open> {
            cancelMovementTask()
        }
    }

    override fun onDisable() {
        cancelMovementTask()
        fireBlocks.clear()
        ddrBlocks.clear()
    }

    private fun willTouchFire(fires: List<BlockPos>): Boolean {
        val half = player.bbWidth / 2.0
        val height = player.bbHeight.toDouble()
        return PlayerSimulation.simulation.getSnapshotsBetween(1..3).any { snapshot ->
            val p = snapshot.pos
            val box = AABB(p.x - half, p.y, p.z - half, p.x + half, p.y + height, p.z + half)
            fires.any { box.intersects(it.aabb) }
        }
    }

    private inline val BlockState.isTerra: Boolean
        get() = block.registryName.containsOneOf("yellow_terr", "red_terr", "black_terr")

    private inline val BlockState.isFire: Boolean
        get() = block == Blocks.FIRE

    private val Blaze?.canDDR: Boolean
        get() {
            if (this == null || Slayers.questTier < 3) return false
            // demon phase
            if (isInvisible) return true
            val maxHp = if (Slayers.questTier == 3) 45_000_000 else 150_000_000
            return health <= maxHp / 3
        }
}
