package quoi.config

import com.google.gson.TypeAdapter
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.JsonWriter
import com.mojang.blaze3d.platform.InputConstants

class KeyCodeAdapter : TypeAdapter<InputConstants.Key>() {
    override fun write(out: JsonWriter, key: InputConstants.Key) {
        out.value(key.name)
    }

    override fun read(reader: JsonReader): InputConstants.Key {
        if (reader.peek() == JsonToken.STRING) return InputConstants.getKey(reader.nextString())
        reader.skipValue()
        return InputConstants.UNKNOWN
    }
}
