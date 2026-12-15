@file:Suppress("ktlint:standard:import-ordering") // Stonecutter directives are part of the import list.

package quoi.utils.render

import com.mojang.blaze3d.vertex.VertexConsumer
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.minecraft.client.gui.Font
//? if <26.3
import net.minecraft.client.renderer.feature.TextFeatureRenderer
import net.minecraft.network.chat.Component
import net.minecraft.util.LightCoordsUtil
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
//? if <26.3
import org.joml.Matrix4f
import org.joml.Vector3fc
import quoi.QuoiMod.mc
import quoi.api.colour.Colour
import quoi.utils.EntityUtils.renderPos
import quoi.utils.player
import quoi.utils.skyblock.player.PlayerUtils.eyeHeight
import quoi.utils.unaryMinus
import kotlin.math.max
import kotlin.math.pow

private fun camera() = mc.gameRenderer.mainCamera()

private fun VertexConsumer.addQuad(
    pose: com.mojang.blaze3d.vertex.PoseStack.Pose,
    a: Vec3,
    b: Vec3,
    c: Vec3,
    d: Vec3,
    colour: Colour
) {
    addVertex(pose, a.x.toFloat(), a.y.toFloat(), a.z.toFloat()).setColor(colour.rgb)
    addVertex(pose, b.x.toFloat(), b.y.toFloat(), b.z.toFloat()).setColor(colour.rgb)
    addVertex(pose, c.x.toFloat(), c.y.toFloat(), c.z.toFloat()).setColor(colour.rgb)
    addVertex(pose, d.x.toFloat(), d.y.toFloat(), d.z.toFloat()).setColor(colour.rgb)
}

private fun Vector3fc.toVec3() = Vec3(x().toDouble(), y().toDouble(), z().toDouble())

private fun lineGeometry(cameraPos: Vec3): LineGeometry {
    val camera = camera()
    return LineGeometry(
        cameraPos,
        camera.forwardVector().toVec3(),
        camera.leftVector().toVec3(),
        camera.upVector().toVec3(),
        camera.fov.toDouble(),
        mc.window.height.toDouble()
    )
}

private fun legacyDistanceScaledThickness(cameraPos: Vec3, reference: Vec3, thickness: Float): Float {
    val distanceSqr = max(cameraPos.distanceToSqr(reference), 1.0)
    return (thickness / distanceSqr.pow(0.15)).toFloat()
}

private fun addBox(
    buffer: VertexConsumer,
    pose: com.mojang.blaze3d.vertex.PoseStack.Pose,
    box: AABB,
    cameraPos: Vec3,
    fill: Colour?,
    outline: Colour?,
    lines: LineGeometry?,
    thickness: Float
) {
    val minX = box.minX - cameraPos.x
    val minY = box.minY - cameraPos.y
    val minZ = box.minZ - cameraPos.z
    val maxX = box.maxX - cameraPos.x
    val maxY = box.maxY - cameraPos.y
    val maxZ = box.maxZ - cameraPos.z

    val x0y0z0 = Vec3(minX, minY, minZ)
    val x0y0z1 = Vec3(minX, minY, maxZ)
    val x0y1z0 = Vec3(minX, maxY, minZ)
    val x0y1z1 = Vec3(minX, maxY, maxZ)
    val x1y0z0 = Vec3(maxX, minY, minZ)
    val x1y0z1 = Vec3(maxX, minY, maxZ)
    val x1y1z0 = Vec3(maxX, maxY, minZ)
    val x1y1z1 = Vec3(maxX, maxY, maxZ)

    if (fill != null) {
        buffer.addQuad(pose, x0y0z0, x0y1z0, x1y1z0, x1y0z0, fill)
        buffer.addQuad(pose, x1y0z1, x1y1z1, x0y1z1, x0y0z1, fill)
        buffer.addQuad(pose, x0y0z1, x0y1z1, x0y1z0, x0y0z0, fill)
        buffer.addQuad(pose, x1y0z0, x1y1z0, x1y1z1, x1y0z1, fill)
        buffer.addQuad(pose, x0y1z0, x0y1z1, x1y1z1, x1y1z0, fill)
        buffer.addQuad(pose, x0y0z1, x0y0z0, x1y0z0, x1y0z1, fill)
    }

    if (outline != null && lines != null) {
        val width = legacyDistanceScaledThickness(cameraPos, box.center, thickness)
        fun edge(start: Vec3, end: Vec3) {
            lines.addSegment(buffer, pose, start, end, outline, width, cameraRelative = true)
        }

        edge(x0y0z0, x1y0z0)
        edge(x0y0z1, x1y0z1)
        edge(x0y1z0, x1y1z0)
        edge(x0y1z1, x1y1z1)
        edge(x0y0z0, x0y1z0)
        edge(x1y0z0, x1y1z0)
        edge(x0y0z1, x0y1z1)
        edge(x1y0z1, x1y1z1)
        edge(x0y0z0, x0y0z1)
        edge(x1y0z0, x1y0z1)
        edge(x0y1z0, x0y1z1)
        edge(x1y1z0, x1y1z1)
    }
}

fun LevelRenderContext.drawLine(
    points: Collection<Vec3>,
    colour: Colour,
    depth: Boolean = false,
    thickness: Float = 3f
) {
    if (points.size < 2) return
    val matrix = poseStack()
    val cameraPos = camera().position()
    val pointList = points.toList()

    val lines = lineGeometry(cameraPos)
    val renderColour = Colour.RGB(colour.rgb)
    submitNodeCollector().submitOverlayGeometry(matrix, depth) { pose, buffer ->
        for (i in 0 until pointList.size - 1) {
            lines.addSegment(buffer, pose, pointList[i], pointList[i + 1], renderColour, thickness)
        }
    }
}

