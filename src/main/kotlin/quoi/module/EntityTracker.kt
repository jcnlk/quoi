package quoi.module

import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket
import net.minecraft.world.entity.Entity
import quoi.api.events.EntityEvent
import quoi.api.events.PacketEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.Priority
import quoi.api.events.core.on
import quoi.utils.EntityUtils.getEntities
import quoi.utils.EntityUtils.getEntity

/**
 * Every loaded entity that matches, without searching for them every time. Created via [trackEntities]
 *
 * Entities are checked when they spawn and when their data or equipment changes.
 * It gets filled on first use and is empty while [feature] isn't running.
 */
class EntityTracker<E : Entity>(
    private val feature: Feature,
    private val type: Class<E>,
    private val matches: (E) -> Boolean
) : Iterable<E> {
    private val entities = linkedSetOf<E>()
    private var filled = false

    init {
        feature.on<EntityEvent.Spawn>(Priority.HIGHEST) { check(entity) }
        feature.on<EntityEvent.Despawn>(Priority.HIGHEST) { entities.remove(entity) }
        feature.on<PacketEvent.ReceivedPost, ClientboundSetEntityDataPacket>(Priority.HIGHEST) {
            if (filled) check(getEntity(packet.id))
        }
        feature.on<PacketEvent.ReceivedPost, ClientboundSetEquipmentPacket>(Priority.HIGHEST) {
            if (filled) check(getEntity(packet.entity))
        }
        // features without an area don't stop here
        feature.on<WorldEvent.Change>(Priority.HIGHEST) { clear() }
    }

    override fun iterator(): Iterator<E> = filled().iterator()

    operator fun contains(entity: Entity): Boolean = type.isInstance(entity) && type.cast(entity) in filled()

    private fun filled(): Set<E> {
        if (!filled && feature.running) {
            filled = true
            getEntities().forEach(::check)
        }
        return entities
    }

    internal fun clear() {
        entities.clear()
        filled = false
    }

    private fun check(entity: Entity?) {
        if (!filled || !type.isInstance(entity)) return
        val candidate = type.cast(entity)
        if (matches(candidate)) entities.add(candidate) else entities.remove(candidate)
    }
}

/**
 * Tracks every entity that [matches]. It can only check the type, data and equipment.
 * Movement isn't tracked, so check positions when using the entities.
 */
inline fun <reified E : Entity> Feature.trackEntities(noinline matches: (E) -> Boolean): EntityTracker<E> =
    EntityTracker(this, E::class.java, matches).also(::addTracker)
