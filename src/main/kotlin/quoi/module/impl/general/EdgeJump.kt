package quoi.module.impl.general

import net.minecraft.core.BlockPos
import net.minecraft.world.level.BlockCollisions
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import quoi.api.colour.Colour
import quoi.api.colour.withAlpha
import quoi.api.events.KeyEvent
import quoi.api.events.RenderEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.on
import quoi.api.input.Keybinds
import quoi.api.skyblock.dungeon.Dungeon
import quoi.api.skyblock.dungeon.enums.Floor
import quoi.config.configList
import quoi.module.Module
import quoi.module.settings.UIComponent.Companion.childOf
import quoi.module.settings.group.SettingGroup.Companion.childOf
import quoi.utils.ChatUtils.modMessage
import quoi.utils.aabb

object EdgeJump : Module(
    "Edge Jump",
    desc = "Automatically jumps at the edge of toggled blocks."
) {
    private val dungeonsOnly by switch(
        "Dungeons only",
        desc = "Only jumps and highlights blocks on the selected dungeon floors."
    )
    private val floors by multiSelect(
        "Floors",
        Floor.entries.toSet(),
        Floor.entries,
        desc = "Dungeon floors where edge jump is allowed. Normal and Master Mode floors are selected separately."
    ).childOf(::dungeonsOnly)

    private val highlightBlocks by switch("Highlight blocks", true, desc = "Highlights blocks set for edge jump.")
    private val blockHighlight = highlight(
        name = "Block style",
        desc = "Render style for selected edge jump blocks.",
        colour = Colour.CYAN.withAlpha(180),
        fillColour = Colour.CYAN.withAlpha(45),
        glow = false,
        defaultStyle = "Filled box",
    ).childOf(::highlightBlocks)

    private val edgeJumpBlocks by configList<BlockPos>("edgejump_blocks.json")

    @Suppress("unused")
    private val toggleBlock by keybind(
        "Toggle block",
        Keybinds.KEY_NONE,
        desc = "Adds or removes the block you are currently looking at."
    ).onPress {
        if (!active || !inGame || mc.gui.screen() != null) return@onPress
        toggleLookedBlock()
    }

    @Suppress("unused")
    private val clearBlocks by button("Clear blocks", desc = "Clears all edge jump blocks.") {
        edgeJumpBlocks.clear()
        lastSupportedBlocks.clear()
        modMessage("&aCleared all edge jump blocks.")
    }

    private val lastSupportedBlocks = mutableSetOf<BlockPos>()

    private val matchesFloor: Boolean
        get() = !dungeonsOnly || (Dungeon.inDungeons && Dungeon.floor?.let { it in floors } == true)

    init {
        on<WorldEvent.Change> {
            lastSupportedBlocks.clear()
        }

        on<RenderEvent.World> {
            if (!highlightBlocks || !matchesFloor) return@on
            blockHighlight.drawAll(ctx, edgeJumpBlocks) { it.aabb }
        }

        on<KeyEvent.Input> {
            if (!inGame || mc.gui.screen() != null) return@on
            if (!matchesFloor || edgeJumpBlocks.isEmpty()) {
                lastSupportedBlocks.clear()
                return@on
            }

            if (!player.onGround()) {
                lastSupportedBlocks.clear()
                return@on
            }

            val bb = player.boundingBox
            // Use a thin slice below the feet so lower steps and side contacts do not count as support.
            val feet = AABB(
                bb.minX + 0.001,
                bb.minY - 1e-6,
                bb.minZ + 0.001,
                bb.maxX - 0.001,
                bb.minY,
                bb.maxZ - 0.001,
            )
            val support = BlockCollisions(level, player, feet, false) { pos, _ -> pos.immutable() }
            if (support.hasNext()) {
                lastSupportedBlocks.clear()
                support.forEachRemaining { lastSupportedBlocks.add(it) }
                return@on
            }

            val moving = input.forward || input.backward || input.left || input.right
            if (!moving || input.jump || input.shift || player.isPassenger ||
                player.abilities.flying || player.isInWater || player.isInLava || player.onClimbable()
            ) {
                return@on
            }

            if (lastSupportedBlocks.any { it in edgeJumpBlocks }) {
                lastSupportedBlocks.clear()
                if (level.noCollision(player, feet.setMinY(bb.minY - 0.5))) {
                    input.jump = true
                }
            }
        }
    }

    override fun onDisable() {
        lastSupportedBlocks.clear()
    }

    private fun toggleLookedBlock() {
        val pos = lookedBlock() ?: return modMessage("&cLook at a block to toggle it.")

        if (edgeJumpBlocks.remove(pos)) {
            modMessage("&cRemoved edge jump block at &f${pos.x}, ${pos.y}, ${pos.z}&c.")
        } else {
            edgeJumpBlocks.add(pos)
            modMessage("&aAdded edge jump block at &f${pos.x}, ${pos.y}, ${pos.z}&a.")
        }
    }

    private fun lookedBlock(): BlockPos? {
        val result = mc.hitResult
        if (result !is BlockHitResult || result.type != HitResult.Type.BLOCK) return null
        return result.blockPos
    }
}
