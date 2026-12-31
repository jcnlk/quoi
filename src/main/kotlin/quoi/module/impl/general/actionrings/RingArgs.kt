package quoi.module.impl.general.actionrings

object RingArgs {
    data class Arg(val key: String, val value: String)

    fun bool(value: String): Boolean? = when (value.lowercase()) {
        "", "true", "yes", "on", "1" -> true
        "false", "no", "off", "0" -> false
        else -> null
    }

    fun float(value: String, min: Float, max: Float): Float? =
        value.toFloatOrNull()?.takeIf { it.isFinite() && it in min..max }

    fun double(value: String): Double? = value.toDoubleOrNull()?.takeIf { it.isFinite() }

    fun int(value: String, min: Int, max: Int): Int? = value.toIntOrNull()?.takeIf { it in min..max }
}
