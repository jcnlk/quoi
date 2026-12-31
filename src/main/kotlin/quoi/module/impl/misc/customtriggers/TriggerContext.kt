package quoi.module.impl.misc.customtriggers

import com.mojang.blaze3d.platform.InputConstants

/**
 * Event values and placeholders shared by the conditions and actions of one rule.
 * Each matching rule and suspended sequence receives a [snapshot].
 */
sealed class TriggerContext(val kind: Kind) {
    enum class Kind {
        PREVIEW,
        CHAT,
        SOUND,
        KEY,
        COMMAND,
        AREA,
        DUNGEON,
        PARTY_MESSAGE,
        CONTAINER,
        FISHING,
        ITEM_USE,
        PET,
        TERMINAL,
        DRAGON,
        LEAP,
        INVINCIBILITY,
        PARTY,
        TITLE,
        HEALTH
    }

    val data = mutableMapOf<String, String>()

    class Preview : TriggerContext(Kind.PREVIEW)
    class Chat(val message: String, var cancelled: Boolean = false) : TriggerContext(Kind.CHAT)
    class Sound(val name: String, val volume: Float, val pitch: Float) : TriggerContext(Kind.SOUND)
    class Key(val key: InputConstants.Key) : TriggerContext(Kind.KEY)
    class Command(val command: String, var cancelled: Boolean = false) : TriggerContext(Kind.COMMAND)
    class Area(val island: quoi.api.skyblock.location.Island?, val subarea: String?) : TriggerContext(Kind.AREA)
    class Dungeon(
        val event: Event,
        val floor: quoi.api.skyblock.dungeon.enums.Floor? = null,
        val phase: quoi.api.skyblock.dungeon.enums.Phase? = null,
        val stage: quoi.api.skyblock.dungeon.enums.Stage? = null,
        /**
         * Door opener name or secret type, depending on [event].
         */
        val detail: String? = null
    ) : TriggerContext(Kind.DUNGEON) {
        enum class Event { ENTER, START, PHASE_COMPLETE, STAGE_COMPLETE, DOOR_OPEN, SECRET }
    }

    class PartyMessage(val sender: String, val message: String) : TriggerContext(Kind.PARTY_MESSAGE)
    class Container(val title: String) : TriggerContext(Kind.CONTAINER)
    class Fishing(val cast: Boolean) : TriggerContext(Kind.FISHING)
    class ItemUse(val name: String, val id: String) : TriggerContext(Kind.ITEM_USE)
    class Pet(val name: String?, val cause: quoi.api.events.PetEvent.Cause) : TriggerContext(Kind.PET)
    class Terminal(val opened: Boolean, val type: quoi.api.skyblock.dungeon.terminals.TerminalType) :
        TriggerContext(Kind.TERMINAL)

    class Dragon(val spawned: Boolean, val dragon: quoi.api.skyblock.dungeon.dragons.WitherDragon) :
        TriggerContext(Kind.DRAGON)

    class Leap(val name: String, val clazz: quoi.api.skyblock.dungeon.enums.DungeonClass) : TriggerContext(Kind.LEAP)
    class Invincibility(val type: quoi.api.skyblock.SkyblockPlayer.InvincibilityType) :
        TriggerContext(Kind.INVINCIBILITY)

    /**
     * Party member change. [name] is `null` when the party was disbanded.
     */
    class Party(val name: String?, val clazz: quoi.api.skyblock.dungeon.enums.DungeonClass?) :
        TriggerContext(Kind.PARTY)

    class Title(val text: String, val subtitle: Boolean) : TriggerContext(Kind.TITLE)

    class Health(val lost: Int, val health: Int, val maxHealth: Int) : TriggerContext(Kind.HEALTH)

    /**
     * Copies event values and placeholders for an independent execution context.
     */
    fun snapshot(): TriggerContext = when (this) {
        is Preview -> Preview()
        is Chat -> Chat(message, cancelled)
        is Sound -> Sound(name, volume, pitch)
        is Key -> Key(key)
        is Command -> Command(command, cancelled)
        is Area -> Area(island, subarea)
        is Dungeon -> Dungeon(event, floor, phase, stage, detail)
        is PartyMessage -> PartyMessage(sender, message)
        is Container -> Container(title)
        is Fishing -> Fishing(cast)
        is ItemUse -> ItemUse(name, id)
        is Pet -> Pet(name, cause)
        is Terminal -> Terminal(opened, type)
        is Dragon -> Dragon(spawned, dragon)
        is Leap -> Leap(name, clazz)
        is Invincibility -> Invincibility(type)
        is Party -> Party(name, clazz)
        is Title -> Title(text, subtitle)
        is Health -> Health(lost, health, maxHealth)
    }.also { it.data.putAll(data) }

    /**
     * Replaces known placeholders in [template] once.
     * Unknown placeholders and placeholders inside captured values are left unchanged.
     */
    fun expand(template: String): String = PLACEHOLDER.replace(template) { data[it.value] ?: it.value }

    private companion object {
        val PLACEHOLDER = Regex("%[A-Za-z0-9_]+%")
    }
}
