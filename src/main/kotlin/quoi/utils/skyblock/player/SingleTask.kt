package quoi.utils.skyblock.player

import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Runs one task at a time step by step, like walking or turning. A new task cancels the previous one
 */
internal class SingleTask<T> {
    private class Task<T>(val step: (T) -> Boolean, val continuation: CancellableContinuation<Unit>)

    private var current: Task<T>? = null

    val active: Boolean get() = current != null

    /**
     * Repeats [step] until it returns `true`
     */
    suspend fun run(step: (T) -> Boolean) = suspendCancellableCoroutine { continuation ->
        val task = Task(step, continuation)
        val replaced = current
        current = task
        continuation.invokeOnCancellation { if (current === task) current = null }
        replaced?.continuation?.cancel()
    }

    /**
     * Runs the next step. If that ends the task, one started right after it still runs in this step
     */
    fun step(value: T) {
        repeat(MAX_TASKS_PER_STEP) {
            val task = current ?: return

            // a failing step ends the task instead of failing every time
            @Suppress("TooGenericExceptionCaught")
            val result = try {
                if (!task.step(value)) return
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
            current = null
            task.continuation.resumeWith(result)
        }
    }

    fun cancel() {
        current?.continuation?.cancel()
    }

    private companion object {
        const val MAX_TASKS_PER_STEP = 10
    }
}
