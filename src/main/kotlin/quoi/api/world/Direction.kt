package quoi.api.world

import net.minecraft.world.phys.Vec3
import quoi.QuoiMod.mc
import quoi.utils.getLook

data class Direction(val yaw: Float, val pitch: Float, val distance: Double = 0.0) {
    fun look(): Vec3 = getLook(yaw, pitch)

    fun withPitch(pitch: Number) = Direction(this.yaw, pitch.toFloat(), this.distance)

    companion object {
        /**
         * Smallest rotation change the mouse can produce
         */
        fun mouseStep(): Double {
            val f = mc.options.sensitivity().get() * 0.6 + 0.2
            return f * f * f * 8.0 * 0.15
        }
    }
}
