package quoi.module.impl.general.actionrings.rings

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.phys.Vec3
import quoi.api.colour.Colour
import quoi.config.TypeName
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.general.actionrings.ActionRings
import quoi.module.impl.general.actionrings.RingArgs
import quoi.module.impl.general.actionrings.RingRunner
import quoi.utils.blockPos
import quoi.utils.getDirection
import quoi.utils.rayCastVec
import quoi.utils.skyblock.player.PlayerUtils.eyePosition
import quoi.utils.skyblock.player.PlayerUtils.useItem
import quoi.utils.skyblock.player.RotationUtils.rotate
import quoi.utils.skyblock.player.SwapManager
import quoi.utils.skyblock.player.SwapResult

@TypeName("etherwarp")
class EtherwarpRing : ActionRing() {
    var target: Vec3 = Vec3.ZERO

    /**
     * Also turns the camera when silent rotations are on
     */
    var look = false

    override val colour: Colour get() = Colour.RGB(70, 150, 255)
    override val priority: Int get() = 45

    override val args get() = listOf(
        "look",
    )

    override fun capture(player: LocalPlayer): String? {
        val hit = rayCastVec()
        if (!hit.succeeded) return "Look at the block to etherwarp to."
        target = hit.vec
        return null
    }

    override fun validate(): String? = if (target == Vec3.ZERO) "Look at the block to etherwarp to." else null

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "look" -> flagArg(arg) { look = it }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "look" -> look.toString()
        else -> null
    }

    override fun execute(runner: RingRunner): Boolean {
        val swap = SwapManager.swapById(ITEM)
        if (swap == SwapResult.NOT_FOUND) return true
        if (!swap.already) return false
        // the server has to see the sneak before the click
        if (!player.lastSentInput.shift()) {
            runner.sneak(SNEAK_TICKS)
            return false
        }

        val direction = getDirection(player.eyePosition(true), target)
        if (look || !ActionRings.silent) player.rotate(direction)
        player.useItem(direction)
        return true
    }

    override fun describe() = with(target.blockPos) { "to $x, ${target.y.toInt()}, $z" }

    private companion object {
        const val ITEM = "ASPECT_OF_THE_VOID"
        const val SNEAK_TICKS = 3
    }
}
