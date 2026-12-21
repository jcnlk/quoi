package quoi.api.actionrings

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.phys.Vec3
import quoi.module.impl.general.ActionRings.rings
import kotlin.math.floor

object RingEditing {
    private val removed = ArrayDeque<Pair<String, ActionRing>>()

    val canRestore: Boolean get() = removed.isNotEmpty()

    /**
     * Keeps the ring even when capture fails, so the editor can show the error
     */
    fun place(world: String, type: String, player: LocalPlayer): Pair<ActionRing, String?> {
        val ring = RingRegistry.create(type) ?: error("unknown ring type $type")
        ring.moveTo(feet(player))
        val error = ring.capture(player)
        add(world, ring, player)
        return ring to error
    }

    fun edit(ring: ActionRing, arg: RingArgs.Arg): String? {
        val error = ring.applyArg(arg) ?: ring.validate()
        rings.save()
        return error
    }

    fun moveToPlayer(ring: ActionRing, player: LocalPlayer) {
        ring.moveTo(feet(player))
        // the player stands in it now and must not run it right away
        ring.triggered = true
        rings.save()
    }

    fun duplicate(world: String, ring: ActionRing, player: LocalPlayer): ActionRing {
        val copy = RingRegistry.copy(ring)
        copy.moveTo(feet(player))
        add(world, copy, player)
        return copy
    }

    fun remove(world: String, ring: ActionRing) {
        rings[world]?.remove(ring) ?: return
        removed.addLast(world to ring)
        rings.save()
    }

    fun restore(): ActionRing? {
        val (world, ring) = removed.removeLastOrNull() ?: return null
        rings.getOrPut(world) { mutableListOf() }.add(ring)
        rings.save()
        return ring
    }

    private fun add(world: String, ring: ActionRing, player: LocalPlayer) {
        ring.triggered = ring.contains(player.position())
        rings.getOrPut(world) { mutableListOf() }.add(ring)
        rings.save()
    }

    private fun feet(player: LocalPlayer): Vec3 {
        val pos = player.position()
        return Vec3(floor(pos.x) + 0.5, pos.y, floor(pos.z) + 0.5)
    }
}
