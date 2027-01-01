package quoi.api.abobaui.operations

// functions that are run every frame
fun interface Operation {
    fun run(): Boolean
}

/**
 * An element that can pause its own operations and those of its children
 */
interface OperationHost {
    val runsOperations: Boolean
}
