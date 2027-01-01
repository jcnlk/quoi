package quoi.module.impl.misc.customtriggers

import quoi.QuoiMod.logger
import quoi.QuoiMod.mc
import quoi.api.skyblock.location.Location
import quoi.config.ConfigChange
import quoi.config.ConfigMap
import quoi.config.ConfigSystem
import quoi.config.configProfiles
import quoi.config.profileConfigPath
import quoi.config.typedEntries
import quoi.module.impl.misc.customtriggers.actions.TriggerAction
import quoi.module.impl.misc.customtriggers.conditions.TriggerCondition
import quoi.module.impl.misc.customtriggers.triggers.Trigger
import quoi.utils.ChatUtils.modMessage
import quoi.utils.inGame
import java.io.File
import kotlin.math.roundToInt

/**
 * Manages saved rules and editor previews. [CustomTriggers] passes the game events to it.
 */
object TriggerManager {
    private const val FILE_NAME = "custom_triggers.json"

    private var store = createStore(File(profileConfigPath, FILE_NAME))

    private fun createStore(file: File, strict: Boolean = false) =
        TriggerStore(file, ConfigSystem.gson, strict) { message, error ->
            logger.warn(message, error)
        }
    val triggers: ConfigMap<String, MutableList<TriggerRule>> get() = store.triggers
    val triggerEntries by lazy { typedEntries<Trigger>().sortedBy { it.first } }
    val conditionEntries by lazy { typedEntries<TriggerCondition>().sortedBy { it.first } }
    val actionEntries by lazy { typedEntries<TriggerAction>().sortedBy { it.first } }

    private val engine = TriggerEngine(
        triggers = { triggers.values.flatten() },
        isActive = { canRun && !editing },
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
        isActive = { canRun && editing },
        onError = { _, error ->
            logger.error("Custom trigger preview failed", error)
            modMessage("&cTrigger preview failed: ${error.message ?: "Unexpected error"}")
        },
        onRunFailure = { _, message ->
            modMessage("&cTrigger preview failed: $message")
        }
    )
    var editing = false
        set(value) {
            field = value
            reset()
        }

    private val canRun get() = CustomTriggers.running && inGame

    fun load() {
        if (triggers.isEmpty()) triggers["General"] = mutableListOf()
        configProfiles.registerFile(FILE_NAME) { file ->
            val previous = store
            val target = createStore(file, strict = true)
            ConfigChange(apply = { store = target }, rollback = { store = previous })
        }
    }

    fun handle(context: TriggerContext) = engine.handle(context)

    fun tick(server: Boolean = false) = (if (editing) previewEngine else engine).tick(server)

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
