package quoi.api.events.core

import kotlinx.coroutines.CoroutineScope
import net.minecraft.network.protocol.Packet
import quoi.api.events.PacketEvent
import quoi.api.events.TickEvent
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * Anything that can own [Subscription].
 */
interface EventListener {

    /**
     * Whether this listener should currently receive events
     */
    val running: Boolean
        get() = true

    /**
     * Checked for every event before it is delivered
     */
    fun shouldHandle(event: Event): Boolean = running

    /**
     * Client thread scope for everything this listener does over time
     */
    val asyncScope: CoroutineScope
        get() = sharedAsyncScope

    /**
     * Adds a [Subscription] of this listener
     */
    fun subscribe(subscription: Subscription<*>) = EventManager.register(subscription)

    /**
     * Removes a [Subscription] of this listener
     */
    fun unsubscribe(subscription: Subscription<*>) = EventManager.unregister(subscription)
}

/**
 * Subscribes to every dispatch of [Event]
 */
inline fun <reified T : Event> EventListener.on(
    priority: Int = 0,
    acceptCancelled: Boolean = false,
    register: Boolean = true,
    noinline block: T.() -> Unit
): Subscription<T> {
    val sub = Subscription(this, T::class.java, priority, acceptCancelled, callback = block)
    if (register) sub.register()
    return sub
}

/**
 * Subscribes to [Event] until [block] returns true
 */
inline fun <reified T : Event> EventListener.until(
    priority: Int = 0,
    acceptCancelled: Boolean = false,
    noinline block: T.() -> Boolean
): Subscription<T> = on<T>(priority, acceptCancelled) {
    if (block(this)) unregister()
}

/**
 * Subscribes to [Event] for one dispatch
 */
inline fun <reified T : Event> EventListener.once(
    priority: Int = 0,
    acceptCancelled: Boolean = false,
    noinline block: T.() -> Unit
): Subscription<T> = on<T>(priority, acceptCancelled) {
    unregister()
    block(this)
}

/**
 * Subscribes to [Event] for [times] dispatches
 */
inline fun <reified T : Event> EventListener.repeated(
    times: Int,
    priority: Int = 0,
    acceptCancelled: Boolean = false,
    noinline block: T.() -> Unit
): Subscription<T> {
    require(times > 0) { "times must be > 0" }
    var i = 0
    return until<T>(priority, acceptCancelled) {
        block(this)
        ++i >= times
    }
}

/**
 * Runs [block] every [ticks] client ticks
 */
fun EventListener.every(ticks: Int, block: () -> Unit): Subscription<TickEvent.End> {
    var passed = 0
    return on<TickEvent.End> {
        if (++passed < ticks) return@on
        passed = 0
        block()
    }
}

/**
 * [on] for a single packet type
 */
@JvmName("onPacket")
inline fun <reified E, reified P : Packet<*>> EventListener.on(
    priority: Int = 0,
    acceptCancelled: Boolean = false,
    register: Boolean = true,
    noinline block: PacketScope<E, P>.() -> Unit
): Subscription<E> where E : Event, E : PacketEvent {
    val sub = Subscription<E>(this, E::class.java, priority, acceptCancelled, P::class.java) {
        block(PacketScope(this, packet as P))
    }
    if (register) sub.register()
    return sub
}

/**
 * [until] filtered to packets
 */
@JvmName("untilPacket")
inline fun <reified E, reified P : Packet<*>> EventListener.until(
    priority: Int = 0,
    acceptCancelled: Boolean = false,
    noinline block: PacketScope<E, P>.() -> Boolean
): Subscription<E> where E : Event, E : PacketEvent = on<E, P>(priority, acceptCancelled) {
    if (block(this)) unregister()
}

/**
 * Subscribes to the first dispatch with a matching packet
 */
@JvmName("oncePacket")
inline fun <reified E, reified P : Packet<*>> EventListener.once(
    priority: Int = 0,
    acceptCancelled: Boolean = false,
    noinline block: PacketScope<E, P>.() -> Unit
): Subscription<E> where E : Event, E : PacketEvent = on<E, P>(priority, acceptCancelled) {
    unregister()
    block(this)
}

/**
 * Subscribes to every dispatch of [Event] and tracks a value
 *
 * [block] is executed on every event dispatch receiving the previous value and must return the new value
 */
inline fun <reified E : Event, V> EventListener.trackedBy(
    defaultValue: V,
    priority: Int = 0,
    acceptCancelled: Boolean = false,
    noinline block: E.(prev: V) -> V
): ReadWriteProperty<Any?, V> = object : ReadWriteProperty<Any?, V> {
    @Volatile
    private var value = defaultValue

    init {
        on<E>(priority, acceptCancelled) {
            value = block(this, value)
        }
    }

    override fun getValue(thisRef: Any?, property: KProperty<*>): V = value
    override fun setValue(thisRef: Any?, property: KProperty<*>, value: V) {
        this.value = value
    }
}

/**
 * [trackedBy] filtered to packets
 */
@JvmName("trackedByPacket")
inline fun <reified E, reified P : Packet<*>, V> EventListener.trackedBy(
    defaultValue: V,
    priority: Int = 0,
    acceptCancelled: Boolean = false,
    noinline block: PacketScope<E, P>.(prev: V) -> V
): ReadWriteProperty<Any?, V> where E : Event, E : PacketEvent = object : ReadWriteProperty<Any?, V> {
    @Volatile
    private var value = defaultValue

    init {
        on<E, P>(priority, acceptCancelled) {
            value = block(value)
        }
    }

    override fun getValue(thisRef: Any?, property: KProperty<*>): V = value
    override fun setValue(thisRef: Any?, property: KProperty<*>, value: V) {
        this.value = value
    }
}
