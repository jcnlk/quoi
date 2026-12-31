package quoi.module.impl.misc.customtriggers

import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket
import net.minecraft.network.protocol.game.ClientboundSoundPacket
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.projectile.FishingHook
import quoi.QuoiMod.logger
import quoi.QuoiMod.mc
import quoi.api.events.*
import quoi.api.events.core.EventListener
import quoi.api.events.core.on
import quoi.api.input.Keyboard
import quoi.api.skyblock.Pet
import quoi.api.skyblock.SkyblockPlayer
import quoi.api.skyblock.location.Location
import quoi.config.ConfigChange
import quoi.config.ConfigMap
import quoi.config.ConfigSystem
import quoi.config.configProfiles
import quoi.config.profileConfigPath
import quoi.config.typedEntries
import quoi.module.impl.misc.customtriggers.actions.TriggerAction
import quoi.module.impl.misc.customtriggers.conditions.TriggerCondition
import quoi.module.impl.misc.customtriggers.triggers.DungeonSecretTrigger
import quoi.module.impl.misc.customtriggers.triggers.Trigger
import quoi.utils.ChatUtils.modMessage
import quoi.utils.StringUtils.noControlCodes
import quoi.utils.inGame
import quoi.utils.skyblock.item.ItemUtils.cleanName
import quoi.utils.skyblock.item.ItemUtils.skyblockId
import java.io.File
import kotlin.math.roundToInt

/**
 * Connects game events to [TriggerEngine] and manages saved rules and editor previews.
 */
object TriggerManager : EventListener {
    private var store = createStore(profileConfigPath)

    private fun createStore(directory: File, strict: Boolean = false) =
        TriggerStore(File(directory, "custom_triggers.json"), ConfigSystem.gson, strict) { message, error ->
            logger.warn(message, error)
        }
    val triggers: ConfigMap<String, MutableList<TriggerRule>> get() = store.triggers
    val triggerEntries by lazy { typedEntries<Trigger>().sortedBy { it.first } }
    val conditionEntries by lazy { typedEntries<TriggerCondition>().sortedBy { it.first } }
    val actionEntries by lazy { typedEntries<TriggerAction>().sortedBy { it.first } }

    private val engine = TriggerEngine(
        triggers = { triggers.values.flatten() },
        isActive = { canRun },
        failureCooldownTicks = { (CustomTriggers.failureCooldownSeconds * 20).roundToInt() },
        onError = { trigger, error ->
            logger.error("Custom trigger '${trigger.name}' run failed", error)
            modMessage("&cCustom trigger '${trigger.name}' run failed: ${error.message ?: "Unexpected error"}.")
        },
        onRunFailure = { trigger, message ->
            modMessage("&cCustom trigger '${trigger.name}' run failed: $message.")
        },
        onRun = { trigger -> runs.getOrPut(trigger.id) { RunStats() }.record() }
    )

    /** Action starts in this game session, excluding editor tests. */
    class RunStats(var count: Int = 0, var lastMillis: Long = 0L) {
        fun record() {
            count++
            lastMillis = System.currentTimeMillis()
        }
    }

    private val runs = hashMapOf<String, RunStats>()

    fun runStats(trigger: TriggerRule): RunStats? = runs[trigger.id]
    private var previewTrigger: TriggerRule? = null
    private val previewEngine = TriggerEngine(
        triggers = { listOfNotNull(previewTrigger) },
        isActive = { editing && canRunInWorld },
        onError = { _, error ->
            logger.error("Custom trigger preview failed", error)
            modMessage("&cTrigger preview failed: ${error.message ?: "Unexpected error"}")
        },
        onRunFailure = { _, message ->
            modMessage("&cTrigger preview failed: $message")
        }
    )
    private var initialized = false
    var editing = false
        set(value) {
            field = value
            reset()
        }

    private val canRunInWorld get() = CustomTriggers.enabled && Location.inSkyblock && inGame
    private val canRun get() = canRunInWorld && !editing

