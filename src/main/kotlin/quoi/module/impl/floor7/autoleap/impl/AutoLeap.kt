package quoi.module.impl.floor7.autoleap.impl

import net.minecraft.network.protocol.game.ClientboundSoundPacket
import net.minecraft.sounds.SoundEvents
import quoi.api.events.BossBarEvent
import quoi.api.events.ChatEvent
import quoi.api.events.DungeonEvent
import quoi.api.events.PacketEvent
import quoi.api.events.TickEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.on
import quoi.api.skyblock.dungeon.Dungeon
import quoi.api.skyblock.dungeon.Floor7
import quoi.api.skyblock.dungeon.enums.Floor
import quoi.api.skyblock.dungeon.enums.Phase
import quoi.api.skyblock.dungeon.enums.Stage
import quoi.module.Module
import quoi.module.impl.floor7.autoleap.LeapSettings
import quoi.module.impl.floor7.autoleap.LeapTarget
import quoi.module.settings.UIComponent.Companion.childOf
import quoi.utils.skyblock.item.ItemUtils.skyblockId

class AutoLeap(parent: Module) : LeapSettings(parent, "Auto Leap", automatic = true) {
    private val maxorDeath = LeapTarget(
        this,
        "Maxor death leap",
        "Leap when Maxor dies while you are still in P1."
    ) { Floor7.inPhase(Phase.P1) && Floor7.inPhaseAt(Phase.P1) }
    private val firstCrush = LeapTarget(
        this,
        "First crush leap",
        "Leap after Storm's first crush, from any position."
    ) { Floor7.inPhase(Phase.P2) }
    private val secondCrush = LeapTarget(
        this,
        "Second crush leap",
        "Leap after Storm's second crush, from any position."
    ) { Floor7.inPhase(Phase.P2) }
    private val stormDeath = LeapTarget(
        this,
        "Storm death leap",
        "Leap on Storm's death message, from any position."
    ) { Floor7.inPhase(Phase.P2) }
    private val stormEnrage = LeapTarget(
        this,
        "Storm enrage leap",
        "Leap when Storm becomes enraged while P2 is active."
    ) { Floor7.inPhase(Phase.P2) }
    private val necronDeath = LeapTarget(
        this,
        "Necron death leap",
        "Leap when Necron dies while you are still in P4. M7 only."
    ) { Dungeon.floor == Floor.M7 && Floor7.inPhase(Phase.P4) && Floor7.inPhaseAt(Phase.P4) }
    private val firstDragonDeathLeap = LeapTarget(
        this,
        "First dragon death leap",
        "Leap when first dragon dies."
    ) { Floor7.inPhase(Phase.P5) }
    private val whenBlown by switch(
        "Only when gate blown",
        desc = "Also waits for the gate, or the Core entrance in section 4."
    ).childOf(p3)
    private var crystalCount = 0
    private var crushCount = 0
    private var maxorDead = false
    private var p4Leaped = false
    private var necronStunned = false
    private var necronDead = false
    private var pickedUpRelic = false
    private var firstDragonDied = false
    private val relicIds =
        setOf("GREEN_KING_RELIC", "PURPLE_KING_RELIC", "BLUE_KING_RELIC", "ORANGE_KING_RELIC", "RED_KING_RELIC")

    init {
        on<WorldEvent.Change> { reset() }

        on<DungeonEvent.StageComplete> { if (!whenBlown) completeSection(stage) }
        on<DungeonEvent.StageComplete.Full> { if (whenBlown) completeSection(stage) }

        on<ChatEvent.Packet> {
            if (!Floor7.inF7Boss) return@on
            when (unformatted) {
                "[BOSS] Storm: Oof", "[BOSS] Storm: Ouch, that hurt!" -> when (++crushCount) {
                    1 -> firstCrush.leap()
                    2 -> secondCrush.leap()
                }

                "The Energy Laser is charging up!" -> if (p1.enabled && ++crystalCount == 2) p1.leap()
                "⚠ Storm is enraged! ⚠" -> stormEnrage.leap()
                "[BOSS] Storm: I'd be happy to show you what that's like!" -> predev.leap()
                "[BOSS] Necron: Goodbye." -> middle.leap()
                "[BOSS] Necron: ARGH!" -> necronStunned = true
                "[BOSS] Storm: I should have known that I stood no chance." -> stormDeath.leap()
                "${player.name.string} picked up an Energy Crystal!" -> crystal.leap()
                else -> if (Floor7.inStage(
                        Stage.S1,
                        Stage.S2
                    ) && unformatted.startsWith("${player.name.string} completed a device!")
                ) {
                    i4.leap()
                }
            }
        }

        /*
         * based on NoammAddons (CC0-1.0)
         * author: Noamm9
         * original: https://github.com/Noamm9/NoammAddons/blob/9d7af24cbbebf7a9f25d48221672e2b3899b91c8/src/main/kotlin/com/github/noamm9/features/impl/floor7/F7Titles.kt
         *           https://github.com/Noamm9/NoammAddons/blob/9d7af24cbbebf7a9f25d48221672e2b3899b91c8/src/main/kotlin/com/github/noamm9/utils/dungeons/F7Listener.kt
         */
        on<BossBarEvent.Update> {
            if (maxorDead || !Floor7.inPhase(Phase.P1) || !unformatted.contains("maxor", ignoreCase = true)) return@on
            if (progress >= 0.01f) return@on
            maxorDead = true
            maxorDeath.leap()
        }

        on<PacketEvent.Received, ClientboundSoundPacket> {
            if (!necronStunned || necronDead || !Floor7.inPhase(Phase.P4)) return@on
            if (packet.sound.value() != SoundEvents.WITHER_HURT || packet.volume != 15f || packet.pitch != 1f) return@on
            necronDead = true
            necronDeath.leap()
        }

        on<BossBarEvent.Update> {
            if (!p4.enabled || p4Leaped || !p4.matches()) return@on
            if (progress !in 0.001f..0.051f || !unformatted.contains("necron", ignoreCase = true)) return@on
            p4Leaped = true
            p4.leap()
        }

        on<TickEvent.End> {
            if (pickedUpRelic || !relic.enabled || !relic.matches()) return@on
            if (player.inventory.getItem(8).skyblockId !in relicIds) return@on
            pickedUpRelic = relic.leap()
        }

        on<DungeonEvent.DoorOpen> {
            if (!Dungeon.inBoss) leapToDoorOpener(opener)
        }

        on<DungeonEvent.Dragon.Death> {
            if (firstDragonDied || reason == DungeonEvent.Dragon.Death.Reason.SpawnTimeout) return@on
            firstDragonDied = true
            firstDragonDeathLeap.leap()
        }
    }

    private fun completeSection(stage: Stage) {
        if (p3.value && Floor7.inPhaseAt(Phase.P3) && !i4.matches()) leapToSection(stage)
    }

    private fun reset() {
        crystalCount = 0
        crushCount = 0
        maxorDead = false
        p4Leaped = false
        necronStunned = false
        necronDead = false
        pickedUpRelic = false
        firstDragonDied = false
    }
}
