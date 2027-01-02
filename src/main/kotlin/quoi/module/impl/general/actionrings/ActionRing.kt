package quoi.module.impl.general.actionrings

import com.google.gson.annotations.JsonAdapter
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.Direction.Axis
import net.minecraft.util.Mth
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import quoi.api.colour.Colour
import quoi.config.TypeNamed
import quoi.utils.Shortcuts
import quoi.utils.sq
import java.util.Locale

/**
 * Stored with Gson, so subclasses need a no-arg constructor and plain fields
 */
@JsonAdapter(ActionRingAdapter::class)
abstract class ActionRing :
    TypeNamed,
    Shortcuts {
    var pos: Vec3 = Vec3.ZERO
    var radius: Float = 0.5f
    var height: Float = 0.1f

    var delay: Int = 0
    var ground: Boolean = false

    @Transient
    var triggered: Boolean = false

    @Transient
    private var box: AABB? = null

    val aabb: AABB
        get() = box ?: AABB(
            pos.x - radius,
            pos.y,
            pos.z - radius,
            pos.x + radius,
            pos.y + height,
            pos.z + radius
        ).also { box = it }

    abstract val colour: Colour

    open val priority: Int get() = 0

    /**
     * Runs right away instead of queueing, unless it has a delay or waits for ground
     */
    open val instant: Boolean get() = false

    open val args: List<String> get() = emptyList()

    open fun capture(player: LocalPlayer): String? = null

    open fun recapture(player: LocalPlayer): String? = capture(player)

    /**
     * Returns false to retry next tick
     */
    abstract fun execute(runner: RingRunner): Boolean

    protected open fun applyOwnArg(arg: RingArgs.Arg): String? = unknown(arg)

    open fun validate(): String? = null

    open fun describe(): String = ""

    protected open fun ownArgValue(key: String): String? = null

    fun argValue(key: String): String? = when (key) {
        "pos_x" -> pos.x.plain()
        "pos_y" -> pos.y.plain()
        "pos_z" -> pos.z.plain()
        "radius" -> radius.plain()
        "height" -> height.plain()
        "delay" -> delay.toString()
        "ground" -> ground.toString()
        else -> ownArgValue(key)
    }

    fun applyArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "pos_x" -> posArg(arg, Axis.X)
        "pos_y" -> posArg(arg, Axis.Y)
        "pos_z" -> posArg(arg, Axis.Z)
        "radius" -> sizeArg(arg) { radius = it }
        "height" -> sizeArg(arg) { height = it }
        "delay" -> ticksArg(arg, 0) { delay = it }
        "ground" -> flagArg(arg) { ground = it }
        else -> applyOwnArg(arg)
    }

    fun moveTo(position: Vec3) {
        pos = position
        invalidate()
    }

    private fun invalidate() {
        box = null
    }

    fun contains(point: Vec3): Boolean {
        val b = aabb
        return point.x >= b.minX && point.x <= b.maxX &&
            point.y >= b.minY && point.y <= b.maxY &&
            point.z >= b.minZ && point.z <= b.maxZ
    }

    /**
     * Also counts passing through the ring between two ticks
     */
    fun entered(from: Vec3?, to: Vec3): Boolean {
        if (contains(to)) return true
        if (from == null || from.distanceToSqr(to) > MAX_SWEEP.sq) return false
        return aabb.clip(from, to).isPresent
    }

    protected fun unknown(arg: RingArgs.Arg) = "Unknown setting ${arg.key}."

    protected fun invalid(expected: String) = "Enter $expected."

    protected inline fun <T : Any> assign(value: T?, expected: String, store: (T) -> Unit): String? {
        if (value == null) return invalid(expected)
        store(value)
        return null
    }

    private fun posArg(arg: RingArgs.Arg, axis: Axis) =
        assign(RingArgs.double(arg.value), "a coordinate") { moveTo(pos.with(axis, it)) }

    private inline fun sizeArg(arg: RingArgs.Arg, store: (Float) -> Unit) =
        assign(RingArgs.float(arg.value, 0.1f, MAX_SIZE), "a size from 0.1 to $MAX_SIZE") {
            store(it)
            invalidate()
        }

    protected inline fun ticksArg(arg: RingArgs.Arg, min: Int, store: (Int) -> Unit) =
        assign(RingArgs.int(arg.value, min, MAX_TICKS), "ticks from $min to $MAX_TICKS", store)

    protected inline fun flagArg(arg: RingArgs.Arg, store: (Boolean) -> Unit) =
        assign(RingArgs.bool(arg.value), "true or false", store)

    protected inline fun yawArg(arg: RingArgs.Arg, store: (Float) -> Unit) =
        assign(RingArgs.float(arg.value, -360f, 360f), "a yaw from -180 to 180") { store(Mth.wrapDegrees(it)) }

    protected inline fun pitchArg(arg: RingArgs.Arg, store: (Float) -> Unit) =
        assign(RingArgs.float(arg.value, -90f, 90f), "a pitch from -90 to 90", store)

    protected fun Float.degrees(): String = "${String.format(Locale.ROOT, "%.1f", this).removeSuffix(".0")}°"

    protected fun ticksText(ticks: Int): String = if (ticks == 1) "1 tick" else "$ticks ticks"

    protected fun Float.plain(): String = toString().removeSuffix(".0")

    protected fun Double.plain(): String = toString().removeSuffix(".0")

    companion object {
        const val MAX_SIZE = 16f
        const val MAX_TICKS = 1200
        private const val MAX_SWEEP = 3.0

        val COMMON_ARGS = listOf("pos_x", "pos_y", "pos_z", "radius", "height", "delay", "ground")
    }
}
