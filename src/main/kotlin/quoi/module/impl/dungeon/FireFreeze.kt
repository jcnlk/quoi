package quoi.module.impl.dungeon

import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import net.minecraft.world.phys.Vec3
import quoi.api.abobaui.dsl.ms
import quoi.api.abobaui.elements.impl.Text.Companion.shadow
import quoi.api.abobaui.elements.impl.Text.Companion.textSupplied
import quoi.api.colour.Colour
import quoi.api.events.ChatEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.on
import quoi.api.events.core.wait
import quoi.api.skyblock.location.Island
import quoi.api.skyblock.location.invoke
import quoi.module.Module
import quoi.module.settings.UIComponent.Companion.childOf
import quoi.utils.ChatUtils.modMessage
import quoi.utils.StringUtils.toFixed
import quoi.utils.ThemeManager.theme
import quoi.utils.getDirection
import quoi.utils.skyblock.player.MovementUtils.awaitKeyRelease
import quoi.utils.skyblock.player.MovementUtils.moveTo
import quoi.utils.skyblock.player.PlayerUtils.rightClick
import quoi.utils.skyblock.player.RotationUtils.pitch
import quoi.utils.skyblock.player.RotationUtils.rotateSmoothly
import quoi.utils.skyblock.player.SwapManager

object FireFreeze : Module(
    "Fire Freeze",
    desc = "Shows the F3/M3 Fire Freeze timer and can automate the use.",
    area = Island.Dungeon(3, inBoss = true)
) {
    private val autoUse by switch("Auto use")
    private val autoReposition by switch("Auto reposition").childOf(::autoUse)

    @Suppress("unused")
    private val hud by textHud("Fire freeze", Colour.WHITE) {
        visibleIf { countdown?.isActive == true }
        textSupplied(
            supplier = { "§bFF§f: ${formatTime(if (preview) FREEZE_TICKS else remainingTicks)}" },
            size = theme.textSize,
            font = font,
            colour = colour
        ).shadow = shadow
    }.setting()

    private const val FREEZE_TICKS = 100

    private var countdown: Job? = null
    private var remainingTicks = 0

    private val autoUsePosition = Vec3(1.5, 72.0, 1.5)
    private val repositionPositions = listOf(
        Vec3(1.5, 71.0, 4.5),
        Vec3(1.5, 71.0, -1.5),
        Vec3(4.5, 71.0, 1.5),
        Vec3(-1.5, 71.0, 1.5),
    )

    init {
        on<ChatEvent.Packet> {
            if (unformatted != "[BOSS] The Professor: Oh? You found my Guardians' one weakness?") return@on
            countdown?.cancel()
            countdown = asyncScope.launch { countDown() }
        }

        on<TickEvent.Server> { remainingTicks-- }
    }

    private suspend fun countDown() = coroutineScope {
        remainingTicks = FREEZE_TICKS + 1
        val walk = if (autoReposition) launch { reposition() } else null
        wait(FREEZE_TICKS + 1, server = true)
        walk?.cancel()

        if (!autoUse || player.position().distanceToSqr(autoUsePosition) > 25.0) return@coroutineScope
        val slot = SwapManager.findSlot("FIRE_FREEZE_STAFF")
        if (slot == null) modMessage("§cCould not find Fire Freeze Staff in your hotbar.")
        else SwapManager.withSlot(slot, swapBack = false) { player.rightClick() }
    }

    private suspend fun reposition() = coroutineScope {
        val target = repositionPositions.minBy { player.position().distanceToSqr(it) }
        val dir = getDirection(player.position(), target)
        val turn = launch { player.rotateSmoothly(yaw = dir.yaw, pitch = player.pitch, duration = 250.ms) }
        while (player.position().distanceToSqr(target) > 0.09) {
            player.moveTo(target)
            wait(1)
        }
        turn.cancel()
        awaitKeyRelease()
    }

    private fun formatTime(ticks: Int): String {
        val time = (ticks.coerceAtLeast(0) / 20f).toFixed()
        val colour = when {
            ticks >= 74 -> "§a"
            ticks >= 37 -> "§6"
            else -> "§c"
        }
        return "$colour$time§fs"
    }
}
