package quoi.module

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import quoi.QuoiMod.logger
import quoi.api.events.DungeonEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.Event
import quoi.api.events.core.EventListener
import quoi.api.events.core.EventManager
import quoi.api.events.core.ListenerInactiveException
import quoi.api.events.core.Subscription
import quoi.api.events.core.UnfilteredEvent
import quoi.api.events.core.newAsyncScope
import quoi.api.skyblock.dungeon.odonscanning.ScanUtils
import quoi.api.skyblock.location.Area
import quoi.api.skyblock.location.Location
import quoi.module.settings.SettingsDSL
import quoi.module.settings.group.SettingGroup
import quoi.utils.ChatUtils.modMessage
import quoi.utils.Shortcuts
import quoi.utils.WorldUtils.loadedChunks
import quoi.utils.ui.hud.HudDSL

/**
 * Base of every [Module] and [SettingGroup]. Runs while it is switched on, in its area and its [parent] runs.
 *
 * - handlers are only registered while it runs. those added in `init` return with every start
 * - [UnfilteredEvent] handlers stay registered outside its area, [WorldEvent.Change] handlers even when switched off
 * - [asyncScope] is cancelled when it stops
 * - every start posts a [DungeonEvent.Room.Enter] for the current room and a [WorldEvent.Chunk.Load]
 * for every loaded chunk, but only to this feature
 *
 * @param area where it runs, everywhere if `null`
 * @param subarea part of a [Location.subarea] it runs in, everywhere if `null`
 */
abstract class Feature(val parent: Feature?, val area: Area?, val subarea: String?) :
    SettingsDSL(),
    HudDSL,
    Shortcuts,
    EventListener {

    // its own switch, can be on without running
    abstract var enabled: Boolean
        protected set

    // whether this and all parents are enabled, regardless of the area
    var switchedOn: Boolean = false
        private set

    final override val running: Boolean
        get() = started && parent?.running != false

    final override fun shouldHandle(event: Event): Boolean = event is UnfilteredEvent || running

    /**
     * Called when this is switched on, either by itself or through its parent
     */
    open fun onEnable() {}

    /**
     * Called when this is switched off, either by itself or through its parent
     */
    open fun onDisable() {}

    private val children = mutableListOf<Feature>()
    private val permanent = mutableListOf<Subscription<*>>()
    private val temporary = mutableListOf<Subscription<*>>()
    private val trackers = mutableListOf<EntityTracker<*>>()
    private var scope: CoroutineScope? = null
    private var started = false

    init {
        @Suppress("LeakingThis")
        parent?.children?.add(this)
    }

    private val inArea: Boolean
        get() = area?.inArea() != false && (subarea == null || Location.subarea?.contains(subarea, true) == true)

    /**
     * Starts or stops this and its children if a switch or the location changed
     */
    internal fun update() {
        val wasOn = switchedOn
        val wasStarted = started
        switchedOn = enabled && parent?.switchedOn != false
        started = switchedOn && parent?.started != false && inArea

        if ((wasOn && !switchedOn) || (wasStarted && !started)) {
            children.forEach { it.update() }
            if (wasStarted && !started) stop()
            if (wasOn && !switchedOn) switchOff()
            return
        }
        if (!wasOn && switchedOn) switchOn()
        if (!wasStarted && started) start()
        children.forEach { it.update() }
    }

    /**
     * Stops everything bound to an area until the next [update]
     */
    internal fun leaveWorld() {
        if (area == null && subarea == null) return children.forEach { it.leaveWorld() }
        stopTree()
    }

    private fun stopTree() {
        if (!started) return
        started = false
        children.forEach { it.stopTree() }
        stop()
    }

    private fun switchOn() {
        permanent.forEach { if (it.unfiltered && !it.always) EventManager.register(it) }
        // a failing feature gets switched off and shouldn't affect the others
        @Suppress("TooGenericExceptionCaught")
        try {
            onEnable()
        } catch (e: Exception) {
            switchedOn = false
            started = false
            unregisterAll()
            enabled = false
            logger.error("$this failed to start", e)
            modMessage("&c$this failed to start and was switched off.")
        }
    }

    private fun switchOff() {
        unregisterAll()
        @Suppress("TooGenericExceptionCaught")
        try {
            onDisable()
        } catch (e: Exception) {
            logger.error("$this failed to switch off cleanly", e)
        }
    }

    private fun start() {
        permanent.forEach { if (!it.unfiltered) EventManager.register(it) }
        // otherwise the actual event follows right after
        if (!ScanUtils.enteringRoom) deliver(DungeonEvent.Room.Enter(ScanUtils.currentRoom))
        if (permanent.any { it.eventClass == WorldEvent.Chunk.Load::class.java }) {
            loadedChunks.forEach { deliver(WorldEvent.Chunk.Load(it)) }
        }
    }

    private fun deliver(event: Event) =
        permanent.forEach { if (it.eventClass == event.javaClass) EventManager.deliver(event, it) }

    private fun stop() {
        permanent.forEach { if (!it.unfiltered) EventManager.unregister(it) }
        temporary.forEach(EventManager::unregister)
        temporary.clear()
        trackers.forEach { it.clear() }
        cancelJobs()
    }

    private fun unregisterAll() {
        permanent.forEach { if (!it.always) EventManager.unregister(it) }
        stop()
    }

    private val Subscription<*>.unfiltered: Boolean
        get() = UnfilteredEvent::class.java.isAssignableFrom(eventClass)

    private val Subscription<*>.always: Boolean
        get() = eventClass == WorldEvent.Change::class.java

    @PublishedApi
    internal fun addTracker(tracker: EntityTracker<*>) {
        trackers += tracker
    }

    override fun subscribe(subscription: Subscription<*>) {
        if (started) temporary.add(subscription) else permanent.add(subscription)
        val active = started || subscription.always || (switchedOn && subscription.unfiltered)
        if (active) EventManager.register(subscription)
    }

    override fun unsubscribe(subscription: Subscription<*>) {
        if (!temporary.remove(subscription)) permanent.remove(subscription)
        EventManager.unregister(subscription)
    }

    /**
     * Cancelled when this stops. Jobs launched while it isn't running never start
     */
    override val asyncScope: CoroutineScope
        get() = scope ?: newAsyncScope().also {
            if (started) scope = it else it.cancel(ListenerInactiveException(this))
        }

    fun cancelJobs() {
        val current = scope ?: return
        scope = null
        current.cancel(ListenerInactiveException(this))
    }
}
