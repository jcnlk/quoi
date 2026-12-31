package quoi.api.events.core

/**
 * Holds every [Subscription] registered for a single [Event] type.
 * All elements are ordered by [Subscription.comesBefore]
 */
class SubscriptionRegistry<T : Event> {
    private val subscriptions = mutableListOf<Subscription<T>>()

    @Volatile
    var dispatchSnapshot: Array<Subscription<T>> = emptyArray()
        private set

    @Synchronized
    fun add(subscription: Subscription<T>) {
        if (subscription in subscriptions) return
        val index = subscriptions.indexOfFirst(subscription::comesBefore)
        subscriptions.add(if (index == -1) subscriptions.size else index, subscription)
        dispatchSnapshot = subscriptions.toTypedArray()
    }

    @Synchronized
    fun remove(subscription: Subscription<T>) {
        if (subscriptions.remove(subscription)) {
            dispatchSnapshot = subscriptions.toTypedArray()
        }
    }
}
