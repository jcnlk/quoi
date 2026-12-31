package quoi.module.impl.general.actionrings.rings

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.item.ItemStack
import quoi.utils.skyblock.item.ItemUtils.registryPath
import quoi.utils.skyblock.item.ItemUtils.skyblockId

internal object HotbarItems {
    fun id(stack: ItemStack): String? = if (stack.isEmpty) null else stack.skyblockId ?: stack.registryPath

    fun matches(stack: ItemStack, item: String): Boolean {
        if (stack.isEmpty) return false
        val wanted = item.removePrefix("minecraft:")
        return wanted.equals(stack.skyblockId, true) || wanted.equals(stack.registryPath, true)
    }

    /**
     * Prefers the held slot
     */
    fun find(player: LocalPlayer, item: String): Int? {
        val selected = player.inventory.selectedSlot
        if (matches(player.inventory.getItem(selected), item)) return selected
        return (0..8).firstOrNull { matches(player.inventory.getItem(it), item) }
    }
}
