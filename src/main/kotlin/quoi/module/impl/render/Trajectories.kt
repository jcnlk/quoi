package quoi.module.impl.render

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.projectile.arrow.AbstractArrow
import net.minecraft.world.item.BowItem
import net.minecraft.world.item.EnderpearlItem
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import quoi.api.colour.Colour
import quoi.api.colour.multiplyAlpha
import quoi.api.events.RenderEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.on
import quoi.module.Module
import quoi.module.settings.UIComponent.Companion.childOf
import quoi.utils.EntityUtils.renderPos
import quoi.utils.addVec
import quoi.utils.render.drawFilledBox
import quoi.utils.render.drawLine
import quoi.utils.render.drawWireFrameBox
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object Trajectories : Module(
    "Trajectories",
    desc = "Shows the trajectories of bows and ender pearls."
) {
    private val bows by switch("Bows", false, desc = "Render trajectories of bow arrows.")
    private val pearls by switch("Pearls", true, desc = "Render trajectories of ender pearls.")
    private val plane by switch("Show plane", false, desc = "Shows a plane aligned to the block face that will be hit.")
    private val boxes by switch("Show boxes", true, desc = "Shows a box at the predicted impact point.")
    private val lines by switch("Show lines", true, desc = "Shows the trajectory as a line.")
    private val range by slider("Solver range", 30, 1, 120, 1, desc = "How many ticks are simulated.")
    private val lineWidth by slider("Line width", 1f, 0.1f, 5.0f, 0.1f, desc = "Width of the rendered trajectory.")
    private val planeSize by slider(
        "Plane size",
        2f,
        0.1f,
        5.0f,
        0.1f,
        desc = "Size of the rendered impact plane."
    ).childOf(::plane)
    private val boxSize by slider("Box size", 0.5f, 0.5f, 3.0f, 0.1f, desc = "Size of the impact box.").childOf(::boxes)
    private val colour by colourPicker("Colour", Colour.MINECRAFT_AQUA, desc = "Colour of the trajectory.")
    private val depth by switch("Depth check", true, desc = "Whether the trajectory should respect depth.")

    private var charge = 0f
    private var lastCharge = 0f

    init {
        on<TickEvent.End> {
            lastCharge = charge
            val useCount = player.useItemRemainingTicks
            charge = min((72000 - useCount) / 20f, 1.0f) * 2f

            if ((lastCharge - charge) > 1f) {
                lastCharge = charge
            }
        }

        on<RenderEvent.World> {
            if (!lines && !boxes && !plane) return@on

            val heldItem = player.mainHandItem

            if (bows && heldItem.item is BowItem) {
                renderTrajectory(ctx, isPearl = false)
            }

            if (pearls && heldItem.item is EnderpearlItem) {
                if (heldItem.displayName.string.contains("Spirit", ignoreCase = true)) return@on
                renderTrajectory(ctx, isPearl = true)
            }
        }
    }

    private fun renderTrajectory(ctx: LevelRenderContext, isPearl: Boolean) {
        val yawRadians = Math.toRadians(player.yRot.toDouble())
        val spawnOffset = Vec3(
            -cos(yawRadians) * 0.16,
            player.eyeHeight.toDouble() - 0.1,
            -sin(yawRadians) * 0.16
        )

        val position = player.renderPos.add(spawnOffset)
        val velocityMultiplier = if (isPearl) 1.5f else interpolatedCharge() * 1.5f
        val motion = getLook(player.yRot, player.xRot).normalize().scale(velocityMultiplier.toDouble())
        val (points, hit) = solveTrajectoryPreview(
            level,
            CollisionContext.of(player),
            position,
            motion,
            range,
            isPearl,
            if (isPearl) null else ::queryEntityBoxes
        )

        if (lines) ctx.drawLine(points, colour, depth, lineWidth)
        if (hit == null) return
        if (boxes) ctx.drawCollisionBox(hit.location)
        if (plane) ctx.drawPlaneCollision(hit)
    }

    private fun queryEntityBoxes(bounds: AABB): List<AABB> {
        val entities = level.getEntities(player, bounds) { it !is AbstractArrow && it !is ArmorStand }
        return if (entities.isEmpty()) emptyList() else entities.map { it.boundingBox }
    }

    private fun LevelRenderContext.drawPlaneCollision(hit: BlockHitResult) {
        val (from, to) = when (hit.direction) {
            Direction.DOWN, Direction.UP ->
                hit.location.addVec(-0.15 * planeSize, -0.02, -0.15 * planeSize) to
                    hit.location.addVec(0.15 * planeSize, 0.02, 0.15 * planeSize)

            Direction.NORTH, Direction.SOUTH ->
                hit.location.addVec(-0.15 * planeSize, -0.15 * planeSize, -0.02) to
                    hit.location.addVec(0.15 * planeSize, 0.15 * planeSize, 0.02)

            Direction.WEST, Direction.EAST ->
                hit.location.addVec(-0.02, -0.15 * planeSize, -0.15 * planeSize) to
                    hit.location.addVec(0.02, 0.15 * planeSize, 0.15 * planeSize)
        }

        drawFilledBox(
            AABB(from.x, from.y, from.z, to.x, to.y, to.z),
            colour.multiplyAlpha(0.5f),
            depth
        )
    }

    private fun LevelRenderContext.drawCollisionBox(location: Vec3) {
        val halfSize = 0.15 * boxSize
        val box = AABB(
            location.x - halfSize,
            location.y - halfSize,
            location.z - halfSize,
            location.x + halfSize,
            location.y + halfSize,
            location.z + halfSize
        )
        drawWireFrameBox(box, colour, lineWidth, depth)
        drawFilledBox(box, colour.multiplyAlpha(0.3f), depth)
    }

    private fun interpolatedCharge(): Float {
        val partialTicks = mc.deltaTracker.getGameTimeDeltaPartialTick(true)
        return lastCharge + (charge - lastCharge) * partialTicks
    }

    private fun getLook(yaw: Float, pitch: Float): Vec3 {
        val horizontal = -cos(-pitch * 0.017453292) * 1.0
        return Vec3(
            sin(-yaw * 0.017453292 - Math.PI) * horizontal,
            sin(-pitch * 0.017453292) * 1.0,
            cos(-yaw * 0.017453292 - Math.PI) * horizontal
        )
    }
}

