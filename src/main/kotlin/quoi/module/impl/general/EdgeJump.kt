package quoi.module.impl.general

import net.minecraft.core.BlockPos
import net.minecraft.util.Mth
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
import quoi.config.configList
import quoi.module.Module
import quoi.module.settings.UIComponent.Companion.childOf
import quoi.module.settings.UIComponent.Companion.visibleIf
import quoi.utils.ChatUtils.modMessage
import quoi.utils.aabb
import quoi.utils.render.drawStyledBox

object EdgeJump : Module(
    "Edge Jump",
    desc = "Automatically jumps at the edge of toggled blocks."
) {
    private val highlightBlocks by switch("Highlight blocks", true, desc = "Highlights blocks set for edge jump.")
    private val blockStyle by selector(
        "Block style",
        "Filled box",
        arrayListOf("Box", "Filled box", "Filled"),
        desc = "Render style for set edge jump blocks."
    ).childOf(::highlightBlocks)
    private val blockColour by colourPicker(
        "Outline",
        Colour.CYAN.withAlpha(180),
        allowAlpha = true,
        desc = "Outline colour for edge jump blocks."
    ).childOf(::highlightBlocks).visibleIf { blockStyle.selected != "Filled" }
    private val blockFillColour by colourPicker(
        "Fill",
        Colour.CYAN.withAlpha(45),
        allowAlpha = true,
        desc = "Fill colour for edge jump blocks."
    ).childOf(::highlightBlocks).visibleIf { blockStyle.selected != "Box" }
    private val blockThickness by slider(
        "Outline thickness",
        3f,
        1f,
        8f,
        1f,
        desc = "Outline thickness for highlighted blocks."
    ).childOf(::highlightBlocks).visibleIf { blockStyle.selected != "Filled" }
    private val blockDepth by switch(
        "Block depth check",
        true,
        desc = "Renders block highlights with depth check."
    ).childOf(::highlightBlocks)

    private val edgeJumpBlocks by configList<BlockPos>("edgejump_blocks.json")

    @Suppress("unused")
    private val toggleBlock by keybind(
        "Toggle block",
        Keybinds.KEY_NONE,
        desc = "Adds or removes the block you are currently looking at."
    ).onPress {
        if (!enabled || !inGame || mc.gui.screen() != null) return@onPress
        toggleLookedBlock()
    }

    @Suppress("unused")
    private val clearBlocks by button("Clear blocks", desc = "Clears all edge jump blocks.") {
        edgeJumpBlocks.clear()
        lastSupportedBlocks.clear()
        modMessage("&aCleared all edge jump blocks.")
    }

    private val lastSupportedBlocks = mutableSetOf<BlockPos>()

    init {
        on<WorldEvent.Change> {
            lastSupportedBlocks.clear()
        }

        on<RenderEvent.World> {
            if (!highlightBlocks) return@on
            for (pos in edgeJumpBlocks) {
                ctx.drawStyledBox(blockStyle.selected, pos.aabb, blockColour, blockFillColour, blockThickness, blockDepth)
            }
        }

        on<KeyEvent.Input> {
            if (!inGame || mc.gui.screen() != null) return@on
            if (edgeJumpBlocks.isEmpty()) {
                lastSupportedBlocks.clear()
                return@on
            }

            if (!player.onGround()) {
                lastSupportedBlocks.clear()
                return@on
            }

            val bb = player.boundingBox
            // Nothing below the hitbox (shrunk a hair so a block touching the side does not count).
            val below = bb.move(0.0, -0.5, 0.0).inflate(-0.001, 0.0, -0.001)
            if (!level.noCollision(player, below)) {
                updateSupportedBlocks(bb, below)
                return@on
            }

            val moving = input.forward || input.backward || input.left || input.right
            if (!moving || input.jump || input.shift || player.isPassenger ||
                player.abilities.flying || player.isInWater || player.isInLava || player.onClimbable()
            ) {
                return@on
            }

            if (lastSupportedBlocks.any { it in edgeJumpBlocks }) {
                input.jump = true
                lastSupportedBlocks.clear()
            }
        }
    }

    override fun onDisable() {
        lastSupportedBlocks.clear()
    }

    private fun updateSupportedBlocks(bb: AABB, below: AABB) {
        lastSupportedBlocks.clear()
        val minX = Mth.floor(below.minX)
        val maxX = Mth.floor(below.maxX)
        val minY = Mth.floor(below.minY)
        val maxY = Mth.floor(bb.minY + 0.001)
        val minZ = Mth.floor(below.minZ)
        val maxZ = Mth.floor(below.maxZ)

        for (pos in BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty) {
                lastSupportedBlocks.add(pos.immutable())
            }
        }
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
