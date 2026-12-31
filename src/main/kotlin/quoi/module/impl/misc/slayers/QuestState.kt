package quoi.module.impl.misc.slayers

import quoi.api.skyblock.location.Area

enum class QuestState : Area {
    SPAWNING,
    KILLING,
    FAILED,
    SLAIN,
    NONE;

    override fun inArea(): Boolean = Slayers.questState == this
}
