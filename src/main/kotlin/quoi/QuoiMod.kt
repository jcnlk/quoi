package quoi

import kotlinx.coroutines.CoroutineScope
import net.fabricmc.api.ClientModInitializer
import net.minecraft.client.Minecraft
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import quoi.annotations.AnnotationLoader
import quoi.api.commands.QuoiCommand
import quoi.api.events.GameEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.once
import quoi.config.Config
import quoi.module.ModuleManager
import quoi.utils.ui.hud.HudManager
import kotlin.coroutines.EmptyCoroutineContext

// todo add docs to some utils and apis
object QuoiMod : ClientModInitializer, EventListener {

    const val MOD_ID = "quoi"
    val mc: Minecraft get() = Minecraft.getInstance()
    val scope = CoroutineScope(EmptyCoroutineContext)
    val logger: Logger = LogManager.getLogger("quoi")

    override fun onInitializeClient() {
        ModuleManager.initialise(discoveryEntries("modules"))
        AnnotationLoader.load(discoveryEntries("initializers"))

        once<GameEvent.Load> {
            HudManager.init()
        }
        QuoiCommand.init()
        Config.load()
        ModuleManager.start()
    }

    private fun discoveryEntries(name: String): List<String> {
        val path = "/META-INF/quoi/$name"
        return checkNotNull(javaClass.getResourceAsStream(path)) { "Missing discovery index: $path" }
            .bufferedReader().use { it.readLines() }
    }
}
