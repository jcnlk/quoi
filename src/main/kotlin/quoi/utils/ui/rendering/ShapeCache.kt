package quoi.utils.ui.rendering

/**
 * Keeps the vertices of shapes that stay the same between frames.
 *
 * Shapes are only kept once they are drawn a second time, so animations don't fill it.
 * Unused ones are gone after two [LIFETIME]s.
 */
internal class ShapeCache {

    // everything a shape depends on as raw bits
    class Key(private val values: IntArray) {
        fun set(index: Int, value: Float) {
            values[index] = value.toRawBits()
        }

        fun set(index: Int, value: Int) {
            values[index] = value
        }

        fun copy() = Key(values.copyOf())
        override fun hashCode() = values.contentHashCode()
        override fun equals(other: Any?) = other is Key && values.contentEquals(other.values)
    }

    class Shape(
        val vertices: FloatArray,
        val colours: IntArray,
        val minX: Float,
        val minY: Float,
        val maxX: Float,
        val maxY: Float
    )

    private var current = HashMap<Key, Shape>()
    private var previous = HashMap<Key, Shape>()
    private var seen = HashSet<Int>()
    private var agedAt = 0L

    fun find(key: Key): Shape? {
        current[key]?.let { return it }
        return previous[key]?.also { current[key.copy()] = it }
    }

    /**
     * Whether [key] was drawn before. Limited because slowly changing colours could still fill it
     */
    fun isWorthKeeping(key: Key): Boolean = current.size < MAX_SHAPES && !seen.add(key.hashCode())

    fun keep(key: Key, shape: Shape) {
        current[key.copy()] = shape
    }

    fun age(now: Long) {
        if (now - agedAt < LIFETIME) return
        agedAt = now
        previous = current
        current = HashMap()
        seen = HashSet()
    }

    private companion object {
        const val LIFETIME = 1000L
        const val MAX_SHAPES = 2000
    }
}
