plugins {
    id("dev.kikugie.stonecutter")
    kotlin("jvm") apply false
    alias(libs.plugins.spotless)
}

stonecutter active "26.2" /* [SC] DO NOT EDIT */

repositories {
    mavenCentral()
}

val ktlintVersion = libs.versions.ktlint.get()

spotless {
    lineEndings = com.diffplug.spotless.LineEnding.UNIX

    kotlin {
        target("src/**/*.kt")
        toggleOffOn()
        ktlint(ktlintVersion).setEditorConfigPath(rootProject.file(".editorconfig"))
    }

    kotlinGradle {
        target("*.gradle.kts")
        ktlint(ktlintVersion).setEditorConfigPath(rootProject.file(".editorconfig"))
    }

    format("misc") {
        target(
            fileTree("src") { include("**/*.java", "**/*.vsh") },
            fileTree(".githooks") { include("*") },
            file("gradle.properties"),
            fileTree("versions") {
                include("*/gradle.properties")
                exclude("*/build/**")
            },
        )
        trimTrailingWhitespace()
        leadingTabsToSpaces(4)
        endWithNewline()
    }

    format("config") {
        target(
            fileTree(".") {
                include("*.json", "*.yml", "*.yaml")
                exclude("build/**", "versions/**", ".gradle/**")
            },
            fileTree(".github") { include("**/*.yml", "**/*.yaml") },
            fileTree("gradle") { include("*.versions.toml") },
            fileTree("src") { include("**/*.json") },
        )
        trimTrailingWhitespace()
        leadingTabsToSpaces(2)
        endWithNewline()
    }

    format("markdown") {
        target(
            fileTree(".") {
                include("*.md")
                exclude("build/**", "versions/**", ".gradle/**")
            },
        )
        leadingTabsToSpaces(2)
        endWithNewline()
    }
}

abstract class VerifyStonecutterVcsVersion : DefaultTask() {
    @get:Input
    abstract val activeVersion: Property<String>

    @get:Input
    abstract val vcsVersion: Property<String>

    @TaskAction
    fun verify() {
        val active = activeVersion.get()
        val vcs = vcsVersion.get()
        check(active == vcs) {
            "Spotless must run with the Stonecutter VCS version ($vcs) active, " +
                "but $active is active. Run `./gradlew \"Reset active project\"` first."
        }
    }
}

val verifySpotlessVcsVersion = tasks.register<VerifyStonecutterVcsVersion>("verifySpotlessVcsVersion") {
    activeVersion.set(stonecutter.active?.version ?: "")
    vcsVersion.set(stonecutter.vcsVersion.version)
}

tasks.matching { it.name.startsWith("spotless") }.configureEach {
    dependsOn(verifySpotlessVcsVersion)
}

tasks.named<Delete>("clean") {
    group = "build"
    description = "Deletes collected artifacts and every version's build output."
    delete(layout.buildDirectory)
    dependsOn(stonecutter.tasks.names("clean"))
}

tasks.register("buildAll") {
    group = "build"
    description = "Builds every Minecraft version and collects its JAR in build/libs."
    dependsOn(stonecutter.tasks.names("build"))
    dependsOn(stonecutter.tasks.names("collectJar"))
}

tasks.register("checkAll") {
    group = "verification"
    description = "Checks formatting and builds every Minecraft version. Requires the VCS version to be active."
    dependsOn("spotlessCheck", "buildAll")
}

tasks.register("buildActive") {
    group = "build"
    description = "Builds only the active Minecraft version."
    dependsOn(stonecutter.tasks.names("build") { metadata.isActive })
}

tasks.register("runActive") {
    group = "fabric"
    description = "Runs the client for the active Minecraft version."
    dependsOn(stonecutter.tasks.names("runClient") { metadata.isActive })
}

