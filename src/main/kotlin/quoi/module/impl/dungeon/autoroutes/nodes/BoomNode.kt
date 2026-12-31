package quoi.module.impl.dungeon.autoroutes.nodes

import net.minecraft.world.phys.Vec3
import quoi.api.colour.Colour
import quoi.api.skyblock.dungeon.odonscanning.tiles.OdonRoom
import quoi.api.vec.MutableVec3
import quoi.config.TypeName
import quoi.module.impl.dungeon.autoroutes.RouteNode
import quoi.utils.addVec
import quoi.utils.equalsOneOf
import quoi.utils.skyblock.item.ItemUtils.skyblockId
import quoi.utils.skyblock.item.TeleportUtils.getEtherPos
import quoi.utils.skyblock.item.TeleportUtils.traverseVoxels
import quoi.utils.skyblock.player.PlayerUtils.eyePosition
import quoi.utils.skyblock.player.PlayerUtils.getEyeHeight
import quoi.utils.skyblock.player.RotationUtils.pitch
import quoi.utils.skyblock.player.RotationUtils.yaw
import quoi.utils.skyblock.player.SwapManager
import quoi.utils.skyblock.player.SwapResult
import quoi.utils.skyblock.player.interact.AuraManager

@TypeName("boom")
class BoomNode : RouteNode() {
    var yaw = 0f
    var pitch = 0f

    var target: Vec3? = null

    @Transient
    private var realYaw = 0f

    @Transient
    private var realTarget: Vec3? = null

    override val colour: Colour
        get() = Colour.RED

    override val priority: Int
        get() = 100

    override fun update(room: OdonRoom) {
        super.update(room)
        realYaw = room.getRealYaw(yaw)
        realTarget = target?.let { room.getRealCoords(it) }
    }

    override fun checkAwaits(pos: MutableVec3): Boolean {
        if (this.pos.distanceToSqr(player.position()) > 0.1) return false
        return super.checkAwaits(pos)
    }

    override fun execute(pos: MutableVec3, onMissingItem: ((String) -> Unit)?): Boolean {
        if (this.pos.distanceToSqr(player.position()) > 0.1) return false
        val target = realTarget
        val block = if (target != null) { // rsa convert compat
            traverseVoxels(pos.immutable().addVec(y = getEyeHeight(true)), target, true).pos
        } else {
            pos.immutable().addVec(y = getEyeHeight(true)).getEtherPos(realYaw, pitch, 6.0, wholeBlocks = false).pos
        } ?: return true

        if (!player.mainHandItem.skyblockId.equalsOneOf("INFINITE_SUPERBOOM_TNT", "SUPERBOOM_TNT")) {
            val swap =
                SwapManager.swapById("INFINITE_SUPERBOOM_TNT", "SUPERBOOM_TNT", reportMissing = onMissingItem == null)
            if (swap == SwapResult.NOT_FOUND) onMissingItem?.invoke("Put Superboom TNT in your hotbar.")
            if (!swap.success) return swap == SwapResult.NOT_FOUND
        }
        AuraManager.interactBlock(block)
        return true
    }

    override fun create(room: OdonRoom): RouteNode? {
        player.eyePosition(true).getEtherPos(player.yaw, player.pitch, 6.0, wholeBlocks = false).pos ?: return null
        yaw = room.getRelativeYaw(player.yaw)
        pitch = player.pitch
        return this
    }
}
