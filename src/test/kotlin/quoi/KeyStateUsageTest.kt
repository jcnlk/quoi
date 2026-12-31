package quoi

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Only InputLocks may change the real key state since it also has to be restored
 */
class KeyStateUsageTest {
    private val allowed = setOf("utils/skyblock/player/InputLocks.kt")
    private val keyState =
        Regex("""\.isDown\s*=[^=]|\.setDown\(|KeyMapping\.(releaseAll|setAll|set|restoreToggle\w+)\(""")

    @Test
    fun `only the input locks change the state of a key`() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "src/main/kotlin/quoi") }
            .first { it.isDirectory }
        val files = root.walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue(files.size > 100, "Sources not found in $root")
        val offenders = files
            .filter { it.relativeTo(root).invariantSeparatorsPath !in allowed }
            .filter { file -> keyState.containsMatchIn(file.readText()) }
            .map { it.relativeTo(root).invariantSeparatorsPath }
        assertEquals(emptyList(), offenders, "Change KeyEvent.Input or KeyEvent.Hold instead")
    }
}
