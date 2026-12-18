package quoi.module.impl.misc

import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.decoration.ArmorStand
import quoi.api.events.TickEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.Event
import quoi.api.events.core.on
import quoi.api.skyblock.location.Island
import quoi.api.skyblock.location.Location.currentArea
import quoi.module.Module
import quoi.utils.DelayTimer
import quoi.utils.EntityUtils.distanceTo
import quoi.utils.EntityUtils.getEntities
import quoi.utils.StringUtils.noControlCodes
import quoi.utils.addVec
import quoi.utils.millis
import quoi.utils.skyblock.item.ItemUtils.skyblockId
import quoi.utils.skyblock.player.PlayerUtils.interact

object AutoLasso : Module(
    "Auto Lasso",
    desc = "Automatically reels in your Hunting Lasso on the REEL prompt.",
) {
    private val reelDelay by rangeSlider(
        "Reel delay",
        50 to 100,
        0,
        500,
        10,
        desc = "Randomised delay before reeling in after the REEL prompt appears.",
        unit = "ms",
    )

    private val lassoIds = setOf("ABYSMAL_LASSO", "VINERIP_LASSO", "ENTANGLER_LASSO", "EVERSTRETCH_LASSO")
    private var reeledTarget: Mob? = null
    private var pendingTarget: Mob? = null
    private val reelTimer = DelayTimer { reelDelay.millis() }

    init {
        on<TickEvent.End> {
            if (player.mainHandItem.skyblockId !in lassoIds) return@on

            val target = getEntities<Mob>()
                .filter { it.isAlive && it.leashHolder === player }
                .minByOrNull { it.distanceToSqr(player) }
                ?.takeIf(::hasReelPrompt)
            if (target === reeledTarget) return@on
            reeledTarget = null
            if (target == null) {
                pendingTarget = null
                return@on
            }

            if (target !== pendingTarget) {
                pendingTarget = target
                reelTimer.reset()
            }
            if (!reelTimer.ready()) return@on
            if (mc.gui.screen() != null || player.isUsingItem || player.isSpectator) return@on

            interact()
            reeledTarget = target
            pendingTarget = null
        }

        on<WorldEvent.Change> { reset() }
    }

    override fun shouldHandle(event: Event): Boolean {
        if (event is WorldEvent.Change) return true
        return super.shouldHandle(event) && !currentArea.isArea(
            Island.Rift,
            Island.Safari,
            Island.Dungeon,
            Island.JerryWorkshop,
            Island.BackwaterBayou,
            Island.LotusAtoll,
        )
    }

    override fun onDisable() = reset()

    private fun reset() {
        reeledTarget = null
        pendingTarget = null
    }

    private fun hasReelPrompt(target: Mob): Boolean = getEntities<ArmorStand>(
        target.position().addVec(y = 2.0),
        2.0,
    ) {
        it.customName?.string.noControlCodes == "REEL"
    }.any { stand ->
        val mobPosition = stand.position().addVec(y = -2.0)
        val distance = target.distanceTo(mobPosition)
        getEntities<Mob>(mobPosition, distance + 1.0) {
            it !== target && it.isAlive && it.leashHolder != null && it.distanceTo(mobPosition) <= distance
        }.isEmpty()
    }
}
