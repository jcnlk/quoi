package quoi.utils.ui.rendering

import java.io.FileNotFoundException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * modified Odin (BSD-3-Clause)
 * copyright (c) 2025, odtheking
 * original: https://github.com/odtheking/Odin/blob/6d8e1bf43635ce4c8723f109052acf16a5c776f0/src/main/kotlin/com/odtheking/odin/utils/ui/rendering/Font.kt
 */
class Font {
    val name: String
    private val resourcePath: String?
    private val cachedBytes: ByteArray?
    private val hasFile: Boolean

    constructor(name: String, resourcePath: String) {
        this.name = name
        this.resourcePath = resourcePath
        this.cachedBytes = null
        this.hasFile = true
    }

    constructor(name: String, inputStream: InputStream) {
        this.name = name
        this.resourcePath = null
        this.cachedBytes = inputStream.use { it.readBytes() }
        this.hasFile = true
    }

    constructor(name: String) {
        this.name = name
        this.resourcePath = null
        this.cachedBytes = null
        this.hasFile = false
    }

    fun buffer(): ByteBuffer {
        if (!hasFile) return ByteBuffer.allocateDirect(0)
        val bytes = cachedBytes ?: run {
            val stream =
                this::class.java.getResourceAsStream(resourcePath!!) ?: throw FileNotFoundException(resourcePath)
            stream.use { it.readBytes() }
        }

        return ByteBuffer.allocateDirect(bytes.size)
            .order(ByteOrder.nativeOrder())
            .put(bytes)
            .flip() as ByteBuffer
    }

    override fun hashCode(): Int {
        return name.hashCode()
    }

    override fun equals(other: Any?): Boolean {
        return other is Font && name == other.name
    }
}
