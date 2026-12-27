@file:Suppress("ktlint:standard:import-ordering") // Stonecutter directives are part of the import list.

package quoi.utils.render

import com.mojang.blaze3d.PrimitiveTopology
import com.mojang.blaze3d.pipeline.BlendFunction
import com.mojang.blaze3d.pipeline.ColorTargetState
import com.mojang.blaze3d.pipeline.DepthStencilState
import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.platform.CompareOp
import com.mojang.blaze3d.vertex.DefaultVertexFormat
//? if >=26.4
//import net.minecraft.client.renderer.BindGroupLayouts
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.resources.Identifier

/**
 * from Odin (BSD-3-Clause)
 * copyright (c) 2025, odtheking
 * original: https://github.com/odtheking/Odin/blob/main/src/main/kotlin/com/odtheking/odin/utils/render/CustomRenderPipelines.kt
 */
object CustomRenderPipelines {
    private fun entityOverlayPipeline(depth: Boolean): RenderPipeline {
        //? if >=26.4 {
        /*val builder = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .withBindGroupLayout(BindGroupLayouts.LIGHTING)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER2)
        *///?} else {
        val builder = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
        //?}
        val pipeline = builder
            .withLocation(if (depth) "quoi/pipeline/entity_overlay" else "quoi/pipeline/entity_overlay_esp")
            .withVertexShader(Identifier.fromNamespaceAndPath("quoi", "core/entity_overlay"))
            .withFragmentShader("core/entity")
            .withShaderDefine("ALPHA_CUTOUT", 0.1f)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .build()
        return register(pipeline)
    }

    // 26.4 removed RenderPipelines.register, pipelines stay unregistered there.
    private fun register(pipeline: RenderPipeline): RenderPipeline {
        //~ if >=26.4 'return RenderPipelines.register(pipeline)' -> 'return pipeline'
        return RenderPipelines.register(pipeline)
    }

    val ENTITY_OVERLAY: RenderPipeline = entityOverlayPipeline(true)
    val ENTITY_OVERLAY_ESP: RenderPipeline = entityOverlayPipeline(false)

    //? if >=26.4 {
    /*private val filledSnippet = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withVertexShader("core/position_color")
        .withFragmentShader("core/position_color")
        .buildSnippet()
    *///?} else
    private val filledSnippet = RenderPipelines.DEBUG_FILLED_SNIPPET

    // Follow vanilla's depth convention, which became reversed Z in 26.2.
    // Write depth so translucent terrain drawn later doesn't blend over the overlay
    private val testedDepth = DepthStencilState.DEFAULT

    val TRIANGLE_STRIP: RenderPipeline = register(
        RenderPipeline.builder(filledSnippet)
            .withLocation("quoi/pipeline/debug_filled_box")
            .withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(testedDepth)
            .withColorTargetState(ColorTargetState(BlendFunction.TRANSLUCENT))
            .build()
    )

    val TRIANGLE_STRIP_ESP: RenderPipeline = register(
        RenderPipeline.builder(filledSnippet)
            .withLocation("quoi/pipeline/debug_filled_box_esp")
            .withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withColorTargetState(ColorTargetState(BlendFunction.TRANSLUCENT))
            .build()
    )
}
