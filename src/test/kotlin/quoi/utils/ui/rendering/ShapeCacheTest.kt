package quoi.utils.ui.rendering

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ShapeCacheTest {
    private val cache = ShapeCache()
    private val key = ShapeCache.Key(IntArray(2))
    private val shape = ShapeCache.Shape(FloatArray(0), IntArray(0), 0f, 0f, 0f, 0f)

    private fun key(x: Float) = key.also { it.set(0, x) }

    @Test
    fun `a shape is only worth keeping when it is drawn again`() {
        assertFalse(cache.isWorthKeeping(key(1f)))
        assertFalse(cache.isWorthKeeping(key(2f)))
        assertTrue(cache.isWorthKeeping(key(1f)))
    }

    @Test
    fun `it is found by its values even though the key is used for other shapes`() {
        cache.keep(key(1f), shape)
        assertNull(cache.find(key(2f)))
        assertSame(shape, cache.find(key(1f)))
    }

    @Test
    fun `shapes that change all the time cannot fill it without a limit`() {
        var kept = 0
        for (i in 1..10_000) {
            val key = key(i.toFloat())
            cache.isWorthKeeping(key)
            if (!cache.isWorthKeeping(key)) break
            cache.keep(key, shape)
            kept++
        }
        assertTrue(kept in 1_000 until 10_000)

        repeat(2) { cache.age(now = 1_000L * (it + 1)) }
        cache.isWorthKeeping(key(1f))
        assertTrue(cache.isWorthKeeping(key(1f)))
    }

    @Test
    fun `it stays while it is drawn and goes when it isn't anymore`() {
        cache.age(now = 1_000)
        cache.keep(key(1f), shape)
        cache.age(now = 1_500)

        for (now in listOf(2_000L, 3_000L, 4_000L)) {
            cache.age(now)
            assertSame(shape, cache.find(key(1f)))
        }

        cache.age(now = 5_000)
        cache.age(now = 6_000)
        assertNull(cache.find(key(1f)))
    }
}
