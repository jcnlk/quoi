package quoi.module.impl.general.actionrings.rings

import net.minecraft.client.player.LocalPlayer
import net.minecraft.util.Mth
import quoi.api.colour.Colour
import quoi.api.world.Direction
import quoi.config.TypeName
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.general.actionrings.ActionRings
import quoi.module.impl.general.actionrings.RingArgs
import quoi.module.impl.general.actionrings.RingRunner
import quoi.utils.ChatUtils.modMessage
import quoi.utils.skyblock.player.PlayerUtils.useItem
import quoi.utils.skyblock.player.RotationUtils.rotate
import quoi.utils.skyblock.player.SwapManager

/**
 * An empty [item] uses the held item
 */
@TypeName("use_item")
class UseItemRing : ActionRing() {
    var item = ""
    var yaw = 0f
    var pitch = 0f

    /**
     * Also turns the camera when silent rotations are on
     */
    var look = false

    override val colour: Colour get() = Colour.RGB(60, 190, 110)
    override val priority: Int get() = 40

    override val args get() = listOf(
        "item",
        "yaw",
        "pitch",
        "look",
    )

    override fun capture(player: LocalPlayer): String? {
        item = HotbarItems.id(player.mainHandItem).orEmpty()
        return recapture(player)
    }

    // the editor button only reads the view, so the item stays
    override fun recapture(player: LocalPlayer): String? {
        yaw = Mth.wrapDegrees(player.yRot)
        pitch = player.xRot
        return null
    }

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "item" -> {
            item = arg.value
            null
        }
        "yaw" -> yawArg(arg) { yaw = it }
        "pitch" -> pitchArg(arg) { pitch = it }
        "look" -> flagArg(arg) { look = it }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "item" -> item
        "yaw" -> yaw.plain()
        "pitch" -> pitch.plain()
        "look" -> look.toString()
        else -> null
    }

    override fun execute(runner: RingRunner): Boolean {
        if (item.isNotEmpty()) {
            val slot = HotbarItems.find(player, item)
            if (slot == null) {
                modMessage("&cUse item ring: &e$item&c is not in your hotbar.")
                return true
            }
            if (player.inventory.selectedSlot != slot) {
                SwapManager.swapToSlot(slot)
                return false
            }
        }

        if (look || !ActionRings.silent) player.rotate(yaw, pitch)
        player.useItem(Direction(yaw, pitch))
        return true
    }

    override fun describe() = item.ifEmpty { "held item" }
}