    fun init() {
        if (initialized) return
        initialized = true
        if (triggers.isEmpty()) triggers["General"] = mutableListOf()
        configProfiles.registerReload { directory ->
            val previous = store
            val target = createStore(directory, strict = true)
            ConfigChange(apply = { store = target }, rollback = { store = previous })
        }

        on<TickEvent.End> {
            if (editing) previewEngine.tick()
            else if (!canRun) reset()
            else engine.tick()
        }
        on<TickEvent.Server> {
            if (editing) previewEngine.tick(server = true)
            else if (canRun) engine.tick(server = true)
        }
        on<ChatEvent.Receive> {
            if (!canRun) return@on
            val context = TriggerContext.Chat(message.noControlCodes)
            engine.handle(context)
            if (context.cancelled) cancel()
        }
        on<ChatEvent.Sent> {
            if (!canRun || !isCommand) return@on
            val context = TriggerContext.Command(message.removePrefix("/"))
            engine.handle(context)
            if (context.cancelled) cancel()
        }
        on<KeyEvent.Press> {
            if (canRun && mc.gui.screen() == null) engine.handle(TriggerContext.Key(Keyboard.key(key)))
        }
        on<MouseEvent.Click> {
            if (canRun && mc.gui.screen() == null && state) engine.handle(TriggerContext.Key(key))
        }
        on<PacketEvent.ReceivedPost> {
            if (!canRun) return@on
            val context = when (val sound = packet) {
                is ClientboundSoundPacket -> TriggerContext.Sound(sound.sound.registeredName, sound.volume, sound.pitch)
                is ClientboundSoundEntityPacket -> TriggerContext.Sound(
                    sound.sound.registeredName,
                    sound.volume,
                    sound.pitch
                )

                else -> titleContext(packet) ?: return@on
            }
            engine.handle(context)
        }
        on<AreaEvent.Main> {
            if (canRun) engine.handle(TriggerContext.Area(area, Location.subarea))
        }
        on<AreaEvent.Sub> {
            if (canRun) engine.handle(TriggerContext.Area(Location.currentArea, subarea))
        }
        on<DungeonEvent.Enter> {
            if (canRun) engine.handle(TriggerContext.Dungeon(TriggerContext.Dungeon.Event.ENTER, floor = floor))
        }
        on<DungeonEvent.Start> {
            if (canRun) engine.handle(
                TriggerContext.Dungeon(
                    TriggerContext.Dungeon.Event.START,
                    floor = quoi.api.skyblock.dungeon.Dungeon.floor
                )
            )
        }
        on<DungeonEvent.PhaseComplete> {
            if (canRun) engine.handle(
                TriggerContext.Dungeon(
                    TriggerContext.Dungeon.Event.PHASE_COMPLETE,
                    phase = phase
                )
            )
        }
        on<DungeonEvent.StageComplete> {
            if (canRun) engine.handle(
                TriggerContext.Dungeon(
                    TriggerContext.Dungeon.Event.STAGE_COMPLETE,
                    stage = stage
                )
            )
        }
        on<DungeonEvent.DoorOpen> {
            if (canRun) engine.handle(TriggerContext.Dungeon(TriggerContext.Dungeon.Event.DOOR_OPEN, detail = opener))
        }
        on<DungeonEvent.Secret.Interact> { handleSecret(DungeonSecretTrigger.SecretType.BLOCK) }
        on<DungeonEvent.Secret.Item> { handleSecret(DungeonSecretTrigger.SecretType.ITEM) }
        on<DungeonEvent.Secret.Bat> { handleSecret(DungeonSecretTrigger.SecretType.BAT) }
        on<DungeonEvent.Dragon.Spawn> {
            if (canRun) engine.handle(TriggerContext.Dragon(spawned = true, dragon = dragon))
        }
        on<DungeonEvent.Dragon.Death> {
            if (canRun) engine.handle(TriggerContext.Dragon(spawned = false, dragon = dragon))
        }
        on<TerminalEvent.Open> {
            if (canRun) engine.handle(TriggerContext.Terminal(opened = true, type = terminal.type))
        }
        on<TerminalEvent.Close> {
            if (canRun) engine.handle(TriggerContext.Terminal(opened = false, type = terminal.type))
        }
        on<SkyblockPlayerEvent.Leap> {
            if (canRun) engine.handle(TriggerContext.Leap(target.name, target.clazz))
        }
        on<SkyblockPlayerEvent.HealthChange> {
            if (canRun && health < previous) {
                engine.handle(TriggerContext.Health(previous - health, health, SkyblockPlayer.effectiveMaxHealth))
            }
        }
        on<SkyblockPlayerEvent.Invincibility.Proc> {
            if (canRun) engine.handle(TriggerContext.Invincibility(type))
        }
        on<PetEvent.Change> {
            if (canRun) engine.handle(TriggerContext.Pet(pet?.name?.let(Pet::cleanName), cause))
        }
        on<PartyEvent.Member.Join> {
            if (canRun) engine.handle(TriggerContext.Party(name, clazz))
        }
        on<PartyEvent.Disband> {
            if (canRun) engine.handle(TriggerContext.Party(null, null))
        }
        on<PlayerEvent.Interact.RightClick> {
            if (!canRun || item.isEmpty) return@on
            engine.handle(TriggerContext.ItemUse(item.cleanName, item.skyblockId.orEmpty()))
        }
        on<EntityEvent.Spawn> {
            if (canRun && entity.isOwnFishingHook()) engine.handle(TriggerContext.Fishing(cast = true))
        }
        on<EntityEvent.Despawn> {
            // chunk unloads and world changes are not reels
            if (canRun && entity.isOwnFishingHook() && entity.removalReason?.shouldDestroy() == true) {
                engine.handle(TriggerContext.Fishing(cast = false))
            }
        }
        on<PartyEvent.Message> {
            if (canRun) engine.handle(TriggerContext.PartyMessage(sender, content))
        }
        on<ContainerEvent.Open> {
            if (canRun) engine.handle(TriggerContext.Container(container.title))
        }
        on<WorldEvent.Change> { reset() }
        on<ServerEvent.Disconnect> { reset() }
    }

