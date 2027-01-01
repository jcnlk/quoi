package quoi.api.events.core

import kotlinx.coroutines.*
import net.minecraft.network.protocol.Packet
import quoi.QuoiMod
import quoi.QuoiMod.logger
import quoi.QuoiMod.mc
import quoi.api.events.PacketEvent
import quoi.api.events.TickEvent
import quoi.utils.DualTime
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.*

class ListenerInactiveException(listener: EventListener) :
    CancellationException("listener ${listener::class.simpleName} is no longer active")

private val clientThread = Executor { mc.execute(it) }.asCoroutineDispatcher()

private val exceptionHandler = CoroutineExceptionHandler { _, t -> logger.error("Err in a coroutine", t) }

/**
 * Shared scope of all listeners that never stop
 */
internal val sharedAsyncScope = CoroutineScope(SupervisorJob() + exceptionHandler + clientThread)

/**
 * Scope for a single run of a listener. Suspended code doesn't continue once it is cancelled
 */
internal fun newAsyncScope() = CoroutineScope(SupervisorJob() + exceptionHandler + clientThread)

/**
 * asynccronouseaelye subscribes to [Event]
 * if the job is active, the new event dispatch is discarded
 */
inline fun <reified T : Event> EventListener.onAsync(
    priority: Int = 0,
    acceptCancelled: Boolean = false,
    crossinline block: suspend CoroutineScope.(T) -> Unit
): Subscription<T> {
    var job: Job? = null

    return on<T>(priority, acceptCancelled) {
        if (job?.isActive == true) return@on // maybe make this part customisable

        job = asyncScope.launch {
            block(this@on)
        }
    }
}

/**
 * Suspends for [ticks] client or observed server ticks on the coroutine's dispatcher.
 * Client waits count tick starts. Tick counting is independent of the listener's area.
 */
suspend fun EventListener.wait(ticks: Int, server: Boolean = false) {
    if (ticks <= 0) return

    suspendCancellableCoroutine { cont ->
        var remaining = ticks
        val settled = AtomicBoolean()
        val eventClass = if (server) TickEvent.Server::class.java else TickEvent.Start::class.java
        val subscription = Subscription<Event>(QuoiMod, eventClass, 0) {
            if (--remaining <= 0 && settled.compareAndSet(false, true)) {
                unregister()
                cont.resume(Unit)
            }
        }

        cont.invokeOnCancellation {
            settled.set(true)
            subscription.unregister()
        }
        subscription.register()
        if (settled.get()) subscription.unregister()
    }
}

/**
 * Runs [block] at the end of every client tick until the job is cancelled, including everything launched in it
 */
fun EventListener.asyncLoop(block: CoroutineScope.() -> Unit): Job = asyncScope.launch {
    while (true) {
        await<TickEvent.End>()
        block()
    }
}

/**
 * Suspends until an event matches [predicate]
 * @param timeout ticks to wait, independent of the listener's area. negative waits indefinitely, 0 returns immediately
 * @param serverTicks count server ticks, with at least 50 ms elapsed per tick, instead of client ticks
 * @return the matching event, or `null` on timeout
 */
suspend inline fun <reified T : Event> EventListener.await(
    priority: Int = 0,
    acceptCancelled: Boolean = false,
    timeout: Int = -1,
    serverTicks: Boolean = false,
    crossinline predicate: T.() -> Boolean = { true },
): T? {
    if (timeout == 0) return null

    return suspendCancellableCoroutine { cont ->
        var ticks = 0L
        val settled = AtomicBoolean()
        var timeoutSub: Subscription<*>? = null
        var eventSub: Subscription<T>? = null
        val sub = on<T>(priority, acceptCancelled, register = false) {
            if (settled.get()) return@on
            // forward any predicate failure to the waiting coroutine
            @Suppress("TooGenericExceptionCaught")
            try {
                if (predicate(this) && settled.compareAndSet(false, true)) {
                    eventSub?.unregister()
                    timeoutSub?.unregister()
                    cont.resume(this)
                }
            } catch (e: Exception) {
                if (settled.compareAndSet(false, true)) {
                    eventSub?.unregister()
                    timeoutSub?.unregister()
                    cont.resumeWithException(e)
                }
            }
        }
        eventSub = sub
        if (timeout > 0) {
            val startedAt = DualTime(ticks)
            val onTimeoutTick: () -> Unit = {
                val elapsed = DualTime(++ticks) - startedAt
                if (elapsed.ticks >= timeout && (!serverTicks || elapsed.real >= timeout * 50L) &&
                    settled.compareAndSet(false, true)
                ) {
                    sub.unregister()
                    timeoutSub?.unregister()
                    cont.resume(null)
                }
            }
            timeoutSub = if (serverTicks) {
                QuoiMod.on<TickEvent.Server>(priority, register = false) { onTimeoutTick() }
            } else {
                QuoiMod.on<TickEvent.Start>(priority, register = false) { onTimeoutTick() }
            }
        }

        sub.register()
        timeoutSub?.register()
        cont.invokeOnCancellation {
            settled.set(true)
            sub.unregister()
            timeoutSub?.unregister()
        }
        // the event may have arrived before the timeout subscription was registered
        if (settled.get()) {
            sub.unregister()
            timeoutSub?.unregister()
        }
    }
}

/**
 * [await] filtered to packets
 */
@JvmName("awaitPacket")
suspend inline fun <reified E, reified P : Packet<*>> EventListener.await(
    priority: Int = 0,
    acceptCancelled: Boolean = false,
    timeout: Int = -1,
    serverTicks: Boolean = false,
    crossinline predicate: PacketScope<E, P>.() -> Boolean = { true },
): P? where E : Event, E : PacketEvent = await<E>(priority, acceptCancelled, timeout, serverTicks) {
    packet is P && predicate(PacketScope(this, packet as P))
}?.packet as? P
