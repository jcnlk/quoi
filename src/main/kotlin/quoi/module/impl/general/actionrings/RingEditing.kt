package quoi.module.impl.general.actionrings

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.phys.Vec3
import quoi.module.impl.general.actionrings.ActionRings.ringConfigs
import kotlin.math.floor

object RingEditing {
    /**
     * [ring] is null when the whole [config] was removed
     */
    private class Removed(
        val world: RingConfigs,
        val config: RingConfig,
        val ring: ActionRing? = null,
        val index: Int = 0,
        val wasActive: Boolean = false
    )

    private val removed = ArrayDeque<Removed>()

    fun canRestore(world: RingConfigs): Boolean = lastRemoved(world) != null

    // the editor would not show a ring restored to another config
    private fun lastRemoved(world: RingConfigs) = removed.lastOrNull {
        it.world === world && (it.ring == null || it.config === world.active)
    }

    fun activate(world: RingConfigs, config: RingConfig) {
        world.active = config
        ringConfigs.save()
    }

    fun createConfig(world: RingConfigs): RingConfig = world.create().also { ringConfigs.save() }

    fun renameConfig(world: RingConfigs, config: RingConfig, name: String): String? =
        world.rename(config, name).also { ringConfigs.save() }

    fun removeConfig(world: RingConfigs, config: RingConfig) {
        val index = world.configs.indexOf(config)
        val wasActive = config === world.active
        world.configs.removeAt(index)
        if (wasActive) world.active = world.configs.first()
        removed.addLast(Removed(world, config, index = index, wasActive = wasActive))
        ringConfigs.save()
    }

    /**
     * Keeps the ring even when capture fails, so the editor can show the error
     */
    fun place(world: RingConfigs, type: String, player: LocalPlayer): Pair<ActionRing, String?> {
        val ring = RingRegistry.create(type) ?: error("unknown ring type $type")
        ring.moveTo(feet(player))
        val error = ring.capture(player)
        add(world, ring, player)
        return ring to error
    }

    fun edit(ring: ActionRing, arg: RingArgs.Arg): String? {
        val error = ring.applyArg(arg) ?: ring.validate()
        ringConfigs.save()
        return error
    }

    fun moveToPlayer(ring: ActionRing, player: LocalPlayer) {
        ring.moveTo(feet(player))
        // the player stands in it now and must not run it right away
        ring.triggered = true
        ringConfigs.save()
    }

    fun duplicate(world: RingConfigs, ring: ActionRing, player: LocalPlayer): ActionRing {
        val copy = RingRegistry.copy(ring)
        copy.moveTo(feet(player))
        add(world, copy, player)
        return copy
    }

    fun remove(world: RingConfigs, ring: ActionRing) {
        val config = world.active
        if (!config.rings.remove(ring)) return
        removed.addLast(Removed(world, config, ring))
        ringConfigs.save()
    }

    /**
     * Returns the restored ring, or null when a config was restored
     */
    fun restore(world: RingConfigs): ActionRing? {
        val last = lastRemoved(world) ?: return null
        removed.remove(last)
        if (last.ring != null) last.config.rings.add(last.ring)
        else {
            world.add(last.index, last.config)
            if (last.wasActive) world.active = last.config
        }
        ringConfigs.save()
        return last.ring
    }

    private fun add(world: RingConfigs, ring: ActionRing, player: LocalPlayer) {
        ring.triggered = ring.contains(player.position())
        world.active.rings.add(ring)
        ringConfigs.save()
    }

    private fun feet(player: LocalPlayer): Vec3 {
        val pos = player.position()
        return Vec3(floor(pos.x) + 0.5, pos.y, floor(pos.z) + 0.5)
    }
}
