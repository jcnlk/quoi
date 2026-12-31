package quoi.module.impl.misc.riftsolvers.impl

import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import quoi.api.colour.Colour
import quoi.api.events.*
import quoi.api.events.KeyEvent
import quoi.api.events.core.on
import quoi.module.impl.misc.riftsolvers.MirrorverseSolvers
import quoi.module.settings.group.ToggleableGroup
import quoi.utils.BlockPos
import quoi.utils.ChatUtils.modMessage
import quoi.utils.aabb
import quoi.utils.render.drawFilledBox
import quoi.utils.skyblock.player.MovementUtils.isMovement
import quoi.utils.skyblock.player.MovementUtils.moveTo
import quoi.utils.skyblock.player.PlayerUtils.at
import quoi.utils.skyblock.player.RotationUtils.pitch
import quoi.utils.skyblock.player.RotationUtils.yaw

object LavaMaze : ToggleableGroup(MirrorverseSolvers, "Lava maze") {
    private var walk: Job? = null
    private val active get() = walk?.isActive == true
    private var waitingTicks = 0

    init {
        on<TickEvent.End> {
            if (player.at(points[0])) {
                if (++waitingTicks >= 5) start()
            } else {
                waitingTicks = 0
            }
        }

        on<ChatEvent.Packet> {
            if (!active || unformatted != "EEK! THE LAVA OOFED YOU!") return@on
            modMessage("&cStopping!")
            walk?.cancel()
        }

        on<RenderEvent.World> {
            if (!active) ctx.drawFilledBox(points[0].aabb, Colour.GREEN, depth = true)
        }

        on<GuiEvent.Open> {
            walk?.cancel()
        }

        on<KeyEvent.Press> {
            if (!active || !isMovement) return@on
            modMessage("&7Lava Maze stopped by movement input.")
            walk?.cancel()
        }

        on<MouseEvent.Move> {
            if (active) cancel()
        }
    }

    private fun start() {
        waitingTicks = 0

        player.yaw = 90f
        player.pitch = 90f

        modMessage("&aStarting!")
        walk = asyncScope.launch { player.moveTo(points) }
    }

    /**
     * from SkyHanni-REPO (MIT)
     * copyright (c) 2022 hannibal2
     * original: https://github.com/hannibal002/SkyHanni-REPO/blob/main/constants/RiftLavaMazeParkour.json
     */
    private val points =
        listOf(
            BlockPos(-84.0, 51.0, -112.0), BlockPos(-86.0, 51.0, -112.0), BlockPos(-86.0, 51.0, -115.0),
            BlockPos(-88.0, 51.0, -115.0), BlockPos(-88.0, 51.0, -110.0), BlockPos(-86.0, 51.0, -110.0),
            BlockPos(-86.0, 51.0, -109.0), BlockPos(-84.0, 51.0, -109.0), BlockPos(-84.0, 51.0, -107.0),
            BlockPos(-90.0, 51.0, -107.0), BlockPos(-90.0, 51.0, -108.0), BlockPos(-93.0, 51.0, -108.0),
            BlockPos(-93.0, 51.0, -110.0), BlockPos(-90.0, 51.0, -110.0), BlockPos(-90.0, 51.0, -112.0),
            BlockPos(-92.0, 51.0, -112.0), BlockPos(-92.0, 51.0, -114.0), BlockPos(-90.0, 51.0, -114.0),
            BlockPos(-90.0, 51.0, -116.0), BlockPos(-94.0, 51.0, -116.0), BlockPos(-94.0, 51.0, -114.0),
            BlockPos(-96.0, 51.0, -114.0), BlockPos(-96.0, 51.0, -116.0), BlockPos(-98.0, 51.0, -116.0),
            BlockPos(-98.0, 51.0, -112.0), BlockPos(-96.0, 51.0, -112.0), BlockPos(-96.0, 51.0, -111.0),
            BlockPos(-95.0, 51.0, -111.0), BlockPos(-95.0, 51.0, -108.0), BlockPos(-98.0, 51.0, -108.0),
            BlockPos(-98.0, 51.0, -110.0), BlockPos(-100.0, 51.0, -110.0), BlockPos(-100.0, 51.0, -108.0),
            BlockPos(-102.0, 51.0, -108.0), BlockPos(-102.0, 51.0, -112.0), BlockPos(-100.0, 51.0, -112.0),
            BlockPos(-100.0, 51.0, -116.0), BlockPos(-102.0, 51.0, -116.0), BlockPos(-102.0, 51.0, -114.0),
            BlockPos(-104.0, 51.0, -114.0), BlockPos(-104.0, 51.0, -112.0), BlockPos(-105.0, 51.0, -112.0)
        )
}
