package quoi

import io.github.classgraph.ClassGraph
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineScope
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.loader.api.FabricLoader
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

// todo add docs to some utils and apis
object QuoiMod : ClientModInitializer, EventListener {

    const val MOD_ID = "quoi"
    val mc: Minecraft get() = Minecraft.getInstance()
    val scope = CoroutineScope(EmptyCoroutineContext)
    val logger: Logger = LogManager.getLogger("quoi")

    override fun onInitializeClient() {
        val mod = FabricLoader.getInstance().getModContainer(MOD_ID)
            .orElseThrow { IllegalStateException("Fabric could not find the $MOD_ID mod container") }
        ClassGraph()
            .enableClasspathEntries(mod.rootPaths.map { it.toUri() })
            .disableNestedJarScanning()
            .enableClassInfo()
            .enableAnnotationInfo()
            .acceptPackages("quoi")
            .scan()
            .use { scan ->
                ModuleManager.initialise(scan)
                AnnotationLoader.load(scan)
            }

        once<GameEvent.Load> {
            HudManager.init()
        }
        QuoiCommand.init()
        Config.load()
    }
}
