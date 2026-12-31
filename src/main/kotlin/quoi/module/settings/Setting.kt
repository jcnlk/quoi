package quoi.module.settings

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet
import quoi.QuoiMod.logger
import kotlin.properties.PropertyDelegateProvider
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

abstract class Setting<T>(val name: String, var description: String = "",) :
    ReadWriteProperty<SettingsDSL, T>,
    PropertyDelegateProvider<SettingsDSL, ReadWriteProperty<SettingsDSL, T>> {

    /**
     * Default value of the setting
     */
    abstract val default: T

    /**
     * Value of the setting
     */
    abstract var value: T

    /**
     * Changes whenever [value] changes, used to notify listeners
     *
     * Settings that use themselves as [value] override this, since their [hashCode] has to match [equals]
     */
    protected open val valueState: Any?
        get() = value.hashCode()

    private val listeners = mutableListOf<(T) -> Unit>()
    private var notifiedState: Any? = null

    /**
     * Calls [action] with the new value whenever it changed
     *
     * Editing a collection [value] directly isn't noticed.
     */
    fun onValueChanged(action: (T) -> Unit) = apply {
        if (listeners.isEmpty()) notifiedState = valueState
        listeners += action
    }

    /**
     * Has to be called after [value] was set
     */
    protected fun changed() {
        if (listeners.isEmpty()) return
        if (batchDepth > 0) {
            batched += this
            return
        }

        val state = valueState
        if (state == notifiedState) return
        notifiedState = state

        for (listener in listeners) {
            // one failing listener shouldn't stop the others or the config from loading
            @Suppress("TooGenericExceptionCaught")
            try {
                listener(value)
            } catch (e: Exception) {
                logger.error("Failed to handle a change of the setting $jsonName", e)
            }
        }
    }

    /**
     * Resets the setting to the default value
     */
    open fun reset() {
        value = default
    }

    var jsonName: String = name
        private set

    override operator fun provideDelegate(
        thisRef: SettingsDSL,
        property: KProperty<*>
    ): ReadWriteProperty<SettingsDSL, T> {
        thisRef.register(this)
        return this
    }

    override operator fun getValue(thisRef: SettingsDSL, property: KProperty<*>): T = value

    override operator fun setValue(thisRef: SettingsDSL, property: KProperty<*>, value: T) {
        this.value = value
    }

    companion object {

        val gson: Gson = GsonBuilder().setPrettyPrinting().create()

        private var batchDepth = 0
        private val batched = ReferenceLinkedOpenHashSet<Setting<*>>()

        /**
         * Delays listeners until [block] is done so they only get the final values
         */
        fun <R> batch(block: () -> R): R {
            batchDepth++
            try {
                return block()
            } finally {
                if (--batchDepth == 0) {
                    val settings = batched.toList()
                    batched.clear()
                    settings.forEach { it.changed() }
                }
            }
        }

        // allows you to set a custom json name for config file to have duplicate setting names in ui
        fun <K : Setting<T>, T> K.json(name: String): K {
            jsonName = name
            return this
        }
    }
}
