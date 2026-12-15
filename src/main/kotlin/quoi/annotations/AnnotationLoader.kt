package quoi.annotations

import quoi.QuoiMod.logger

object AnnotationLoader {
    fun load(classNames: List<String>) {
        classNames
            .map { Class.forName(it, false, Init::class.java.classLoader) }
            .sortedByDescending { it.getAnnotation(Init::class.java)?.priority ?: 0 }
            .forEach { clazz ->
                val error = runCatching {
                    clazz.getField("INSTANCE").get(null)
                }.recoverCatching {
                    Class.forName(clazz.name, true, clazz.classLoader)
                }.exceptionOrNull()
                if (error != null) {
                    logger.error("Failed to load ${clazz.name}")
                    error.printStackTrace()
                }
            }
    }
}
