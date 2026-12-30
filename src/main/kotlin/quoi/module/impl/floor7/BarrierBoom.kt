package quoi.module.impl.floor7

import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import quoi.api.events.TickEvent
import quoi.api.events.core.on
import quoi.api.skyblock.dungeon.Dungeon.isDead
import quoi.api.skyblock.dungeon.Floor7
import quoi.api.skyblock.dungeon.enums.Phase
import quoi.api.skyblock.location.Island
import quoi.api.skyblock.location.invoke
import quoi.module.Module
import quoi.utils.skyblock.player.PlayerUtils.swingHand
import quoi.utils.skyblock.player.SwapManager
import quoi.utils.skyblock.player.SwapResult

// Kyleen
object BarrierBoom : Module(
    "Barrier Boom",
    desc = "Automatically blows up Goldor fight gates.",
    area = Island.Dungeon(7, inBoss = true, phase = Phase.P3)
) {
    private val gateBlocks = setOf(Blocks.BARRIER, Blocks.NETHER_BRICKS, Blocks.NETHER_BRICK_STAIRS)
    private var hasClickedBarrier = false
    private var warned = false

    init {
        on<TickEvent.Start> {
            val currentStage = Floor7.getStage()
            if (mc.gui.screen() != null || isDead || currentStage.number !in 1..3 || currentStage.gate) return@on

            val result = mc.hitResult
            if (result is BlockHitResult && result.type == HitResult.Type.BLOCK) {
                val state = level.getBlockState(result.blockPos)

                if (state.block in gateBlocks && !hasClickedBarrier) {
                    val swap = SwapManager.swapById("INFINITE_SUPERBOOM_TNT", "SUPERBOOM_TNT", reportMissing = !warned)
                    warned = swap == SwapResult.NOT_FOUND

                    if (swap == SwapResult.SUCCESS || swap == SwapResult.ALREADY_SELECTED) {
                        gameMode.startDestroyBlock(result.blockPos, result.direction)
                        player.swingHand(attack = true)
                        hasClickedBarrier = true
                    }
                }
            } else {
                hasClickedBarrier = false
                warned = false
            }
        }
    }
}
