package quoi.module.impl.render.clickgui.impl

import quoi.annotations.Internal
import quoi.module.impl.render.clickgui.ClickGui
import quoi.module.settings.group.SettingGroup
import quoi.module.settings.impl.TextComponent

@Internal
object Data : SettingGroup(ClickGui, TextComponent("").hide()) {
    var currentPet by textInput("Current pet", length = 0).hide()
}
