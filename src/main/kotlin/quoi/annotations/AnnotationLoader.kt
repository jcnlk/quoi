package quoi.annotations

import io.github.classgraph.ScanResult
import quoi.QuoiMod.logger

object AnnotationLoader {
    fun load(scan: ScanResult) {
        scan.getClassesWithAnnotation(Init::class.java.name)
            .map { Class.forName(it.name, false, Init::class.java.classLoader) }
            .sortedByDescending { it.getAnnotation(Init::class.java)?.priority ?: 0 }
            .forEach { clazz ->
                runCatching {
                    clazz.getField("INSTANCE").get(null)
                }.recoverCatching {
                    Class.forName(clazz.name, true, clazz.classLoader)
                }.getOrElse { e -> logger.error("Failed to load ${clazz.name}"); e.printStackTrace() }
            }
    }
}
