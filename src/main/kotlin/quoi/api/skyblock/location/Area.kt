package quoi.api.skyblock.location

import quoi.api.events.AreaEvent

/**
 * represents a checkable area condition. every change has to be announced with an [AreaEvent.Update]
 *
 * decouples main [Island] location from active state conditions.
 * simple locations (like [Island.Hub]) implement this directly via the [Island] enum,
 * while complex states (like specific dungeon floors) use dedicated data classes
 * created via the [invoke] operator. the state of a feature works too, like the current slayer quest.
 */
fun interface Area {

    /**
     * checks if the player is in this area and all conditions are met
     */
    fun inArea(): Boolean

    /**
     * this area without [others]
     */
    fun except(vararg others: Area): Area = Area { inArea() && others.none { it.inArea() } }
}
