package quoi.utils.skyblock.player.interact

import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.*
import net.minecraft.world.entity.Entity
import quoi.annotations.Init
import quoi.api.events.*
import quoi.api.events.core.EventListener
import quoi.api.events.core.on
import quoi.utils.Shortcuts
import quoi.utils.WorldUtils.startPrediction
import quoi.utils.getHitResult
import quoi.utils.skyblock.player.PlayerUtils.swingHand

@Init
object AuraManager : EventListener, Shortcuts {
    private val blockTasks = mutableListOf<BlockInteract>()
    private var interactBlockCd = 0

    private val entityTasks = mutableListOf<EntityInteract>()
    private var interactEntityCd = 0

    init {
        on<WorldEvent.Change> {
            blockTasks.clear()
            entityTasks.clear()
            interactBlockCd = 20
            interactEntityCd = 20
        }

        on<TickEvent.Start> {
            if (interactBlockCd == 0 && blockTasks.isNotEmpty()) {
                blockTasks.removeFirst().execute()
            }
            if (interactEntityCd == 0 && entityTasks.isNotEmpty()) {
                entityTasks.removeFirst().execute()
            }
        }

        on<TickEvent.End> {
            if (interactBlockCd > 0) interactBlockCd--
            if (interactEntityCd > 0) interactEntityCd--
        }

        on<PacketEvent.Sent> {
            if (packet is ServerboundUseItemOnPacket) interactBlockCd = 1
            if (packet is ServerboundInteractPacket) interactEntityCd = 1
        }
    }

    fun interactBlock(pos: BlockPos, force: Boolean = false) {
        val task = BlockInteract(pos, force)
        if (interactBlockCd > 0) blockTasks.add(task) else task.execute()
    }

    fun interactEntity(entity: Entity, action: AuraAction) {
        val task = EntityInteract(entity, action)
        if (interactEntityCd > 0) entityTasks.add(task) else task.execute()
    }

    fun breakBlock(pos: BlockPos) {
        val hitResult = pos.getHitResult() ?: return

        gameMode.startPrediction { sequence ->
            ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                pos,
                hitResult.direction,
                sequence,
            )
        }
        player.swingHand(attack = true)
    }
}

enum class AuraAction { INTERACT, INTERACT_AT }
