package quoi.api.events.core

import java.util.concurrent.atomic.AtomicLong

/**
 * A single registration of a handler for [Event]s
 *
 * Created via the [on], [until], [once], or [repeated] extensions
 *
 * @param listener the owner of this subscription; gates dispatch via [EventListener.shouldHandle]
 * @param eventClass the runtime [Class] o the event being listened to
 * @param priority the execution order priority (see [Priority]). higher values run first
 * @param acceptCancelled accepts cancelled [CancellableEvent]s
 * @param packetClass only dispatches packets of this type, every event if `null`
 * @param callback the handler invoked with the event instance as its receiver
 */
class Subscription<T : Event>(
    val listener: EventListener,
    val eventClass: Class<*>,
    val priority: Int,
    val acceptCancelled: Boolean = false,
    val packetClass: Class<*>? = null,
    val callback: T.() -> Unit,
) {
    /**
     * Creation order, used for equal priorities
     */
    val id: Long = counter.incrementAndGet()

    /**
     * Whether this runs before [other]
     */
    fun comesBefore(other: Subscription<*>): Boolean =
        if (priority != other.priority) priority > other.priority else id < other.id

    /**
     * Adds this subscription so it receives events
     */
    fun register() = listener.subscribe(this)

    /**
     * Removes this subscription so it no longer receives events
     */
    fun unregister() = listener.unsubscribe(this)

    companion object {
        private val counter = AtomicLong()

        /**
         * [id] of the newest subscription
         */
        val latestId: Long
            get() = counter.get()
    }
}
