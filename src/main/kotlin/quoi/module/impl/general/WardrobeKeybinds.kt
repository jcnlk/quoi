package quoi.module.impl.general

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import quoi.api.events.GuiEvent
import quoi.api.events.core.on
import quoi.api.input.Keybinds
import quoi.api.input.Keyboard
import quoi.module.Module
import quoi.module.settings.UIComponent.Companion.childOf
import quoi.module.settings.impl.KeybindComponent
import quoi.utils.ChatUtils.modMessage
import quoi.utils.skyblock.item.ItemUtils.loreString
import quoi.utils.skyblock.player.container.ContainerUtils.clickSlot

/**
 * modified OdinLegacy (BSD-3-Clause)
 * copyright (c) 2023-2025, odtheking
 * original: https://github.com/odtheking/OdinLegacy/blob/main/src/main/kotlin/me/odinmain/features/impl/skyblock/WardrobeKeybinds.kt
 */
object WardrobeKeybinds : Module(
    "Wardrobe Keybinds",
    desc = "Keybinds for wardrobe."
) {
    private val unequipKeybind by keybind("Unequip", desc = "Unequips the current slot.")
    private val nextPageKeybind by keybind("Next page", desc = "Goes to the next page.")
    private val previousPageKeybind by keybind("Previous page", desc = "Goes to the previous page.")
    private val noUnequip by switch(
        "Disable unequip",
        desc = "Prevents using a wardrobe keybind to unequip a wardrobe. " +
            "Does not prevent unequip keybind or normal clicking."
    )

    private val advanced by text("Keybinds")
    private val wardrobeKeys = listOf(
        Keybinds.KEY_1, Keybinds.KEY_2, Keybinds.KEY_3,
        Keybinds.KEY_4, Keybinds.KEY_5, Keybinds.KEY_6,
        Keybinds.KEY_7, Keybinds.KEY_8, Keybinds.KEY_9,
    ).mapIndexed { index, key ->
        val i = index + 1
        register(KeybindComponent("Slot $i", key, "Slot $i on the menu.").childOf(::advanced)).value
    }

    private val wardrobeRegex = Regex("""^\((\d+)/(\d+)\) Armor Sets$""")

    init {
        on<GuiEvent.Click> {
            if (state && screen is AbstractContainerScreen<*> && onClick(screen, key)) cancel()
        }

        on<GuiEvent.Key.Press> {
            if (screen is AbstractContainerScreen<*> && onClick(screen, Keyboard.key(key))) cancel()
        }
    }

    private fun onClick(screen: AbstractContainerScreen<*>, input: InputConstants.Key): Boolean {
        val (current, total) = wardrobeRegex.find(screen.title.string)?.destructured?.let {
            (it.component1().toIntOrNull() ?: 1) to (it.component2().toIntOrNull() ?: 1)
        } ?: return false

        val equippedIndex =
            screen.menu.slots.subList(36, 45)
                .indexOfFirst { it.item.loreString?.contains("equipped", ignoreCase = true) == true }
                .takeIf { it != -1 }
                ?.plus(36)

        val slot = when (input) {
            nextPageKeybind.key ->
                if (current < total) 53
                else return false.also { modMessage("§cYou are already on the last page.") }

            previousPageKeybind.key ->
                if (current > 1) 45
                else return false.also { modMessage("§cYou are already on the first page.") }

            unequipKeybind.key ->
                equippedIndex
                    ?: return false.also { modMessage("§cCouldn't find equipped armor.") }

            else -> {
                val wdIndex = wardrobeKeys.indexOfFirst { it.key == input }.takeIf { it != -1 } ?: return false
                val targetSlot = wdIndex + 36

                if (equippedIndex == targetSlot && noUnequip)
                    return false.also { modMessage("§cArmor already equipped.") }

                targetSlot
            }
        }

        player.clickSlot(slot, screen.menu.containerId)
        return true
    }
}