stonecutter parameters {
    val sdl = current.parsed >= "26.3"
    val is264 = current.parsed >= "26.4"
    val pipelineInBlaze3d = !sdl || is264

    // Minecraft 26.4 rendering, GUI, text, sound and fluid changes.
    replacements.string(is264, "texture_resources") {
        replace(
            "import net.minecraft.client.renderer.texture.DynamicTexture",
            "import net.minecraft.client.renderer.texture.TextureResources",
        )
        replace("DynamicTexture({", "TextureResources.from2dImage({")
        replace("DynamicTexture?", "TextureResources?")
        replace("DynamicTexture,", "TextureResources,")
        replace("it.textureView", "it.textureView()")
    }

    replacements.string(is264, "gui_pipeline") {
        replace("import net.minecraft.client.renderer.RenderPipelines", "import net.minecraft.client.gui.GuiPipeline")
        replace("RenderPipelines.GUI_TEXTURED", "GuiPipeline.TEXTURED")
        replace("RenderPipelines.GUI", "GuiPipeline.DEFAULT")
    }
    replacements.regex(is264, "gui_pipeline") {
        // A type colon must not match the Elvis expression ?: GuiPipeline.DEFAULT.
        replace("(?<!\\?): RenderPipeline\\b", ": GuiPipeline", "(?<!\\?): GuiPipeline\\b", ": RenderPipeline")
    }
    replacements.string(is264, "styled_text") {
        replace("}, Style.EMPTY)", "}, Unit, Style.EMPTY)")
    }

    replacements.string(is264) {
        replace(
            "net.minecraft.commands.SharedSuggestionProvider",
            "net.minecraft.commands.suggestions.SuggestionContext as SharedSuggestionProvider"
        )
        replace("SoundEvents.CAT_AMBIENT_BABY", "SoundEvents.BABY_CAT_SOUND_SET.ambientSound().get()")
        replace("import net.minecraft.tags.FluidTags", "import net.minecraft.world.level.material.Fluids")
        replace("FluidTags.WATER", "Fluids.WATER")
        replace("FluidTags.LAVA", "Fluids.LAVA")
        replace(
            "net.minecraft.client.renderer.RenderPipelines",
            "net.minecraft.client.renderer.pipeline.RenderPipelines"
        )
        // Fabric API level render context changes.
        replace("LevelRenderContext", "LevelSubmitContext")
    }

    val extractMethods = "(extractRenderState|extractBackground|extractWidgetRenderState|extractContents)"
    replacements.regex(is264, "gui_extraction") {
        replace(
            "\\b$extractMethods\\((\\w+): GuiGraphicsExtractor, mouseX: Int, mouseY: Int, deltaTicks: Float\\)",
            "\$1(\$2: GuiGraphicsExtractor)",
            "\\b$extractMethods\\((\\w+): GuiGraphicsExtractor\\)",
            "\$1(\$2: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, deltaTicks: Float)",
        )
        replace(
            "\\b$extractMethods\\((\\w+), mouseX, mouseY, deltaTicks\\)",
            "\$1(\$2)",
            "\\b$extractMethods\\((\\w+)\\)",
            "\$1(\$2, mouseX, mouseY, deltaTicks)",
        )
    }
    replacements.string(is264, "gui_extraction") {
        replace("this, context, mouseX, mouseY", "this, context, context.mouseX(), context.mouseY()")
        replace("{ ctx, a ->", "{ ctx ->")
        replace("RenderEvent.Overlay(ctx, a)", "RenderEvent.Overlay(ctx, ctx.deltaTracker())")
    }
    replacements.string(is264, "screen_extraction") {
        replace(
            "GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks, CallbackInfo",
            "GuiGraphicsExtractor context, CallbackInfo"
        )
    }
    replacements.string(is264, "container_extraction") {
        replace(
            "GuiGraphicsExtractor context, int mouseX, int mouseY, CallbackInfo",
            "GuiGraphicsExtractor context, CallbackInfo"
        )
        replace(
            "GuiGraphicsExtractor context, Slot slot, int x, int y, CallbackInfo",
            "GuiGraphicsExtractor context, Slot slot, CallbackInfo"
        )
    }

    // SDL input and Renderpearl package changes in Minecraft 26.3.
    replacements.string(sdl) {
        replace("InputConstants.Type.KEYSYM", "InputConstants.Type.KEYBOARD")
        replace("InputConstants.KEY_LSUPER", "InputConstants.KEY_LGUI")
        replace("InputConstants.KEY_RSUPER", "InputConstants.KEY_RGUI")
        replace("com.mojang.blaze3d.pipeline.BlendFunction", "com.mojang.renderpearl.api.pipeline.BlendFunction")
        replace("com.mojang.blaze3d.pipeline.ColorTargetState", "com.mojang.renderpearl.api.pipeline.ColorTargetState")
        replace(
            "com.mojang.blaze3d.pipeline.DepthStencilState",
            "com.mojang.renderpearl.api.pipeline.DepthStencilState"
        )
        replace("com.mojang.blaze3d.platform.CompareOp", "com.mojang.renderpearl.api.pipeline.CompareOp")
        replace("com.mojang.blaze3d.PrimitiveTopology", "com.mojang.renderpearl.api.pipeline.PrimitiveTopology")
        replace("com.mojang.blaze3d.textures.FilterMode", "com.mojang.renderpearl.api.textures.FilterMode")
    }
    replacements.string(sdl, "desktop_platform") {
        replace("import net.minecraft.util.Util", "import com.mojang.blaze3d.Blaze3D")
        replace("Util.getPlatform().openUri(", "Blaze3D.openUri(")
        replace("Util.getPlatform().openPath(", "Blaze3D.openPath(")
    }
    replacements.string(sdl, "name_tag_rendering") {
        replace(
            "import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;",
            "import net.minecraft.client.renderer.SubmitNodeCollection;"
        )
        replace("@Mixin(NameTagFeatureRenderer.class)", "@Mixin(SubmitNodeCollection.class)")
        replace("method = \"prepareText\"", "method = \"nameTag\"")
        replace(
            "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font\$PreparedText;",
            "Lnet/minecraft/client/renderer/feature/TextFeatureRenderer\$Content\$Text;<init>(FFLnet/minecraft/util/FormattedCharSequence;ZIII)V",
        )
    }
    replacements.string(sdl, "entity_overlay_shader") {
        replace("#moj_import", "#include")
    }
    replacements.regex(sdl, "enderman_type") {
        replace("\\bEnderMan\\b", "Enderman", "\\bEnderman\\b", "EnderMan")
    }
    replacements.regex(sdl, "swing_packet") {
        replace(
            "\\bServerboundSwingPacket\\b",
            "ServerboundPunchPacket",
            "\\bServerboundPunchPacket\\b",
            "ServerboundSwingPacket"
        )
    }
    replacements.string(!pipelineInBlaze3d) {
        replace("com.mojang.blaze3d.pipeline.RenderPipeline", "com.mojang.renderpearl.api.pipeline.RenderPipeline")
    }

    swaps["pose_rotation"] = when {
        !sdl -> "pose.mulPose(Axis.\$1.rotationDegrees(\$2))"
        else -> "pose.rotateDegrees(Axis.\$1, \$2)"
    }
    swaps["sound_resolve_method"] = when {
        is264 -> "method = \"resolveAndSelectSound\","
        sdl -> "method = \"getOrResolve\","
        else -> "method = \"resolve\","
    }
    val chatRenderArgs = if (!is264) "III" else "I"
    swaps["chat_render_method"] =
        "method = \"extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;" +
        "Lnet/minecraft/client/gui/Font;$chatRenderArgs" +
        "Lnet/minecraft/client/gui/components/ChatComponent\$DisplayMode;Z)V\","
}
