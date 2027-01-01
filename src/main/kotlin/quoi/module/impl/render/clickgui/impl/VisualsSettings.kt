package quoi.module.impl.render.clickgui.impl

import quoi.api.colour.Colour
import quoi.api.colour.colour
import quoi.api.skyblock.dungeon.enums.DungeonClass
import quoi.module.impl.render.clickgui.ClickGui
import quoi.module.impl.render.clickgui.ClickGui.clickGui
import quoi.module.impl.render.clickgui.ClickGui.reopen
import quoi.module.settings.group.SettingGroup
import quoi.module.settings.impl.SelectorComponent
import quoi.utils.ThemeManager
import quoi.utils.ui.screens.UIScreen

object VisualsSettings : SettingGroup(
    ClickGui,
    SelectorComponent("Visuals", "Dark", arrayListOf("Light", "Dark", "Onyx"))
) {
    val colour by colourPicker("Colour", Colour.CYAN).asParent()

    @Suppress("unused")
    private val classColors by selector(
        "Class colors",
        "Hypixel Style",
        listOf("Hypixel Style", "Noamm Style"),
        desc = "Noamm Style swaps the Archer and Berserk colours."
    ).onValueChanged { DungeonClass.swapColours = it.selected == "Noamm Style" }

    var rainbowSpeed by slider("Rainbow colour speed", 0.5f, 0.05f, 5.0f, 0.05f)
        .onValueChanged { Colour.rainbowSpeed = it }

    init {
        ThemeManager.accent = colour { VisualsSettings.colour.rgb }

        component.onValueChanged {
            ThemeManager.selected = (component as SelectorComponent<*>).selected.toString()
            mc.schedule {
                if ((mc.gui.screen() as? UIScreen)?.instance === clickGui) reopen()
            }
        }
    }
}
