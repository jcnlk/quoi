package quoi.module.impl.dungeon.secrets.impl

import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.minecraft.core.BlockPos
import net.minecraft.world.InteractionHand
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import quoi.api.events.DungeonEvent
import quoi.api.events.TickEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.on
import quoi.api.events.core.wait
import quoi.api.skyblock.dungeon.Dungeon
import quoi.api.skyblock.dungeon.Dungeon.inBoss
import quoi.api.skyblock.location.Island
import quoi.api.skyblock.location.invoke
import quoi.module.impl.dungeon.secrets.Secrets
import quoi.module.settings.UIComponent.Companion.childOf
import quoi.module.settings.group.ToggleableGroup
import quoi.utils.skyblock.player.PlayerUtils.swingHand
import quoi.utils.skyblock.player.SwapManager

// Kyleen
object SecretTriggerbot : ToggleableGroup(
    Secrets,
    "Triggerbot",
    desc = "Automatically collects secrets when looking at them.",
    area = Island.Dungeon.except(Island.Dungeon(room = "Water Board"), Island.Dungeon(room = "Three Weirdos"))
) {
    private val itemSwapping by switch("Item swapping", desc = "Swaps to the configured hotbar slot before clicking.")
    private val swapSlot by slider(
        "Swap slot",
        1,
        1,
        9,
        1,
        desc = "Hotbar slot to swap to (1-9)."
    ).childOf(::itemSwapping)
    private val swapBack by switch(
        "Swap back",
        desc = "Swaps back to original slot after clicking."
    ).childOf(::itemSwapping)
    private val reactionDelay by slider("Interact delay", 0, 0, 5, 1, desc = "Ticks to wait before triggering.")

    private val clickedBlocks = HashSet<BlockPos>()
    private var triggering: Job? = null

    // toggling tries every secret again
    override fun onDisable() = clickedBlocks.clear()

    init {
        on<WorldEvent.Change> { clickedBlocks.clear() }

        on<DungeonEvent.Secret.Interact> {
            clickedBlocks.add(blockPos)
        }

        on<TickEvent.End> {
            if (mc.gui.screen() != null) return@on
            if (triggering?.isActive == true) return@on

            val result = mc.hitResult
            if (result !is BlockHitResult || result.type != HitResult.Type.BLOCK) return@on

            val pos = result.blockPos
            val state = level.getBlockState(pos)
            val isTriggerable = if (inBoss) {
                Dungeon.isBossLever(pos, state)
            } else {
                Dungeon.isSecret(state, pos)
            }

            if (isTriggerable && !clickedBlocks.contains(pos)) {
                triggering = trigger(pos)
            }
        }
    }

    private fun trigger(pos: BlockPos) = asyncScope.launch {
        // never click in the tick it came into view
        wait(reactionDelay + 1)
        if (!itemSwapping) return@launch click(pos)
        SwapManager.withSlot(swapSlot - 1, delay = 0, swapBack = swapBack) { click(pos) }
    }

    private fun click(pos: BlockPos) {
        val result = mc.hitResult
        if (mc.gui.screen() != null || result !is BlockHitResult || result.blockPos != pos) return
        gameMode.useItemOn(player, InteractionHand.MAIN_HAND, result)
        player.swingHand()
        clickedBlocks.add(pos)
    }
}
