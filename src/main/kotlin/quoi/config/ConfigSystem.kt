package quoi.config

import com.google.gson.*
import com.google.gson.internal.Streams
import com.google.gson.reflect.TypeToken
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonWriter
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import quoi.QuoiMod.logger
import quoi.module.impl.dungeon.autoroutes.RouteAwait
import quoi.module.impl.dungeon.autoroutes.RouteNode
import quoi.module.impl.dungeon.autoroutes.RouteRegistry
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.misc.customtriggers.actions.TriggerAction
import quoi.module.impl.misc.customtriggers.conditions.TriggerCondition
import quoi.module.impl.misc.customtriggers.triggers.Trigger
import quoi.utils.ChatUtils
import quoi.utils.ChatUtils.modMessage
import java.io.File
import java.lang.reflect.Type
import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KClass
import kotlin.reflect.full.createInstance
import kotlin.reflect.full.findAnnotation
import quoi.module.impl.general.actionrings.RingRegistry as ActionRingRegistry

/**
 * based on CatgirlAddons (Unlicense)
 * author: CatgirlAddons contributors
 * original: https://github.com/Noamm9/CatgirlAddons/blob/main/src/main/kotlin/catgirlroutes/utils/ConfigSystem.kt
 */
val configPath = File("config/quoi!")

@PublishedApi
internal val profileConfigPath get() = configProfiles.active.settingsDirectory

object ConfigSystem {
    @PublishedApi
    internal val failedLoads = mutableSetOf<File>()

    val gson: Gson = GsonBuilder()
        .registerTypeHierarchyAdapter(Vec3::class.java, Vec3Adapter())
        .registerTypeHierarchyAdapter(BlockPos::class.java, BlockPosAdapter())
        .registerTypeAdapterFactory(typeAdapter<TriggerAction>())
        .registerTypeAdapterFactory(typeAdapter<TriggerCondition>())
        .registerTypeAdapterFactory(typeAdapter<Trigger>())
        .registerTypeAdapterFactory(routeNodeAdapter<RouteNode>(RouteRegistry.registeredNodeTypes))
        .registerTypeAdapterFactory(routeNodeAdapter<RouteAwait>(RouteRegistry.awaitTypes))
        .registerTypeAdapterFactory(routeNodeAdapter<ActionRing>(ActionRingRegistry.ringClasses))
        .setPrettyPrinting()
        .create()

    inline fun <reified T : Any> load(file: File, noinline default: () -> T): T =
        load(file, object : TypeToken<T>() {}.type, default)

    // a malformed config falls back to defaults instead of crashing the game
    @PublishedApi
    @Suppress("TooGenericExceptionCaught")
    internal fun <T : Any> load(file: File, type: Type, default: () -> T): T {
        val key = file.absoluteFile.normalize()
        if (!file.exists()) {
            file.parentFile.mkdirs()
            val initial = default()
            failedLoads.remove(key)
            save(file, initial)
            return initial
        }
        return try {
            val loaded = read<T>(file, type)
            failedLoads.remove(key)
            loaded
        } catch (error: Exception) {
            failedLoads.add(key)
            logger.error(
                "Could not load ${file.absolutePath}. Saving is blocked until the file is successfully reloaded.",
                error
            )
            default()
        }
    }

    internal fun <T : Any> read(file: File, type: Type): T = file.reader().use { gson.fromJson<T>(it, type) }
        ?: throw JsonParseException("Config ${file.name} is empty or null.")

    fun save(file: File, data: Any) = runCatching {
        check(file.absoluteFile.normalize() !in failedLoads) {
            "Saving ${file.absolutePath} is blocked because loading failed. Fix the config and reload it first."
        }
        writeConfigAtomically(file) { gson.toJson(data, it) }
    }.onFailure {
        modMessage(
            ChatUtils.button(
                "&cError occurred while saving the config ${file.name} &7(click to copy)",
                command = "/quoidev copy ${it.stackTraceToString()}",
                hoverText = "Click to copy"
            )
        )
        it.printStackTrace()
    }
}

class ConfigList<E>(
    private val list: MutableList<E>,
    private val onMutation: () -> Unit,
    private val onReload: () -> Unit
) : AbstractMutableList<E>() {

    fun save() = onMutation()
    fun reload() = onReload()

    override val size: Int get() = list.size
    override fun get(index: Int): E = list[index]

    private inline fun <R> modify(block: () -> R): R {
        val result = block()
        onMutation()
        return result
    }

    override fun add(index: Int, element: E) = modify { list.add(index, element) }
    override fun removeAt(index: Int): E = modify { list.removeAt(index) }
    override fun set(index: Int, element: E): E = modify { list.set(index, element) }

    override fun addAll(index: Int, elements: Collection<E>) = modify { list.addAll(index, elements) }
    override fun addAll(elements: Collection<E>) = modify { list.addAll(elements) }
    override fun removeAll(elements: Collection<E>) = modify { list.removeAll(elements) }
    override fun retainAll(elements: Collection<E>) = modify { list.retainAll(elements) }
    override fun clear() = modify { list.clear() }
}

