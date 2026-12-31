package quoi.utils.ui.hud

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import quoi.module.settings.Saving
import quoi.module.settings.Setting
import quoi.utils.enumValueOfOrNull
import quoi.utils.ui.data.Anchor

class PlacementSetting :
    Setting<HudPlacement>("placement"),
    Saving {
    override val default: HudPlacement = HudPlacement.DEFAULT

    override var value: HudPlacement = default
        set(value) {
            field = value
            legacy = null
            changed()
        }

    // set until the HUD can be measured
    internal var legacy: LegacyPlacement? = null

    override fun write(): JsonElement = JsonObject().apply {
        legacy?.let {
            addProperty("percentX", it.percentX)
            addProperty("percentY", it.percentY)
            addProperty("pivot", it.pivot.name)
            return@apply
        }
        addProperty("anchor", value.anchor.name)
        addProperty("x", value.x)
        addProperty("y", value.y)
    }

    override fun read(element: JsonElement) {
        val json = element as? JsonObject ?: return
        val percentX = json.float("percentX")
        val percentY = json.float("percentY")
        if (percentX != null && percentY != null) {
            legacy = LegacyPlacement(percentX, percentY, json.anchor("pivot") ?: Anchor.TopLeft)
            return
        }
        value = HudPlacement(
            json.anchor("anchor") ?: return,
            json.float("x") ?: return,
            json.float("y") ?: return
        )
    }
}

/**
 * Percent of the window, used up to 1.7.0. Converting it needs the size of the HUD
 */
internal data class LegacyPlacement(val percentX: Float, val percentY: Float, val pivot: Anchor) {
    // the pivot ignored the scale of the HUD
    fun left(canvasWidth: Float, unscaledWidth: Float) = percentX / 100f * canvasWidth - unscaledWidth * pivot.x

    fun top(canvasHeight: Float, unscaledHeight: Float) = percentY / 100f * canvasHeight - unscaledHeight * pivot.y

    companion object {
        const val ANCHOR_KEY = "Anchor"

        fun isLegacy(json: JsonObject) = json.has("x") && json.has("y") && !json.has("placement")

        fun read(json: JsonObject): LegacyPlacement? {
            val pivot = json[ANCHOR_KEY]?.takeIf { it.isJsonPrimitive }?.asString?.replace(" ", "")
            return LegacyPlacement(
                json.float("x") ?: return null,
                json.float("y") ?: return null,
                pivot?.let { enumValueOfOrNull<Anchor>(it) } ?: Anchor.TopLeft
            )
        }
    }
}

private fun JsonObject.float(key: String): Float? =
    get(key)?.takeIf { it.isJsonPrimitive }?.asString?.toFloatOrNull()?.takeIf { it.isFinite() }

private fun JsonObject.anchor(key: String): Anchor? =
    get(key)?.takeIf { it.isJsonPrimitive }?.asString?.let { enumValueOfOrNull<Anchor>(it) }
