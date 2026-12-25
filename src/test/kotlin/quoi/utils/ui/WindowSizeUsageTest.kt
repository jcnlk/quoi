package quoi.utils.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Features reading the window size would bring back their own scaling
 */
class WindowSizeUsageTest {
    private val allowed = setOf(
        "utils/ui/layout/Viewports.kt",
        "utils/ui/rendering/McBackend.kt",
        // line width in the world
        "utils/render/WorldRenderContextUtils.kt",
        // Minecraft's own chat
        "utils/ChatUtils.kt",
    )
    private val windowSize =
        Regex(
            """window\.(width|height|screenWidth|screenHeight|guiScale\w*)\b|getWindow\(\)\.get\w*(Width|Height|Scale)"""
        )

    @Test
    fun `only the viewport reads the window size`() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "src/main/kotlin/quoi") }
            .first { it.isDirectory }
        val files = root.walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue(files.size > 100, "Sources not found in $root")
        val offenders = files
            .filter { it.relativeTo(root).invariantSeparatorsPath !in allowed }
            .filter { file -> windowSize.containsMatchIn(file.readText()) }
            .map { it.relativeTo(root).invariantSeparatorsPath }
        assertEquals(emptyList(), offenders, "Use ui.main or Viewports instead")
    }
}
