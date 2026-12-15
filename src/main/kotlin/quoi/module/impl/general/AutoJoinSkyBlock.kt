package quoi.module.impl.general

import quoi.api.events.ServerEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.on
import quoi.api.skyblock.location.Location
import quoi.module.Module
import quoi.utils.ChatUtils

object AutoJoinSkyBlock : Module(
    "Auto Join SkyBlock",
    area = null,
    desc = "Automatically joins SkyBlock after connecting to Hypixel."
) {
    private var armed = false
    private var pendingJoin = false
    private var joinTicks = 0
    private var lastJoinAt = 0L

    init {
        on<ServerEvent.Connect> {
            if (System.currentTimeMillis() - lastJoinAt < 30_000L) return@on

            armed = true
            pendingJoin = false
            joinTicks = 0
        }

        on<ServerEvent.Disconnect> {
            reset()
        }

        on<TickEvent.End> {
            if (!armed) return@on

            if (!pendingJoin) {
                if (!Location.onHypixel) return@on
                lastJoinAt = System.currentTimeMillis()
                pendingJoin = true
                joinTicks = 0
            }

            if (Location.inSkyblock) {
                reset()
                return@on
            }

            if (++joinTicks < 20) return@on
            if (mc.player?.connection == null) return@on

            reset()
            ChatUtils.command("skyblock")
        }
    }

    override fun onDisable() {
        reset()
    }

    private fun reset() {
        armed = false
        pendingJoin = false
        joinTicks = 0
    }
}