    private fun Entity.isOwnFishingHook() = this is FishingHook && mc.player != null && playerOwner == mc.player

    private fun handleSecret(type: DungeonSecretTrigger.SecretType) {
        if (canRun) engine.handle(TriggerContext.Dungeon(TriggerContext.Dungeon.Event.SECRET, detail = type.name))
    }

    private fun titleContext(packet: Packet<*>) = when (packet) {
        is ClientboundSetTitleTextPacket -> TriggerContext.Title(packet.text.string.noControlCodes, subtitle = false)
        is ClientboundSetSubtitleTextPacket -> TriggerContext.Title(packet.text.string.noControlCodes, subtitle = true)
        else -> null
    }

    fun reset() {
        engine.reset()
        previewEngine.reset()
        previewTrigger = null
    }

    /**
     * @return why [test] cannot run, or `null` if it can start
     */
    fun testError(trigger: TriggerRule): String? {
        if (!CustomTriggers.enabled) return "Turn on the Custom Triggers module first."
        if (!editing || mc.player == null || mc.level == null) return "Join a world to run actions."
        if (!Location.inSkyblock) return "Actions only run in SkyBlock."
        trigger.validationError()?.let { return it }
        if (trigger.actions.any {
                it.requiredEvent != null
            }
        ) return "Hide and replace actions need a real chat message."
        return null
    }

    fun testRunning(trigger: TriggerRule) = previewTrigger?.id == trigger.id && previewEngine.busy

    /**
     * Tests the actions of a rule while the editor is open.
     * Event-editing actions require a real event and cannot be previewed.
     *
     * @return an error message if the preview cannot start, otherwise `null`
     */
    fun test(trigger: TriggerRule): String? {
        testError(trigger)?.let { return it }
        val snapshot = ConfigSystem.gson.fromJson(ConfigSystem.gson.toJson(trigger), TriggerRule::class.java)
            .copy(enabled = true)
        reset()
        previewTrigger = snapshot
        previewEngine.preview(snapshot)
        return null
    }

    fun addTrigger(group: String, trigger: TriggerRule) {
        triggers.getOrPut(group) { mutableListOf() }.add(trigger)
        triggers.save()
    }

    val saveError get() = store.saveError

    fun unsupportedCount(group: String) = store.unsupportedCount(group)

    fun addGroup(): String {
        val name = generateSequence(1) { it + 1 }.map { "Group $it" }.first { it !in triggers }
        triggers[name] = mutableListOf()
        return name
    }

    fun deleteGroup(name: String) {
        reset()
        triggers.remove(name)
        triggers.save()
    }

    fun renameGroup(old: String, name: String): Boolean {
        val new = name.trim()
        if (new.isEmpty() || new.length > 40 || new in triggers) return false
        if (old !in triggers) return false
        store.renameGroup(old, new)
        return true
    }
}
