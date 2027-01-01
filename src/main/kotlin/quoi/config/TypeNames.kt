package quoi.config

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.TypeAdapter
import com.google.gson.TypeAdapterFactory
import com.google.gson.annotations.JsonAdapter
import com.google.gson.internal.Streams
import com.google.gson.reflect.TypeToken
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonWriter
import kotlin.reflect.KClass
import kotlin.reflect.full.createInstance
import kotlin.reflect.full.findAnnotation

/**
 * Gets stored under the [TypeName] of its class. The base type needs a [TypeNameAdapter] as its [JsonAdapter]
 */
interface TypeNamed

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class TypeName(val value: String)

val TypeNamed.typeName: String get() = this::class.typeName

private val KClass<*>.typeName: String
    get() = findAnnotation<TypeName>()?.value ?: error("$simpleName needs @TypeName")

/**
 * Stores the [TypeName] of a [TypeNamed] so the same class is loaded again. Use [SealedTypeAdapter] for sealed types
 */
abstract class TypeNameAdapter(private val subclasses: (base: KClass<*>) -> List<KClass<*>>) : TypeAdapterFactory {

    override fun <R> create(gson: Gson, type: TypeToken<R>): TypeAdapter<R> {
        val classes = subclasses(type.rawType.kotlin).associate { it.typeName to it.java }

        return object : TypeAdapter<R>() {
            override fun write(out: JsonWriter, value: R) {
                val name = (value as TypeNamed).typeName
                val fields = gson.toJsonTree(value).asJsonObject
                check(!fields.has(KEY)) { "'$name' stores a field as '$KEY', give it another @SerializedName" }
                val json = JsonObject()
                json.addProperty(KEY, name)
                fields.asMap().forEach(json::add)
                Streams.write(json, out)
            }

            override fun read(reader: JsonReader): R {
                val json = Streams.parse(reader).asJsonObject
                val name = json.get(KEY)?.asString ?: error("'$KEY' is missing")
                @Suppress("UNCHECKED_CAST")
                return gson.fromJson(json, classes[name] ?: error("Unknown type '$name'")) as R
            }
        }
    }

    private companion object {
        const val KEY = "type"
    }
}

class SealedTypeAdapter : TypeNameAdapter({ it.sealedSubclasses })

/**
 * Name and factory of every class
 */
fun <T : TypeNamed> typedEntries(classes: List<KClass<out T>>): List<Pair<String, () -> T>> = classes.map { kClass ->
    kClass.typeName to {
        runCatching { kClass.createInstance() }
            .getOrElse { error("${kClass.simpleName} needs a default for every constructor parameter") }
    }
}

inline fun <reified T : TypeNamed> typedEntries() = typedEntries(T::class.sealedSubclasses.filter { !it.isAbstract })
