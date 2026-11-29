package quoi.api.pathfinding.util

import java.util.concurrent.ForkJoinPool

/**
 * Worker pool shared by all pathfinder searches
 */
object PathThreads {
    @Volatile
    private var pool: ForkJoinPool? = null

    /**
     * Returns a pool with [threads] workers, or null for single threaded
     */
    @Synchronized
    fun get(threads: Int): ForkJoinPool? {
        if (threads <= 1) return null
        pool?.let { if (it.parallelism == threads) return it }
        // old pool may still be in use, idle workers exit on their own
        return ForkJoinPool(threads).also { pool = it }
    }
}
