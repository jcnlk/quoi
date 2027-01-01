package quoi.api.events.core

import java.util.concurrent.ConcurrentHashMap

/**
 * Holds every [Subscription] registered for a single [Event] type.
 * All elements are ordered by [Subscription.comesBefore]
 */
class SubscriptionRegistry<T : Event> {
    private val subscriptions = mutableListOf<Subscription<T>>()

    @Volatile
    var dispatchSnapshot: Array<Subscription<T>> = emptyArray()
        private set

    // dispatchSnapshot filtered by packet type, built on first use
    @Volatile
    private var packetSnapshots = ConcurrentHashMap<Class<*>, Array<Subscription<T>>>()

    /**
     * Every [Subscription] that wants [packet], all of them if it is `null`
     */
    fun snapshotFor(packet: Class<*>?): Array<Subscription<T>> {
        if (packet == null) return dispatchSnapshot
        return packetSnapshots.computeIfAbsent(packet) {
            dispatchSnapshot
                .filter { it.packetClass == null || it.packetClass.isAssignableFrom(packet) }
                .toTypedArray()
        }
    }

    private fun update() {
        dispatchSnapshot = subscriptions.toTypedArray()
        packetSnapshots = ConcurrentHashMap()
    }

    @Synchronized
    fun add(subscription: Subscription<T>) {
        if (subscription in subscriptions) return
        val index = subscriptions.indexOfFirst(subscription::comesBefore)
        subscriptions.add(if (index == -1) subscriptions.size else index, subscription)
        update()
    }

    @Synchronized
    fun remove(subscription: Subscription<T>) {
        if (subscriptions.remove(subscription)) update()
    }
}
