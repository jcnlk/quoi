package quoi.api.skyblock.location

import quoi.api.skyblock.dungeon.Dungeon
import quoi.api.skyblock.dungeon.Floor7
import quoi.api.skyblock.dungeon.enums.Phase
import quoi.api.skyblock.dungeon.enums.Stage
import quoi.module.impl.render.clickgui.ClickGui

enum class Island(val displayName: String, val command: String? = null) : Area {
    // general
    PrivateIsland("Private Island"),
    PrivateIslandGuest("Private Island Guest"), // basically useless but who cares
    Hub("Hub", "hub"),
    DarkAuction("Dark Auction"),
    JerryWorkshop("Jerry's Workshop", "jerry"),

    // farming
    FarmingIsland("The Farming Islands", "farming"),
    Garden("Garden", "garden"),
    GardenGuest("Garden Guest"), // basically useless but who cares

    // fishing
    BackwaterBayou("Backwater Bayou", "bayou"),
    LotusAtoll("Lotus Atoll", "atoll"),

    // combat
    TheEnd("The End", "end"),
    SpiderDen("Spider's Den", "spider"),
    CrimsonIsle("Crimson Isle", "crimson"),

    // instanced
    Dungeon("Catacombs"),
    DungeonHub("Dungeon Hub", "dh"),
    Kuudra("Kuudra"),

    // foraging
    ThePark("The Park", "park"),
    Galatea("Moonglade Marsh", "galatea"),
    TorrhusCanyon("Torrhus Canyon", "canyon"),

    // special/misc
    Safari("Safari", "safari"),
    Rift("The Rift", "rift"),

    // mining
    Golemforge("Golemforge", "golem"),
    DeepCaverns("Deep Caverns", "deep"),
    DwarvenMines("Dwarven Mines", "mines"),
    CrystalHollows("Crystal Hollows", "ch"),
    Mineshaft("Mineshaft"),
    Mining("Mining") {
        override fun inBase(): Boolean = when (Location.currentArea) {
            Golemforge, DeepCaverns, DwarvenMines, CrystalHollows, Mineshaft -> true
            else -> false
        }
    },

    // global
    Skyblock("Skyblock") {
        override fun inBase(): Boolean = Location.inSkyblock || ClickGui.forceSkyblock
    },

    // other
    SinglePlayer("Singleplayer"),
    Unknown("(Unknown)");

    // singleplayer is not skyblock, so it must not pass any island check.
    // use the force toggles in ClickGui to test island-bound features there
    override fun inBase(): Boolean = Location.currentArea === this || (this === Dungeon && isDungeonForced())

    override fun inActive(): Boolean = true

    // islands have no active state, skip the extra inActive call
    override fun inArea(): Boolean = inBase()

    fun isArea(area: Island): Boolean = this === area || (area === Dungeon && isDungeonForced())

    fun isArea(vararg areas: Island): Boolean = this in areas

    private fun isDungeonForced(): Boolean = Location.onP3Sim || ClickGui.forceDungeons
}

/**
 * dungeon area condition with optional floor, clear, or boss filters.
 *
 * created via [Island.invoke]
 * example:
 *  `Island.Dungeon(floor = 7, inClear = true)`
 *  in this case [Area.inActive] will be true only
 *  when [Dungeon.floor] number is `7` and [Dungeon.inClear] is `true`
 */
data class DungeonInstance(
    val floor: Int? = null,
    val inClear: Boolean? = null,
    val inBoss: Boolean? = null,
    val phase: Phase? = null,
    val stage: Stage? = null
) : Area {
    override fun inBase(): Boolean = Island.Dungeon.inBase()

    override fun inActive(): Boolean {
        floor?.let { if (Dungeon.floor?.floorNumber != it) return false }
        inClear?.let { if (it && !Dungeon.inClear) return false }
        inBoss?.let { if (it && !Dungeon.inBoss) return false }
        phase?.let { if (!Floor7.inPhase(it)) return false }
        stage?.let { if (!Floor7.inStage(it)) return false }
        return true
    }
}

/**
 * operator for the `Island.Dungeon(..)` syntax.
 *
 * - [Island.Dungeon] returns [DungeonInstance] with specified filters
 * - all other islands return [Island] enum entry itself
 *
 * ## extending
 * to add conditional areas for other islands (e.g. kuudra tier or phases),
 * add nullable params here and create a corresponding data class implementing [Area]
 */
operator fun Island.invoke(
    floor: Int? = null,
    inClear: Boolean? = null,
    inBoss: Boolean? = null,
    phase: Phase? = null,
    stage: Stage? = null
): Area = when (this) {
    Island.Dungeon -> DungeonInstance(floor, inClear, inBoss, phase, stage)
    else -> this
}
