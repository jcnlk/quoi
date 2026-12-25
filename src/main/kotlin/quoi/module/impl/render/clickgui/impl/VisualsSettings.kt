package quoi.module.impl.render.clickgui.impl

import quoi.api.colour.Colour
import quoi.module.impl.render.clickgui.ClickGui
import quoi.module.impl.render.clickgui.ClickGui.reopen
import quoi.module.settings.group.SettingGroup
import quoi.module.settings.impl.SelectorComponent

object VisualsSettings : SettingGroup(
    ClickGui,
    SelectorComponent("Visuals", "Dark", arrayListOf("Light", "Dark", "Onyx")).onValueChanged { _, _ -> reopen() }
) {
    val selectedTheme get() = (component as SelectorComponent<*>).selected
    val colour by colourPicker("Colour", Colour.CYAN).asParent()
    val classColors by selector(
        "Class colors",
        "Hypixel Style",
        listOf("Hypixel Style", "Noamm Style"),
        desc = "Noamm Style swaps the Archer and Berserk colours."
    )

    val menuSize by slider("Menu size", 100, 50, 200, 5, desc = "Size of all menus and notifications.", unit = "%")
    val hudSize by slider("HUD size", 100, 50, 200, 5, desc = "Size of all HUDs.", unit = "%")

    var rainbowSpeed by slider("Rainbow colour speed", 0.5f, 0.05f, 5.0f, 0.05f)
}
