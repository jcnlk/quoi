package quoi.api.pathfinding

data class PathConfig(
    val yawStep: Float,
    val pitchStep: Float,
    val hWeight: Double,
    val threads: Int,
    val timeout: Long,
    val feedback: Boolean
)