inline fun <reified T : Any> configList(name: String, directory: File? = null): ReadOnlyProperty<Any?, ConfigList<T>> {
    val config = CollectionConfig(
        name,
        directory,
        object : TypeToken<MutableList<T>>() {}.type,
        { mutableListOf<T>() },
        { it.toMutableList() }
    ) { replacement ->
        clear()
        addAll(replacement)
    }
    val wrapper = ConfigList(config.data, config::save, config::reload)
    return ReadOnlyProperty { _, _ -> wrapper }
}

class ConfigMap<K, V>(
    private val map: MutableMap<K, V>,
    private val onMutation: () -> Unit,
    private val onReload: () -> Unit
) : AbstractMutableMap<K, V>() {

    fun save() = onMutation()
    fun reload() = onReload()

    override val size: Int get() = map.size
    override val entries: MutableSet<MutableMap.MutableEntry<K, V>> =
        object : AbstractMutableSet<MutableMap.MutableEntry<K, V>>() {
            override val size: Int get() = map.size

            override fun iterator(): MutableIterator<MutableMap.MutableEntry<K, V>> {
                val iterator = map.entries.iterator()
                return object : MutableIterator<MutableMap.MutableEntry<K, V>> {
                    override fun hasNext() = iterator.hasNext()

                    override fun next(): MutableMap.MutableEntry<K, V> {
                        val entry = iterator.next()
                        return object : MutableMap.MutableEntry<K, V> by entry {
                            override fun setValue(newValue: V): V = modify { entry.setValue(newValue) }
                            override fun equals(other: Any?) = entry == other
                            override fun hashCode() = entry.hashCode()
                            override fun toString() = entry.toString()
                        }
                    }

                    override fun remove() = modify { iterator.remove() }
                }
            }

            override fun add(element: MutableMap.MutableEntry<K, V>): Boolean = throw UnsupportedOperationException()
            override fun clear() = this@ConfigMap.clear()
        }

    private inline fun <R> modify(block: () -> R): R {
        val result = block()
        onMutation()
        return result
    }

    override fun put(key: K, value: V): V? = modify { map.put(key, value) }
    override fun remove(key: K): V? = modify { map.remove(key) }
    override fun putAll(from: Map<out K, V>) = modify { map.putAll(from) }
    override fun clear() = modify { map.clear() }
}

inline fun <reified K : Any, reified V : Any> configMap(name: String): ReadOnlyProperty<Any?, ConfigMap<K, V>> {
    val config = CollectionConfig(
        name,
        null,
        object : TypeToken<MutableMap<K, V>>() {}.type,
        { mutableMapOf<K, V>() },
        { it.toMutableMap() }
    ) { replacement ->
        clear()
        putAll(replacement)
    }
    val wrapper = ConfigMap(config.data, config::save, config::reload)
    return ReadOnlyProperty { _, _ -> wrapper }
}

@PublishedApi
internal class CollectionConfig<T : Any>(
    name: String,
    directory: File?,
    private val type: Type,
    empty: () -> T,
    private val copy: (T) -> T,
    private val replace: T.(T) -> Unit
) {
    private var file = File(directory ?: profileConfigPath, name)
    val data = ConfigSystem.load(file, type, empty)

    init {
        if (directory == null) configProfiles.registerReload { targetDirectory ->
            val target = File(targetDirectory, name)
            val replacement = if (target.exists()) ConfigSystem.read<T>(target, type) else empty()
            val previousFile = file
            val previousData = copy(data)
            ConfigChange(
                apply = {
                    data.replace(replacement)
                    file = target
                    ConfigSystem.failedLoads.remove(target.absoluteFile.normalize())
                },
                rollback = {
                    data.replace(previousData)
                    file = previousFile
                }
            )
        }
    }

    fun save() {
        ConfigSystem.save(file, data)
    }

    fun reload() {
        data.replace(ConfigSystem.load(file, type) { copy(data) })
    }
}

interface TypeNamed

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class TypeName(val value: String)

inline fun <reified T> typeAdapter(discriminator: String = "type"): TypeAdapterFactory where T : Any, T : TypeNamed {
    if (!T::class.isSealed) {
        return object : TypeAdapterFactory {
            override fun <R> create(gson: Gson, type: TypeToken<R>): TypeAdapter<R>? = null
        }
    }

    val subtypesByName = T::class.sealedSubclasses.associate { subclass ->
        val typeName = subclass.java.getAnnotation(TypeName::class.java)?.value
            ?: error("seally subclass ${subclass.simpleName} gotta be annotated with @TypeName")
        typeName to subclass.java
    }

    return object : TypeAdapterFactory {
        override fun <R> create(gson: Gson, type: TypeToken<R>): TypeAdapter<R>? {
            if (type.rawType != T::class.java) return null

            return object : TypeAdapter<R>() {
                override fun write(out: JsonWriter, value: R) {
                    val json = gson.toJsonTree(value).asJsonObject
                    json.addProperty(discriminator, (value as TypeNamed).typeName)
                    Streams.write(json, out)
                }

                override fun read(reader: JsonReader): R {
                    val json = Streams.parse(reader).asJsonObject
                    val label = json.get(discriminator)?.asString
                        ?: error("no discriminator '$discriminator'")
                    val javaType = subtypesByName[label]
                        ?: error("unknow type label: $label")
                    @Suppress("UNCHECKED_CAST")
                    return gson.fromJson(json, javaType) as R
                }
            }.nullSafe()
        }
    }
}

