package quoi.config

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.Locale
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively

internal class ConfigProfiles(
    private val configDirectory: File,
    private val legacyCollectionsDirectory: File,
    private val warn: (String, Exception) -> Unit
) {
    data class Entry(val name: String, val moduleFile: File, val settingsDirectory: File)

    private val profilesDirectory = File(configDirectory, "profiles")
    private val selectionFile = File(profilesDirectory, "selected.txt")
    private val namePattern = Regex("[a-z0-9_-]{1,32}")
    private val reloads = linkedMapOf<String, (File) -> ConfigChange>()

    var active = readSelection()
        private set

    fun names(): List<String> = listOf(DEFAULT) + profilesDirectory.listFiles().orEmpty().mapNotNull { directory ->
        if (!directory.name.startsWith(PROFILE_PREFIX)) return@mapNotNull null
        val name = directory.name.removePrefix(PROFILE_PREFIX)
        name.takeIf { it != DEFAULT && namePattern.matches(it) && profileExists(it) }
    }.sorted()

    // fall back to default if the saved selection can't be loaded
    @Suppress("TooGenericExceptionCaught")
    private fun readSelection(): Entry {
        return try {
            if (selectionFile.exists()) get(selectionFile.readText().trim()) else entry(DEFAULT)
        } catch (error: Exception) {
            warn("Could not read the selected config. Using '$DEFAULT'.", error)
            entry(DEFAULT)
        }
    }

    fun create(name: String, writeModules: (File) -> Unit): String {
        val normalized = normalize(name)
        val target = profileDirectory(normalized)
        require(normalized != DEFAULT && !target.exists()) { "Config '$normalized' already exists." }

        Files.createDirectories(profilesDirectory.toPath())
        val staging = Files.createTempDirectory(profilesDirectory.toPath(), ".profile-").toFile()
        try {
            val modules = File(staging, MODULE_CONFIG)
            writeModules(modules)
            check(modules.isFile) { "Could not write the module settings." }
            for (fileName in reloads.keys) {
                val source = File(active.settingsDirectory, fileName)
                if (!source.exists()) continue
                check(source.isFile) { "Expected $fileName to be a regular file." }
                source.copyTo(File(staging, fileName))
            }
            Files.move(staging.toPath(), target.toPath())
        } finally {
            staging.deleteRecursively()
        }
        return normalized
    }

    fun get(name: String): Entry {
        val normalized = normalize(name)
        require(profileExists(normalized)) { "Unknown config '$normalized'." }
        return entry(normalized)
    }

    fun select(config: Entry) {
        Files.createDirectories(profilesDirectory.toPath())
        writeConfigAtomically(selectionFile) { it.write(config.name) }
        active = config
    }

    @OptIn(ExperimentalPathApi::class)
    fun delete(config: Entry) {
        require(config.name != DEFAULT) { "You cannot delete the default config." }
        check(config != active) { "Switch to another config before deleting '${config.name}'." }

        val staging = Files.createTempDirectory(profilesDirectory.toPath(), ".deleted-")
        try {
            Files.move(config.settingsDirectory.toPath(), staging.resolve("config"))
        } finally {
            try {
                staging.deleteRecursively()
            } catch (error: IOException) {
                warn("Could not clean up deleted config '${config.name}'.", error)
            }
        }
    }

    /**
     * Adds [fileName] to every profile
     *
     * @param prepare reads the file of the next profile, it may not exist
     */
    fun registerFile(fileName: String, prepare: (File) -> ConfigChange) {
        reloads[fileName] = prepare
    }

    fun prepareReloads(config: Entry): List<ConfigChange> = reloads.map { (fileName, prepare) ->
        prepare(File(config.settingsDirectory, fileName))
    }

    private fun normalize(name: String): String {
        val normalized = name.lowercase(Locale.ROOT)
        require(namePattern.matches(normalized)) {
            "Use 1–32 letters, numbers, underscores or hyphens."
        }
        return normalized
    }

    private fun profileExists(name: String) = name == DEFAULT ||
        File(profileDirectory(name), MODULE_CONFIG).isFile

    private fun profileDirectory(name: String) = File(profilesDirectory, "$PROFILE_PREFIX$name")

    private fun entry(name: String): Entry {
        val directory = if (name == DEFAULT) null else profileDirectory(name)
        return Entry(name, File(directory ?: configDirectory, MODULE_CONFIG), directory ?: legacyCollectionsDirectory)
    }

    companion object {
        const val DEFAULT = "default"
        private const val PROFILE_PREFIX = "profile-"
        private const val MODULE_CONFIG = "quoi-config.json"
    }
}

internal class ConfigChange(val apply: () -> Unit, val rollback: () -> Unit)
