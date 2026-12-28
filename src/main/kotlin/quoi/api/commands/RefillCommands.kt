package quoi.api.commands

import quoi.api.commands.internal.BaseCommand
import quoi.utils.ChatUtils.modMessage
import quoi.utils.skyblock.player.PlayerUtils

object RefillCommands {
    fun addTo(command: BaseCommand) = with(command) {
        "ep" { amount: Int? -> refill("ENDER_PEARL", amount ?: 16) }.aliases("pearl", "pearls")
        "ij" { amount: Int? -> refill("INFLATABLE_JERRY", amount ?: 64) }.aliases("jerry")
        "sl" { amount: Int? -> refill("SPIRIT_LEAP", amount ?: 16) }.aliases("spiritleap")
        "sb" { amount: Int? -> refill("SUPERBOOM_TNT", amount ?: 64) }.aliases("superboom")
        "dd" { amount: Int? -> refill("DUNGEON_DECOY", amount ?: 64) }.aliases("decoy")
        "tap" { amount: Int? -> refill("TOXIC_ARROW_POISON", amount ?: 64) }.aliases("toxic")
        "twap" { amount: Int? -> refill("TWILIGHT_ARROW_POISON", amount ?: 64) }.aliases("twilight")
    }

    private fun refill(itemId: String, amount: Int) {
        if (amount > 0 && !PlayerUtils.fillItemFromSack(itemId, amount, itemId.lowercase()))
            modMessage("You already have at least $amount!")
    }
}
