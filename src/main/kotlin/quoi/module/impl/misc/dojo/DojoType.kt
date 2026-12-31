package quoi.module.impl.misc.dojo

import quoi.api.skyblock.location.Area

enum class DojoType : Area {
    FORCE,
    STAMINA,
    MASTERY,
    DISCIPLINE,
    SWIFTNESS,
    CONTROL,
    TENACITY,
    NONE;

    override fun inArea(): Boolean = Dojo.dojoType == this

    companion object {
        fun fromString(string: String): DojoType = entries.firstOrNull { string.contains(it.name) } ?: NONE
    }
}
