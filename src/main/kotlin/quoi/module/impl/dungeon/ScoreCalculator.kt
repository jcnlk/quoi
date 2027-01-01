package quoi.module.impl.dungeon

import quoi.api.abobaui.elements.impl.Text.Companion.shadow
import quoi.api.abobaui.elements.impl.Text.Companion.textSupplied
import quoi.api.skyblock.dungeon.Dungeon.hasStarted
import quoi.api.skyblock.dungeon.Dungeon.inBoss
import quoi.api.skyblock.dungeon.Dungeon.score
import quoi.api.skyblock.dungeon.ScoreCalculation
import quoi.api.skyblock.location.Island
import quoi.api.skyblock.location.invoke
import quoi.module.Module
import quoi.utils.ThemeManager.theme

object ScoreCalculator : Module(
    "Score Calculator",
    desc = "Calculates dungeon score, including secrets, time and bonus points.",
    area = Island.Dungeon()
) {
    @Suppress("unused")
    private val forcePaul by selector(
        "Force Paul",
        "Automatic",
        listOf("Automatic", "Always on", "Always off"),
        desc = "Automatic adds the EZPZ bonus when the mayor API reports the perk."
    ).onValueChanged {
        ScoreCalculation.forcedPaul = when (it.selected) {
            "Always on" -> true
            "Always off" -> false
            else -> null
        }
    }
    private val hideInBoss by switch("Hide in boss", desc = "Hides the score in the boss room.")

    @Suppress("unused")
    private val hud by textHud("Dungeon score", toggleable = false) {
        visibleIf { hasStarted && !(hideInBoss && inBoss) }
        textSupplied(
            supplier = {
                val s = if (preview) 300 else score
                "§eScore: ${ScoreCalculation.colour(s)}$s"
            },
            font = font,
            colour = colour,
            size = theme.textSize
        ).shadow = shadow
    }.setting()
}
