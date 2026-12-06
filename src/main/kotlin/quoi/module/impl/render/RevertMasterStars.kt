package quoi.module.impl.render

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.util.StringDecomposer
import quoi.api.skyblock.location.Location.inSkyblock
import quoi.module.Module

object RevertMasterStars : Module(
    name = "Revert Master Stars",
    desc = "Reverts Master Stars to the old red star display."
) {
    private val masterStarPattern = Regex("✪✪✪✪✪[➊-➎]")

    @JvmStatic
    fun modifyHoverName(component: Component): Component {
        if (!active || !inSkyblock) return component

        val text = StringDecomposer.getPlainText(component)
        val stars = masterStarPattern.find(text)?.range ?: return component
        val redStars = stars.first until (stars.first + (text[stars.last] - '➊' + 1))

        val result = Component.empty()
        val segment = StringBuilder()
        var segmentStyle = Style.EMPTY
        var index = 0

        fun appendSegment() {
            if (segment.isEmpty()) return
            result.append(Component.literal(segment.toString()).withStyle(segmentStyle))
            segment.clear()
        }

        StringDecomposer.iterateFormatted(component, Style.EMPTY) { _, style, codePoint ->
            val start = index
            index += Character.charCount(codePoint)
            if (start == stars.last) return@iterateFormatted true

            val outputStyle = if (start in redStars) style.withColor(ChatFormatting.RED) else style
            if (outputStyle != segmentStyle) {
                appendSegment()
                segmentStyle = outputStyle
            }
            segment.appendCodePoint(codePoint)
            true
        }
        appendSegment()

        return result
    }
}
