package quoi.api.events.core

import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket
import org.junit.jupiter.api.Test
import quoi.api.events.PacketEvent
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class SubscriptionRegistryTest {
    private class TestEvent : Event()

    private val listener = object : EventListener {}

    private fun subscription(priority: Int) = Subscription<TestEvent>(listener, TestEvent::class.java, priority) {}

    @Test
    fun `concurrent registration and removal preserve every remaining subscription in priority order`() {
        val registry = SubscriptionRegistry<TestEvent>()
        val entries = List(200) { subscription(it) }
        val workers = Executors.newFixedThreadPool(4)
        try {
            val tasks = entries.mapIndexed { index, sub ->
                workers.submit {
                    registry.add(sub)
                    if (index % 2 == 0) registry.remove(sub)
                }
            }
            tasks.forEach { it.get(5, TimeUnit.SECONDS) }
        } finally {
            workers.shutdownNow()
        }

        assertContentEquals(entries.filterIndexed { i, _ -> i % 2 != 0 }.reversed(), registry.dispatchSnapshot.asList())
    }

    @Test
    fun `adding a subscription again does not call it twice`() {
        val registry = SubscriptionRegistry<TestEvent>()
        val sub = subscription(0)
        repeat(2) { registry.add(sub) }
        assertEquals(listOf(sub), registry.dispatchSnapshot.asList())

        registry.remove(sub)
        assertEquals(emptyList(), registry.dispatchSnapshot.asList())
    }

    @Test
    fun `a packet only reaches handlers for its kind, its parents or every packet`() {
        val calls = mutableListOf<String>()
        val listener = object : EventListener {}
        val subs = listOf(
            listener.on<PacketEvent.Received> { calls += "all" },
            listener.on<PacketEvent.Received, ServerboundMovePlayerPacket> { calls += "move" },
            listener.on<PacketEvent.Received, ServerboundMovePlayerPacket.StatusOnly>(Priority.HIGH) {
                calls += "status"
                unregister()
            },
            listener.on<PacketEvent.Received, ServerboundSetCarriedItemPacket> { calls += "slot" },
            listener.on<PacketEvent.Sent, ServerboundMovePlayerPacket> { calls += "sent" }
        )

        repeat(2) { PacketEvent.Received(ServerboundMovePlayerPacket.StatusOnly(true, false)).post() }
        assertEquals(listOf("status", "all", "move", "all", "move"), calls)

        subs.forEach { it.unregister() }
    }
}
