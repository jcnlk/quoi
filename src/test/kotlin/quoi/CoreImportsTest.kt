package quoi

import org.junit.jupiter.api.Test
import java.io.File
import kotlin.test.assertEquals

/**
 * The core must not depend on modules. They pass what it needs, for example with `onValueChanged`, or react to an event
 */
class CoreImportsTest {
    private val sources = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { it.resolve("src/main/kotlin/quoi") }
        .first { it.isDirectory }

    @Test
    fun `core files do not import features`() {
        val found = listOf("api", "config", "utils")
            .flatMap { sources.resolve(it).walk() }
            .filter { it.extension == "kt" }
            .filter { file -> file.useLines { lines -> lines.any { it.startsWith("import quoi.module.impl.") } } }
            .map { it.relativeTo(sources).invariantSeparatorsPath }

        assertEquals(emptyList(), found)
    }
}
