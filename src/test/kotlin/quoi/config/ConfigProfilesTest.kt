package quoi.config

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class ConfigProfilesTest {
    @TempDir
    lateinit var directory: File

    private fun profiles() = ConfigProfiles(File(directory, "game"), File(directory, "legacy")) { message, error ->
        throw AssertionError(message, error)
    }

    @Test
    fun `profiles snapshot current settings and keep writes isolated after selection`() {
        val original = profiles()
        val originalModules = original.active.moduleFile.apply {
            parentFile.mkdirs()
            writeText("previous save")
        }
        assertEquals(File(directory, "game/quoi-config.json"), originalModules)

        val files = listOf(
            "custom_triggers.json",
            "leap_presets.json",
            "route_nodes.json",
            "dungeonbreaker_blocks.json"
        )
        val originalSettings = original.active.settingsDirectory
        assertEquals(File(directory, "legacy"), originalSettings)
        originalSettings.mkdirs()
        for (name in files) {
            File(originalSettings, name).writeText(name)
        }
        val sharedLog = File(directory, "legacy/autocroesus_loot.json").apply { writeText("loot") }

        assertEquals("mage", original.create("Mage") { it.writeText("current settings") })
        assertEquals(listOf("default", "mage"), original.names())
        assertEquals("default", original.active.name)

        original.select(original.get("MAGE"))
        assertEquals("mage", original.active.name)
        assertEquals("previous save", originalModules.readText())

        val mage = profiles()
        assertEquals(original.active, mage.active)
        assertEquals("current settings", mage.active.moduleFile.readText())
        assertEquals(mage.active.moduleFile.parentFile, mage.active.settingsDirectory)
        assertFalse(File(mage.active.settingsDirectory, sharedLog.name).exists())
        for (name in files) {
            val file = File(mage.active.settingsDirectory, name)
            assertEquals(name, file.readText())
            file.writeText("mage settings")
            assertEquals(name, File(originalSettings, name).readText())
        }
        assertEquals("loot", sharedLog.readText())

        mage.create("archer") { it.writeText("archer settings") }
        mage.select(mage.get("archer"))
        val archer = profiles()
        assertEquals("mage settings", File(archer.active.settingsDirectory, "custom_triggers.json").readText())
        archer.select(archer.get("default"))
        assertEquals("previous save", archer.active.moduleFile.readText())
    }

    @Test
    fun `failed creation cleans up staging and preserves the selected profile`() {
        val profiles = profiles()
        profiles.create("mage") { it.writeText("mage settings") }
        profiles.select(profiles.get("mage"))

        assertFailsWith<IOException> {
            profiles.create("archer") {
                it.writeText("partial settings")
                throw IOException("disk write failed")
            }
        }

        assertEquals(listOf("default", "mage"), profiles.names())
        assertEquals("mage", profiles.active.name)
        assertEquals(setOf("profile-mage", "selected.txt"), File(directory, "game/profiles").list()?.toSet())
    }

    @Test
    fun `invalid names and duplicate profiles leave the original profile untouched`() {
        val profiles = profiles()
        profiles.create("mage") { it.writeText("original") }
        profiles.select(profiles.get("mage"))

        for (invalid in listOf("../mage", "", "mage/archer", "a".repeat(33), "default", "Mage")) {
            assertFailsWith<IllegalArgumentException> {
                profiles.create(invalid) { error("Should not write a profile") }
            }
        }
        assertFailsWith<IllegalArgumentException> { profiles.get("archer") }
        assertEquals("mage", profiles.active.name)
        assertEquals("original", profiles().active.moduleFile.readText())
    }

    @Test
    fun `only inactive named configs can be deleted`() {
        val profiles = profiles()
        profiles.create("-Mage") { it.writeText("mage settings") }
        val mage = profiles.get("-mage")
        profiles.select(mage)

        assertFailsWith<IllegalArgumentException> { profiles.delete(profiles.get("default")) }
        assertFailsWith<IllegalStateException> { profiles.delete(mage) }
        assertEquals("mage settings", mage.moduleFile.readText())

        profiles.select(profiles.get("default"))
        profiles.delete(mage)
        assertEquals(listOf("default"), profiles.names())
        assertFalse(mage.settingsDirectory.exists())
    }

    @Test
    fun `missing profile falls back to the legacy files and preserves the selection`() {
        val game = File(directory, "game")
        val selection = File(game, "profiles/selected.txt").apply {
            parentFile.mkdirs()
            writeText("mage")
        }
        val warnings = mutableListOf<String>()
        val profiles = ConfigProfiles(game, game) { message, _ -> warnings.add(message) }

        assertEquals("default", profiles.active.name)
        assertEquals(File(game, "quoi-config.json"), profiles.active.moduleFile)
        assertEquals("mage", selection.readText())
        assertEquals(1, warnings.size)
    }
}
