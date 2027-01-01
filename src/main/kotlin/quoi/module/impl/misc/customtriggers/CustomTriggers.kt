package quoi.module.impl.misc.customtriggers

import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket
import net.minecraft.network.protocol.game.ClientboundSoundPacket
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.projectile.FishingHook
import quoi.QuoiMod.mc
import quoi.api.events.*
import quoi.api.events.core.on
import quoi.api.input.Keyboard
import quoi.api.skyblock.Pet
import quoi.api.skyblock.SkyblockPlayer
import quoi.api.skyblock.dungeon.Dungeon
import quoi.api.skyblock.location.Location
import quoi.module.Module
import quoi.module.impl.misc.customtriggers.triggers.DungeonSecretTrigger
import quoi.module.impl.misc.customtriggers.ui.TriggerEditor
import quoi.utils.StringUtils.noControlCodes
import quoi.utils.skyblock.item.ItemUtils.cleanName
import quoi.utils.skyblock.item.ItemUtils.skyblockId
import quoi.utils.ui.screens.UIScreen.Companion.open

object CustomTriggers : Module(
    "Custom Triggers",
    desc = "Run configurable actions in SkyBlock when events and conditions match.",
    tag = Tag.BETA
) {
    internal val failureCooldownSeconds by slider(
        "Failure cooldown",
        10.0,
        0.0,
        60.0,
        0.05,
        unit = "s",
        desc = "Time before a failed trigger can run again. Set to 0 to disable the cooldown."
    )

    @Suppress("unused")
    private val editor by button("Open editor") { open(TriggerEditor().build()) }

    init {
        TriggerManager.load()
        command.sub("ct") {
            open(TriggerEditor().build())
        }.description("Opens Custom Triggers editor.").aliases("customtriggers", "triggers")

        on<TickEvent.End> { TriggerManager.tick() }
        on<TickEvent.Server> { TriggerManager.tick(server = true) }

        on<ChatEvent.Receive> {
            val context = TriggerContext.Chat(message.noControlCodes)
            handle(context)
            if (context.cancelled) cancel()
        }
        on<ChatEvent.Sent> {
            if (!isCommand) return@on
            val context = TriggerContext.Command(message.removePrefix("/"))
            handle(context)
            if (context.cancelled) cancel()
        }
        on<KeyEvent.Press> {
            if (mc.gui.screen() == null) handle(TriggerContext.Key(Keyboard.key(key)))
        }
        on<MouseEvent.Click> {
            if (mc.gui.screen() == null && state) handle(TriggerContext.Key(key))
        }
        on<PacketEvent.ReceivedPost, ClientboundSoundPacket> {
            handle(TriggerContext.Sound(packet.sound.registeredName, packet.volume, packet.pitch))
        }
        on<PacketEvent.ReceivedPost, ClientboundSoundEntityPacket> {
            handle(TriggerContext.Sound(packet.sound.registeredName, packet.volume, packet.pitch))
        }
        on<PacketEvent.ReceivedPost, ClientboundSetTitleTextPacket> { handleTitle(packet.text, subtitle = false) }
        on<PacketEvent.ReceivedPost, ClientboundSetSubtitleTextPacket> { handleTitle(packet.text, subtitle = true) }
        on<AreaEvent.Main> { handle(TriggerContext.Area(area, Location.subarea)) }
        on<AreaEvent.Sub> { handle(TriggerContext.Area(Location.currentArea, subarea)) }
        on<DungeonEvent.Enter> { handle(TriggerContext.Dungeon(TriggerContext.Dungeon.Event.ENTER, floor = floor)) }
        on<DungeonEvent.Start> {
            handle(TriggerContext.Dungeon(TriggerContext.Dungeon.Event.START, floor = Dungeon.floor))
        }
        on<DungeonEvent.PhaseComplete> {
            handle(TriggerContext.Dungeon(TriggerContext.Dungeon.Event.PHASE_COMPLETE, phase = phase))
        }
        on<DungeonEvent.StageComplete> {
            handle(TriggerContext.Dungeon(TriggerContext.Dungeon.Event.STAGE_COMPLETE, stage = stage))
        }
        on<DungeonEvent.DoorOpen> {
            handle(TriggerContext.Dungeon(TriggerContext.Dungeon.Event.DOOR_OPEN, detail = opener))
        }
        on<DungeonEvent.Secret.Interact> { handleSecret(DungeonSecretTrigger.SecretType.BLOCK) }
        on<DungeonEvent.Secret.Item> { handleSecret(DungeonSecretTrigger.SecretType.ITEM) }
        on<DungeonEvent.Secret.Bat> { handleSecret(DungeonSecretTrigger.SecretType.BAT) }
        on<DungeonEvent.Dragon.Spawn> { handle(TriggerContext.Dragon(spawned = true, dragon = dragon)) }
        on<DungeonEvent.Dragon.Death> { handle(TriggerContext.Dragon(spawned = false, dragon = dragon)) }
        on<TerminalEvent.Open> { handle(TriggerContext.Terminal(opened = true, type = terminal.type)) }
        on<TerminalEvent.Close> { handle(TriggerContext.Terminal(opened = false, type = terminal.type)) }
        on<SkyblockPlayerEvent.Leap> { handle(TriggerContext.Leap(target.name, target.clazz)) }
        on<SkyblockPlayerEvent.HealthChange> {
            if (health < previous) {
                handle(TriggerContext.Health(previous - health, health, SkyblockPlayer.effectiveMaxHealth))
            }
        }
        on<SkyblockPlayerEvent.Invincibility.Proc> { handle(TriggerContext.Invincibility(type)) }
        on<PetEvent.Change> { handle(TriggerContext.Pet(pet?.name?.let(Pet::cleanName), cause)) }
        on<PartyEvent.Member.Join> { handle(TriggerContext.Party(name, clazz)) }
        on<PartyEvent.Disband> { handle(TriggerContext.Party(null, null)) }
        on<PlayerEvent.Interact.RightClick> {
            if (item.isEmpty) return@on
            handle(TriggerContext.ItemUse(item.cleanName, item.skyblockId.orEmpty()))
        }
        on<EntityEvent.Spawn> {
            if (entity.isOwnFishingHook()) handle(TriggerContext.Fishing(cast = true))
        }
        on<EntityEvent.Despawn> {
            // chunk unloads and world changes are not reels
            if (entity.isOwnFishingHook() && entity.removalReason?.shouldDestroy() == true) {
                handle(TriggerContext.Fishing(cast = false))
            }
        }
        on<PartyEvent.Message> { handle(TriggerContext.PartyMessage(sender, content)) }
        on<ContainerEvent.Open> { handle(TriggerContext.Container(container.title)) }
        on<ConfigEvent.Switch> { TriggerManager.reset() }
        on<WorldEvent.Change> { TriggerManager.reset() }
        on<ServerEvent.Disconnect> { TriggerManager.reset() }
    }

    private fun Entity.isOwnFishingHook() = this is FishingHook && mc.player != null && playerOwner == mc.player

    private fun handleSecret(type: DungeonSecretTrigger.SecretType) {
        handle(TriggerContext.Dungeon(TriggerContext.Dungeon.Event.SECRET, detail = type.name))
    }

    private fun handleTitle(text: Component, subtitle: Boolean) {
        handle(TriggerContext.Title(text.string.noControlCodes, subtitle))
    }

    private fun handle(context: TriggerContext) = TriggerManager.handle(context)

    override fun onDisable() = TriggerManager.reset()
}
