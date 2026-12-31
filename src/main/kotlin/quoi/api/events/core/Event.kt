package quoi.api.events.core

import quoi.module.Feature

// todo clean up all events and usages some day.

/**
 * Base class for everything that can be posted through [EventManager]
 */
abstract class Event {

    /**
     * The [Subscription] currently handling this event.
     * Used by [unregister]
     */
    var subscription: Subscription<*>? = null

    /**
     * True once [EventManager] has finished dispatching this event to every [Subscription]
     */
    var completed: Boolean = false

    /**
     * Unregisters the [Subscription] currently handling this event.
     */
    fun unregister() {
        subscription?.unregister()
    }

    /**
     * Dispatches this event to every [Subscription]
     *
     * @return `true` if the event is [CancellableEvent] and was cancelled. otherwise `false`
     */
    fun post(): Boolean {
        return EventManager.post(this)
    }
}

/**
 * An event about the player's location. Reaches every [Feature] that is switched on, even outside its area
 */
abstract class UnfilteredEvent : Event()