internal fun solveTrajectoryPreview(
    blocks: BlockGetter,
    collisionContext: CollisionContext,
    start: Vec3,
    initialMotion: Vec3,
    steps: Int,
    isPearl: Boolean,
    queryEntities: ((AABB) -> List<AABB>)?
): Pair<List<Vec3>, BlockHitResult?> {
    val points = ArrayList<Vec3>()
    val blockClip = TrajectoryBlockClip(blocks, collisionContext)
    val gravity = if (isPearl) 0.03 else 0.05
    val batchSize = if (queryEntities == null) 1 else 4
    val positions = Array(batchSize + 1) { start }
    val stepBoxes = ArrayList<AABB>(batchSize)
    var motion = initialMotion
    var remaining = steps

    while (remaining > 0) {
        val count = if (remaining == steps) 1 else minOf(batchSize, remaining)
        repeat(count) { index ->
            positions[index + 1] = positions[index].add(motion)
            motion = Vec3(motion.x * 0.99, motion.y * 0.99 - gravity, motion.z * 0.99)
        }

        val candidates = if (queryEntities != null && count > 1) {
            stepBoxes.clear()
            repeat(count) { stepBoxes += entityBox(positions[it]) }
            queryEntities(stepBoxes.reduce(AABB::minmax))
        } else emptyList()

        repeat(count) { index ->
            val from = positions[index]
            points += from
            if (queryEntities != null) {
                val stepBox = if (count == 1) entityBox(from) else stepBoxes[index]
                if ((count == 1 || candidates.any { it.intersects(stepBox) }) && queryEntities(stepBox).isNotEmpty()) {
                    return points to null
                }
            }

            val hit = blockClip.clip(from, positions[index + 1])
            if (hit != null) {
                points += hit.location
                return points to hit
            }
        }
        positions[0] = positions[count]
        remaining -= count
    }
    return points to null
}

private fun entityBox(position: Vec3): AABB = AABB(
    position.x - 0.5,
    position.y - 0.5,
    position.z - 0.5,
    position.x + 0.5,
    position.y + 0.5,
    position.z + 0.5
).inflate(0.01)

private val trajectoryMiss = BlockHitResult.miss(Vec3.ZERO, Direction.UP, BlockPos.ZERO)

private class TrajectoryBlockClip(private val blocks: BlockGetter, private val context: CollisionContext) {
    private val lastPos = BlockPos.MutableBlockPos()
    private var lastState: BlockState? = null

    fun clip(from: Vec3, to: Vec3): BlockHitResult? = BlockGetter.traverseBlocks(
        from,
        to,
        Unit,
        { _, pos ->
            val state = lastState?.takeIf { pos == lastPos } ?: blocks.getBlockState(pos).also {
                lastPos.set(pos)
                lastState = it
            }
            if (state.isAir) null else {
                val shape = state.getCollisionShape(blocks, pos, context)
                blocks.clipWithInteractionOverride(from, to, pos, shape, state)
            }
        },
        { trajectoryMiss }
    ).takeUnless { it === trajectoryMiss }
}
