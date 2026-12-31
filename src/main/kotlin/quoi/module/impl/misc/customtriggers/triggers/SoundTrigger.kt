package quoi.module.impl.misc.customtriggers.triggers

import quoi.api.abobaui.constraints.impl.size.Copying
import quoi.api.abobaui.dsl.*
import quoi.api.abobaui.elements.ElementScope
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.TriggerContext
import quoi.module.impl.misc.customtriggers.optionalSliderField
import quoi.module.impl.misc.customtriggers.settingRow
import quoi.module.impl.misc.customtriggers.textField
import kotlin.math.abs

@TypeName("sound_played")
class SoundTrigger(var soundName: String = "", var volume: Float? = null, var pitch: Float? = null) : Trigger {
    override val eventKind get() = TriggerContext.Kind.SOUND

    override fun validationError(): String? = when {
        net.minecraft.resources.Identifier.tryParse(soundName)?.path.isNullOrEmpty() -> "Enter a valid sound ID."
        volume?.let { !it.isFinite() || it < 0f } == true -> "Volume must be non-negative."
        pitch?.let { !it.isFinite() || it < 0f } == true -> "Pitch must be non-negative."
        else -> null
    }

    override fun matches(ctx: TriggerContext): Boolean {
        if (ctx !is TriggerContext.Sound) return false

        if (ctx.name != net.minecraft.resources.Identifier.tryParse(soundName)?.toString()) return false
        if (!volume.matches(ctx.volume) || !pitch.matches(ctx.pitch)) return false

        return true
    }

    // packets send values like 1.4983 for a typed 1.5
    private fun Float?.matches(actual: Float) = this == null || abs(actual - this) < TOLERANCE

    override fun displayString() = buildString {
        append("Sound \"$soundName\"")

        val params = listOfNotNull(
            volume?.let { "volume = $it" },
            pitch?.let { "pitch = $it" }
        )

        if (params.isNotEmpty()) {
            append("(${params.joinToString(", ")})")
        }

        append(" played")
    }

    override fun ElementScope<*>.draw() = column(size(w = Copying), gap = 8.px) {
        textField("Sound ID", soundName) { soundName = it }
        settingRow(
            { optionalSliderField("Volume", ::volume, 10f) },
            { optionalSliderField("Pitch", ::pitch, 2f) }
        )
    }

    private companion object {
        const val TOLERANCE = 0.005f
    }
}
