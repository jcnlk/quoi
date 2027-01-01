package quoi.api.events.core

import quoi.QuoiMod.logger
import quoi.api.events.PacketEvent
import java.util.concurrent.ConcurrentHashMap

/**
 * Central dispatcher.
 * Owns one [SubscriptionRegistry] per event class.
 */
object EventManager {
    private val registries = ConcurrentHashMap<Class<*>, SubscriptionRegistry<*>>()

    /**
     * Gets registry for [eventClass]
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : Event> getRegistry(eventClass: Class<*>): SubscriptionRegistry<T> {
        return registries.computeIfAbsent(eventClass) { SubscriptionRegistry<T>() } as SubscriptionRegistry<T>
    }

    /**
     * Dispatches [event] to its [Subscription]s in [Subscription.priority] order skipping any that aren't
     * eligible. Stops early if a [CancellableEvent] gets cancelled.
     *
     * A listener started by [event] still receives it, but a [Subscription] created by it doesn't.
     *
     * @return `true` if the event is [CancellableEvent] and was cancelled. otherwise `false`
     */
    fun <T : Event> post(event: T): Boolean {
        val registry = registries[event::class.java] ?: return false

        event.completed = false

        val latestId = Subscription.latestId
        val packet = (event as? PacketEvent)?.packet?.javaClass
        var all = registry.dispatchSnapshot
        var subs = registry.snapshotFor(packet)
        var i = 0
        while (i < subs.size) {
            val sub = subs[i++]
            if (sub.id > latestId) continue
            if (event is CancellableEvent && event.cancelled && !sub.acceptCancelled) continue
            if (!sub.listener.shouldHandle(event)) continue

            deliver(event, sub)

            if (registry.dispatchSnapshot !== all) {
                all = registry.dispatchSnapshot
                subs = registry.snapshotFor(packet)
                i = subs.indexOfFirst(sub::comesBefore)
                if (i == -1) break
            }
        }

        event.subscription = null
        event.completed = true
        return if (event is CancellableEvent) event.cancelled else false
    }

    internal fun <T : Event> deliver(event: T, sub: Subscription<*>) {
        event.subscription = sub

        // one failing listener shouldn't stop the others or crash the game
        @Suppress("TooGenericExceptionCaught")
        try {
            @Suppress("UNCHECKED_CAST")
            (sub.callback as T.() -> Unit).invoke(event)
        } catch (e: Exception) {
            logger.error("Err in ${sub.listener::class.simpleName} ${event::class.simpleName}", e)
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun register(sub: Subscription<*>) {
        getRegistry<Event>(sub.eventClass).add(sub as Subscription<Event>)
    }

    @Suppress("UNCHECKED_CAST")
    fun unregister(sub: Subscription<*>) {
        (registries[sub.eventClass] as? SubscriptionRegistry<Event>)?.remove(sub as Subscription<Event>)
    }
}