fun LevelRenderContext.drawTracer(to: Vec3, colour: Colour, thickness: Float = 6f, depth: Boolean = false) {
    val from = player.renderPos.add(player.forward.add(0.0, player.eyeHeight().toDouble(), 0.0))
    drawLine(listOf(from, to), colour, depth, thickness)
}

fun LevelRenderContext.drawWireFrameBox(aabb: AABB, colour: Colour, thickness: Float = 6f, depth: Boolean = false) {
    drawStyledBox("Box", aabb, colour, thickness = thickness, depth = depth)
}

fun LevelRenderContext.drawFilledBox(box: AABB, colour: Colour, depth: Boolean = false) {
    drawStyledBox("Filled", box, colour, depth = depth)
}

fun LevelRenderContext.drawStyledBox(
    style: String,
    box: AABB,
    colour: Colour,
    fillColour: Colour = colour,
    thickness: Float = 2.0f,
    depth: Boolean = false
) {
    submitBoxes(style, colour, fillColour, thickness, depth, 1) { box }
}

internal fun <T> LevelRenderContext.drawStyledBoxes(
    style: String,
    boxes: Collection<T>,
    colour: Colour,
    fillColour: Colour,
    thickness: Float,
    depth: Boolean,
    boxFor: (T) -> AABB
) {
    if (boxes.isEmpty()) return
    val snapshot = boxes.map(boxFor)
    submitBoxes(style, colour, fillColour, thickness, depth, snapshot.size) { snapshot[it] }
}

private inline fun LevelRenderContext.submitBoxes(
    style: String,
    colour: Colour,
    fillColour: Colour,
    thickness: Float,
    depth: Boolean,
    count: Int,
    crossinline boxAt: (Int) -> AABB
) {
    val outlined = when (style) {
        "Box", "Filled box" -> true
        "Filled" -> false
        else -> return
    }
    val matrix = poseStack()
    val cameraPos = camera().position()
    val fill = if (style != "Box") Colour.RGB(fillColour.rgb) else null
    val lines = if (outlined) lineGeometry(cameraPos) else null
    val outline = if (outlined) Colour.RGB(colour.rgb) else null
    submitNodeCollector().submitOverlayGeometry(matrix, depth) { pose, buffer ->
        for (i in 0 until count) {
            addBox(buffer, pose, boxAt(i), cameraPos, fill, outline, lines, thickness)
        }
    }
}

fun LevelRenderContext.drawText(
    text: Component,
    pos: Vec3,
    colour: Colour = Colour.TRANSPARENT,
    shadow: Boolean = true,
    scale: Float = 0.5f,
    depth: Boolean = false,
    centerOn: Component = text
) {
    val stack = poseStack()

    stack.pushPose()
    val matrix = stack.last().pose()
    with(scale * 0.025f) {
        val cameraPos = -camera().position()
        matrix.translate(pos.add(cameraPos).toVector3f()).rotate(camera().rotation()).scale(this, -this, this)
    }

    val x = -mc.font.width(centerOn) / 2f
    val displayMode = if (depth) Font.DisplayMode.NORMAL else Font.DisplayMode.SEE_THROUGH
    //? if <26.3 {
    if (!depth) {
        // Translucent terrain would otherwise blend over see-through text
        submitNodeCollector().submitAlwaysOnTop(
            TextFeatureRenderer.Submit(
                Matrix4f(matrix), x, 0f, text.visualOrderText, shadow, displayMode,
                LightCoordsUtil.FULL_BRIGHT, -1, colour.rgb, 0
            )
        )
        stack.popPose()
        return
    }
    //?}
    submitNodeCollector().submitText(
        stack,
        x,
        0f,
        text.visualOrderText,
        shadow,
        displayMode,
        LightCoordsUtil.FULL_BRIGHT,
        -1,
        colour.rgb,
        0
    )
    stack.popPose()
}

fun LevelRenderContext.drawCylinder(
    center: Vec3,
    radius: Float,
    height: Float,
    colour: Colour,
    segments: Int = 32,
    thickness: Float = 5f,
    depth: Boolean = false
) {
    val matrix = poseStack()
    val cameraPos = camera().position()
    val angleStep = 2.0 * Math.PI / segments
    val legacyThickness = legacyDistanceScaledThickness(cameraPos, center, thickness)

    val lines = lineGeometry(cameraPos)
    val renderColour = Colour.RGB(colour.rgb)
    submitNodeCollector().submitOverlayGeometry(matrix, depth) { pose, buffer ->
        for (i in 0 until segments) {
            val angle1 = i * angleStep
            val angle2 = (i + 1) * angleStep

            val x1 = center.x + radius * kotlin.math.cos(angle1)
            val z1 = center.z + radius * kotlin.math.sin(angle1)
            val x2 = center.x + radius * kotlin.math.cos(angle2)
            val z2 = center.z + radius * kotlin.math.sin(angle2)
            val topY = center.y + height

            val topStart = Vec3(x1, topY, z1)
            val topEnd = Vec3(x2, topY, z2)
            val bottomStart = Vec3(x1, center.y, z1)
            val bottomEnd = Vec3(x2, center.y, z2)

            lines.addSegment(buffer, pose, topStart, topEnd, renderColour, legacyThickness)
            lines.addSegment(buffer, pose, bottomStart, bottomEnd, renderColour, legacyThickness)
            lines.addSegment(buffer, pose, bottomStart, topStart, renderColour, legacyThickness)
        }
    }
}
