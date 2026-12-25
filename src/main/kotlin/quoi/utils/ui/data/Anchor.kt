package quoi.utils.ui.data

@Suppress("unused")
enum class Anchor(val x: Float, val y: Float) {
    TopLeft(0f, 0f),
    TopCentre(0.5f, 0f),
    TopRight(1f, 0f),
    CentreLeft(0f, 0.5f),
    Centre(0.5f, 0.5f),
    CentreRight(1f, 0.5f),
    BottomLeft(0f, 1f),
    BottomCentre(0.5f, 1f),
    BottomRight(1f, 1f);

    companion object {
        fun of(x: Float, y: Float): Anchor = entries.first { it.x == x && it.y == y }
    }
}