inline fun <reified T> typedEntries(): List<Pair<String, () -> T>> where T : Any, T : TypeNamed {
    return T::class.sealedSubclasses
        .filter { !it.isAbstract }
        .map { kClass ->
            val name = kClass.findAnnotation<TypeName>()?.value ?: error("this should never happen")

            val instance = {
                runCatching {
                    kClass.createInstance()
                }.getOrNull() ?: error("no good. ensure all constructors have default params (x: Int = 0, etc)")
            }

            name to instance
        }
}

val TypeNamed.typeName: String
    get() = this::class.java.getAnnotation(TypeName::class.java)?.value
        ?: error("class ${this::class.simpleName} must be annotated with @TypeName")

inline fun <reified T : TypeNamed> routeNodeAdapter(subclasses: List<KClass<out T>>): TypeAdapterFactory {
    val subtypesByName = subclasses.associate { subclass ->
        val typeName = subclass.findAnnotation<TypeName>()?.value ?: error("No @TypeName")
        typeName to subclass.java
    }

    return object : TypeAdapterFactory {
        override fun <R> create(gson: Gson, type: TypeToken<R>): TypeAdapter<R>? {
            if (!T::class.java.isAssignableFrom(type.rawType)) return null

            val factory = this

            return object : TypeAdapter<R>() {
                override fun write(out: JsonWriter, value: R) {
                    if (value == null) error("stupid")
                    val delegate = gson.getDelegateAdapter(factory, TypeToken.get(value.javaClass))
                    val delegateJson = delegate.toJsonTree(value).asJsonObject
                    val json = JsonObject()
                    json.addProperty("type", (value as TypeNamed).typeName)
                    for (entry in delegateJson.entrySet()) {
                        json.add(entry.key, entry.value)
                    }
                    Streams.write(json, out)
                }

                override fun read(reader: JsonReader): R {
                    val json = Streams.parse(reader).asJsonObject
                    val label = json.get("type")?.asString
                    val javaType = subtypesByName[label] ?: error("unknow type: $label")
                    val delegate = gson.getDelegateAdapter(factory, TypeToken.get(javaType))
                    @Suppress("UNCHECKED_CAST")
                    return delegate.fromJsonTree(json) as R
                }
            }.nullSafe()
        }
    }
}

class Vec3Adapter :
    JsonSerializer<Vec3>,
    JsonDeserializer<Vec3> {

    override fun serialize(src: Vec3?, typeOfSrc: Type?, context: JsonSerializationContext?): JsonElement {
        if (src == null) return JsonNull.INSTANCE
        val obj = JsonObject()
        obj.addProperty("x", src.x)
        obj.addProperty("y", src.y)
        obj.addProperty("z", src.z)
        return obj
    }

    override fun deserialize(json: JsonElement?, typeOfT: Type?, context: JsonDeserializationContext?): Vec3? {
        if (json == null || json.isJsonNull) return null
        val obj = json.asJsonObject

        val x = obj.get("x")?.asDouble ?: 0.0 // todo figure whatever obf shit it had
        val y = obj.get("y")?.asDouble ?: 0.0
        val z = obj.get("z")?.asDouble ?: 0.0

        return Vec3(x, y, z)
    }
}

class BlockPosAdapter :
    JsonSerializer<BlockPos>,
    JsonDeserializer<BlockPos> {

    override fun serialize(src: BlockPos?, typeOfSrc: Type?, context: JsonSerializationContext?): JsonElement {
        if (src == null) return JsonNull.INSTANCE
        val obj = JsonObject()
        obj.addProperty("x", src.x)
        obj.addProperty("y", src.y)
        obj.addProperty("z", src.z)
        return obj
    }

    override fun deserialize(json: JsonElement?, typeOfT: Type?, context: JsonDeserializationContext?): BlockPos? {
        if (json == null || json.isJsonNull) return null
        val obj = json.asJsonObject

        val x = (obj.get("x") ?: obj.get("field_11175"))?.asInt ?: 0
        val y = (obj.get("y") ?: obj.get("field_11174"))?.asInt ?: 0
        val z = (obj.get("z") ?: obj.get("field_11173"))?.asInt ?: 0

        return BlockPos(x, y, z)
    }
}
