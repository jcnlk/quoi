package quoi.utils

import kotlinx.coroutines.delay
import quoi.api.events.core.EventListener
import quoi.api.events.core.wait
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

enum class DelayUnit(val suffix: String, val millis: Long) {
    Ticks("t", 50L),
    Millis("ms", 1L),
}

/**
 * Random delay between [min] and [max], values near the middle are more likely
 */
class RandomDelay(from: Int, to: Int, val unit: DelayUnit = DelayUnit.Ticks) {
    val min = minOf(from, to).coerceAtLeast(0)
    val max = maxOf(from, to).coerceAtLeast(0)

    /**
     * In [unit]s
     */
    fun next(random: Random = Random.Default): Int {
        if (min == max) return min
        val t = (random.nextDouble() + random.nextDouble()) / 2.0
        return (min + t * (max - min)).roundToInt()
    }

    fun nextMillis(random: Random = Random.Default): Long = next(random) * unit.millis

    override fun toString() = if (min == max) "$min${unit.suffix}" else "$min - $max${unit.suffix}"
}

/**
 * For `rangeSlider` values
 */
fun Pair<Int, Int>.ticks() = RandomDelay(first, second, DelayUnit.Ticks)

fun Pair<Int, Int>.millis() = RandomDelay(first, second, DelayUnit.Millis)

fun IntRange.ticks() = RandomDelay(first, last, DelayUnit.Ticks)
fun IntRange.millis() = RandomDelay(first, last, DelayUnit.Millis)

/**
 * Cooldown that rolls a new [delay] on every [reset], starts out ready
 */
class DelayTimer(private val delay: () -> RandomDelay) {
    private var readyAt = 0L

    fun ready(): Boolean = System.currentTimeMillis() >= readyAt

    fun reset() {
        readyAt = System.currentTimeMillis() + delay().nextMillis()
    }

    fun clear() {
        readyAt = 0L
    }
}

/**
 * Millisecond delays aren't rounded to ticks
 */
suspend fun EventListener.wait(randomDelay: RandomDelay) {
    when (randomDelay.unit) {
        DelayUnit.Ticks -> wait(randomDelay.next())
        DelayUnit.Millis -> delay(randomDelay.nextMillis().milliseconds)
    }
}
