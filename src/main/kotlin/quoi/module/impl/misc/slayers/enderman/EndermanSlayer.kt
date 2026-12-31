package quoi.module.impl.misc.slayers.enderman

import quoi.api.skyblock.location.Island
import quoi.module.impl.misc.slayers.ISlayer
import quoi.module.impl.misc.slayers.Slayers
import quoi.module.settings.group.SettingGroup

object EndermanSlayer : SettingGroup(Slayers, "Enderman", area = Island.TheEnd), ISlayer {
    @Suppress("unused")
    private val feat = listOf(BeaconESP)
}
