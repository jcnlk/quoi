package quoi.module.impl.general.actionrings.rings

import net.minecraft.client.player.LocalPlayer
import quoi.api.colour.Colour
import quoi.config.TypeName
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.general.actionrings.RingArgs
import quoi.module.impl.general.actionrings.RingRunner
import quoi.utils.ChatUtils.modMessage
import quoi.utils.skyblock.player.SwapManager
import quoi.utils.skyblock.player.SwapResult

@TypeName("swap")
class SwapRing : ActionRing() {
    var slot = 0
    var item = ""

    override val colour: Colour get() = Colour.RGB(110, 100, 255)
    override val priority: Int get() = 60

    override val args get() = listOf(
        "slot",
        "item",
    )

    override fun capture(player: LocalPlayer): String? {
        item = HotbarItems.id(player.mainHandItem).orEmpty()
        if (item.isEmpty()) slot = player.inventory.selectedSlot + 1
        return null
    }

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "slot" -> assign(RingArgs.int(arg.value, 1, 9), "a slot from 1 to 9") {
            slot = it
            item = ""
        }
        "item" -> {
            item = arg.value
            if (item.isNotEmpty()) slot = 0
            null
        }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "slot" -> if (item.isEmpty()) slot.toString() else ""
        "item" -> item
        else -> null
    }

    override fun validate(): String? = if (item.isEmpty() && slot !in 1..9) "Pick a slot or enter an item." else null

    override fun execute(runner: RingRunner): Boolean {
        val target = if (item.isNotEmpty()) HotbarItems.find(player, item) else slot - 1
        if (target == null || target !in 0..8) {
            modMessage("&cSwap ring: &e${item.ifEmpty { "slot $slot" }}&c is not in your hotbar.")
            return true
        }
        return SwapManager.swapToSlot(target) != SwapResult.TOO_FAST
    }

    override fun describe() = item.ifEmpty { "slot $slot" }
}
