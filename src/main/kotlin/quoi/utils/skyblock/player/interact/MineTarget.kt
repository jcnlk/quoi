package quoi.utils.skyblock.player.interact

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.state.BlockState
import quoi.annotations.Internal
import quoi.utils.WorldUtils.startPrediction
import quoi.utils.WorldUtils.state
import quoi.utils.connection
import quoi.utils.gameMode
import quoi.utils.getDirection
import quoi.utils.getHitResult
import quoi.utils.level
import quoi.utils.player
import quoi.utils.skyblock.player.PlayerUtils.eyePosition
import quoi.utils.skyblock.player.PlayerUtils.swingHand
import quoi.utils.skyblock.player.RotationUtils.resetRotation
import quoi.utils.skyblock.player.RotationUtils.rotateSilently

@OptIn(Internal::class)
class MineTarget(
    val pos: BlockPos,
    private var direction: Direction,
    val custom: Boolean,
    private val swing: Boolean,
    // sometimes when actively moving flags aimmodulo360 for whatever reason.. idc enough to figure it out.
    // hypixel doesn't care about rotations anyway.
    private val rotate: Boolean
) {
    private var started = false
    var finished = false
        private set
    private var doStop = false

    var progress = 0f
        @Internal set

    private var item: ItemStack = ItemStack.EMPTY

    private fun start() {
        gameMode.startPrediction { sequence ->
            ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                pos,
                direction,
                sequence,
            )
        }
        if (swing) player.swingHand(attack = true)

        started = true
    }

    private fun stop() {
        gameMode.startPrediction { sequence ->
            ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,
                pos,
                direction,
                sequence,
            )
        }
        if (swing) player.swingHand(attack = true)
        finished = true
        player.resetRotation()
    }

    private fun abort() {
        if (!finished && started) {
            connection.send(
                ServerboundPlayerActionPacket(
                    ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,
                    pos,
                    Direction.DOWN,
                )
            )
            player.resetRotation()
        }
        finished = true
    }

    fun rotate() {
        if (!rotate) return
        val hitResult = pos.getHitResult() ?: return abort()
        val dir = getDirection(hitResult.location)
        player.rotateSilently(dir)
    }

    fun onTick(cd: Int) {
        if (finished) return

        val hitResult = pos.getHitResult() ?: return abort()
        if (player.eyePosition().distanceToSqr(hitResult.location) > 20.25) return abort()

        direction = hitResult.direction

        val state = pos.state
        if (state.isAir) {
            finished = true
            return
        }

        if (!started) {
            if (cd <= 0) start()
            else if (swing) player.swingHand(attack = true)
        } else {
            if (!custom) {
                progress += state.getDestroyProgress(player, level, pos)
                level.destroyBlockProgress(player.id, pos, (progress * 10).toInt())
            }

            //~ if >=26.3 'Effect(pos, direction)' -> 'Effects(pos, direction, false)'
            level.addBreakingBlockEffect(pos, direction)

            if (swing) player.swingHand(attack = true)

            if (progress >= 1.0f) {
                if (doStop) stop()
                else doStop = true
            }
        }
    }

    fun onBlockUpdate(pos: BlockPos, state: BlockState) {
        if (pos == this.pos && state.isAir) finished = true
    }

    fun onSlotChange(stack: ItemStack) {
        if (ItemStack.matches(item, stack)) return

        if (!finished && started) {
            connection.send(
                ServerboundPlayerActionPacket(
                    ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,
                    pos,
                    Direction.DOWN,
                )
            )
            player.resetRotation()
            started = false
            progress = 0f
            doStop = false
        }
    }
}
