package quoi.module.impl.misc

import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.projectile.FishingHook
import net.minecraft.world.item.FishingRodItem
import net.minecraft.world.phys.Vec3
import quoi.api.events.EntityEvent
import quoi.api.events.PacketEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.Event
import quoi.api.events.core.asyncScope
import quoi.api.events.core.await
import quoi.api.events.core.on
import quoi.api.skyblock.location.Island
import quoi.api.skyblock.location.Location.currentArea
import quoi.module.Module
import quoi.module.settings.UIComponent.Companion.childOf
import quoi.utils.EntityUtils.getEntities
import quoi.utils.EntityUtils.getEntity
import quoi.utils.StringUtils.noControlCodes
import quoi.utils.millis
import quoi.utils.skyblock.item.ItemUtils.skyblockId
import quoi.utils.skyblock.player.PlayerUtils.rightClick
import quoi.utils.wait
import kotlin.math.abs

object AutoFish : Module(
    "Auto Fish",
    desc = "Automatically reels in your fishing rod on bites, with optional recasting.",
) {
    private val reelDelay by rangeSlider(
        "Reel delay",
        120 to 250,
        0,
        1000,
        10,
        desc = "Randomised delay before reeling in after a bite.",
        unit = "ms",
    )
    private val minCatchTime by slider(
        "Minimum catch time",
        0.0,
        0.0,
        30.0,
        0.1,
        desc = "Ignores bites until this long after casting.",
        unit = "s",
    )
    private val autoRecast by switch(
        "Auto recast",
        true,
        desc = "Automatically casts the fishing rod again after reeling in.",
    )
    private val recastDelay by rangeSlider(
        "Recast delay",
        250 to 450,
        50,
        1500,
        10,
        desc = "Randomised delay before recasting after the bobber retracts.",
        unit = "ms",
    ).childOf(::autoRecast)

    private val nonFishingRods = setOf("GRAPPLING_HOOK", "SOUL_WHIP", "FLAMING_FLAY")
    private var reelJob: Job? = null
    private var lastBiteId = -1

    private inline val inAllowedArea get() = !currentArea.isArea(Island.Dungeon, Island.Kuudra)
    private inline val activeHook get() = player.fishing?.takeIf { it.isAlive }

    init {
        on<PacketEvent.ReceivedPost> {
            val stand = when (packet) {
                is ClientboundSetEntityDataPacket -> getEntity(packet.id)
                is ClientboundMoveEntityPacket -> mc.level?.let(packet::getEntity)
                is ClientboundEntityPositionSyncPacket -> getEntity(packet.id)
                is ClientboundTeleportEntityPacket -> getEntity(packet.id)
                else -> null
            } as? ArmorStand ?: return@on
            if (reelJob?.isActive == true || stand.id == lastBiteId) return@on
            if (!stand.isInvisible || !stand.isMarker || stand.customName?.string.noControlCodes != "!!!") return@on

            val hook = activeHook ?: return@on
            if (hook.tickCount < minCatchTime * 20) return@on
            //~ if >=26.3 'interpolation.position()' -> 'interpolation.target()?.position() ?: stand.position()'
            if (!canFish() || !isOwnedBite(stand.interpolation.position(), hook)) return@on

            lastBiteId = stand.id
            val slot = player.inventory.selectedSlot
            reelJob = asyncScope.launch { reelAndRecast(hook.id, slot) }
        }

        on<PacketEvent.Sent, ServerboundSetCarriedItemPacket> { cancelReel() }
        on<PacketEvent.ReceivedPost, ClientboundSetHeldSlotPacket> { cancelReel() }
        on<EntityEvent.Despawn> { if (entity.id == lastBiteId) lastBiteId = -1 }
        on<WorldEvent.Change> { reset() }
    }

    override fun shouldHandle(event: Event): Boolean =
        event is WorldEvent.Change || (super.shouldHandle(event) && inAllowedArea)

    override fun onDisable() = reset()

    private suspend fun reelAndRecast(hookId: Int, slot: Int) {
        wait(reelDelay.millis())
        if (!canAct(slot) || activeHook?.id != hookId) return

        player.rightClick()

        if (activeHook?.id == hookId) {
            await<EntityEvent.Despawn>(timeout = 20) { entity.id == hookId } ?: return
        }
        if (!autoRecast || !canAct(slot) || activeHook != null) return

        wait(recastDelay.millis())
        if (!canAct(slot) || activeHook != null) return

        player.rightClick()
    }

    private fun canFish(): Boolean = mc.gui.screen() == null &&
        player.isAlive &&
        !player.isSpectator &&
        !player.isUsingItem &&
        player.mainHandItem.item is FishingRodItem &&
        player.mainHandItem.skyblockId !in nonFishingRods

    private fun canAct(slot: Int): Boolean =
        active && inAllowedArea && canFish() && player.inventory.selectedSlot == slot

    private fun isOwnedBite(pos: Vec3, hook: FishingHook): Boolean {
        if (abs(pos.y - hook.y) > 1.0) return false
        val ownDistSq = horizontalDistSq(pos, hook)
        if (ownDistSq > 1.0) return false

        return getEntities<FishingHook>().none { other ->
            other !== hook && other.isAlive &&
                abs(pos.y - other.y) <= 1.0 &&
                horizontalDistSq(pos, other) <= ownDistSq
        }
    }

    private fun horizontalDistSq(a: Vec3, b: FishingHook): Double {
        val dx = a.x - b.x
        val dz = a.z - b.z
        return dx * dx + dz * dz
    }

    private fun cancelReel() {
        reelJob?.cancel()
        reelJob = null
    }

    private fun reset() {
        cancelReel()
        lastBiteId = -1
    }
}
