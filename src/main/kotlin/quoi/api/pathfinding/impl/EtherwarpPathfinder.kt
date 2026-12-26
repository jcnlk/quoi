package quoi.api.pathfinding.impl

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap
import it.unimi.dsi.fastutil.longs.LongOpenHashSet
import net.minecraft.core.BlockPos
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.block.*
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.SlabType
import net.minecraft.world.phys.Vec3
import quoi.api.pathfinding.PathConfig
import quoi.api.pathfinding.TeleportPathNode
import quoi.api.pathfinding.util.EtherwarpRaycaster
import quoi.api.pathfinding.util.EtherwarpRaycaster.NO_HIT
import quoi.api.pathfinding.util.PathThreads
import quoi.api.pathfinding.util.Raycasts
import quoi.api.pathfinding.util.generateRaycasts
import quoi.api.skyblock.dungeon.odonscanning.ScanUtils
import quoi.utils.ChatUtils.modMessage
import quoi.utils.getDirection
import quoi.utils.getLook
import quoi.utils.level
import quoi.utils.skyblock.item.TeleportUtils
import java.util.Locale
import java.util.PriorityQueue
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * A* pathfinder using etherwarp ability
 *
 * Neighbours come from a fan of raycasts plus one ray aimed at the goal. Rays are cast on [PathThreads],
 * the search itself runs on one thread.
 */
object EtherwarpPathfinder {

    // same float the executor adds
    private val EYE_HEIGHT = 1.27f.toDouble()

    // path with search stats for chat feedback
    private class SearchResult(
        val path: List<TeleportPathNode>?,
        val rawTeleports: Int,
        val expanded: Int,
        val raysCast: Long,
        val timedOut: Boolean,
    )

    /**
     * Finds a path of teleports from [from] to [to]
     * @param offset if true, offsets the teleport y position by 0.05
     * @param withLast if true, includes the goal node in the path
     */
    fun findPath(
        from: Vec3,
        to: BlockPos,
        config: PathConfig = PathConfig(),
        dist: Double = 61.0,
        offset: Boolean = true,
        withLast: Boolean = false
    ): List<TeleportPathNode>? {
        val start = System.nanoTime()
        val result = searchVia(level, from, to, emptyList(), config, dist, offset, withLast)
        if (config.feedback) report(result, System.nanoTime() - start, config, rooms = null)
        return result.path
    }

    /**
     * Same as [findPath], but optimised for dungeons.
     * Navigates room by room using [DungeonMapPathfinder]
     */
    fun findDungeonPath(
        from: Vec3,
        to: BlockPos,
        config: PathConfig = PathConfig(),
        dist: Double = 61.0,
        offset: Boolean = true
    ): List<TeleportPathNode>? {
        val world = level
        if (!TeleportUtils.isValidEtherwarpBlock(world, to)) {
            if (config.feedback) modMessage("&cNo path &8| &7the target block can't be landed on")
            return null
        }

        val startTime = System.nanoTime()
        val startRoom = ScanUtils.getRoomFromPos(from.x, from.z)
        val goalRoom = ScanUtils.getRoomFromPos(to.x, to.z)

        if (startRoom == null || goalRoom == null || startRoom == goalRoom) {
            return findPath(from, to, config, dist, offset)
        }

        val roomPath = DungeonMapPathfinder.findPath(startRoom, goalRoom) ?: run {
            if (config.feedback) modMessage(
                "&cNo path &8| &7no door route from &f${startRoom.name} &7to &f${goalRoom.name}"
            )
            return null
        }
        // start - door 1, door 1 - door 2 .. door N - goal
        val waypoints = roomPath.mapIndexedNotNull { i, step ->
            val door = step.door ?: return@mapIndexedNotNull null
            val target = BlockPos(door.pos.x, 68, door.pos.z)
            val nextRoom = roomPath[i + 1].room
            Waypoint(target) { pos ->
                pos.distSqr(target) <= 9.0 ||
                    (abs(pos.y - target.y) <= 3 && ScanUtils.getRoomFromPos(pos.x, pos.z) === nextRoom)
            }
        }

        val result = searchVia(world, from, to, waypoints, config, dist, offset)
        if (config.feedback) report(result, System.nanoTime() - startTime, config, rooms = roomPath.size)
        return result.path
    }

    private fun report(result: SearchResult, nanos: Long, config: PathConfig, rooms: Int?) {
        val time = formatMillis(nanos)
        val stats = buildString {
            if (rooms != null) append("$rooms rooms, ")
            append("${result.expanded} nodes, ${formatCount(result.raysCast)} rays")
        }
        val path = result.path
        modMessage(
            when {
                path != null ->
                    "&aPath found &8| &f${path.size} TP &7(${result.rawTeleports} raw) &8| &7calc &f$time &8| &7$stats"
                result.timedOut -> "&cNo path &8| &7timed out after &f$time &7(limit ${config.timeout} ms) &8| &7$stats"
                result.expanded == 0 -> "&cNo path &8| &7the target block can't be landed on"
                else -> "&cNo path &8| &7nothing left to search after &f$time &8| &7$stats"
            }
        )
    }

    /**
     * Formats [nanos] as ms, with one decimal below 10 ms
     */
    fun formatMillis(nanos: Long): String {
        val ms = nanos / 1_000_000.0
        return if (ms < 10) "%.1f ms".format(Locale.ROOT, ms) else "${ms.roundToLong()} ms"
    }

    private fun formatCount(n: Long): String = if (n >=
        10_000
    ) "%.1fk".format(Locale.ROOT, n / 1000.0) else n.toString()

    /**
     * Intermediate stop of [searchVia]
     * @param reached ends the segment early for landing spots other than [target]
     */
    private class Waypoint(val target: BlockPos, val reached: ((BlockPos) -> Boolean)? = null)

    /**
     * Searches from [from] through each of [waypoints] to [to]
     * The joined path is shortened as a whole, so teleports can skip waypoints.
     */
    private fun searchVia(
        world: BlockGetter,
        from: Vec3,
        to: BlockPos,
        waypoints: List<Waypoint>,
        config: PathConfig,
        dist: Double = 61.0,
        offset: Boolean = true,
        withLast: Boolean = false,
    ): SearchResult {
        if (!TeleportUtils.isValidEtherwarpBlock(world, to)) return SearchResult(null, 0, 0, 0, false)
        var expanded = 0
        var rays = 0L
        val raw = mutableListOf(startNode(from))
        for (stop in waypoints + Waypoint(to)) {
            val search = Search(world, config, dist, offset, stop.target, to, stop.reached)
            val part = search.run(raw.last(), System.currentTimeMillis() + config.timeout)
            expanded += search.expanded
            rays += search.raysCast
            if (part == null) return SearchResult(null, 0, expanded, rays, search.timedOut)
            raw.addAll(part.subList(1, part.size))
        }
        val path = Search(world, config, dist, offset, to, to, null).shorten(raw, withLast)
        return SearchResult(path, raw.size - 1, expanded, rays, false)
    }

    private fun startNode(from: Vec3) = RawNode(BlockPos.containing(from).asLong(), from.x, from.y, from.z, 0f, 0f)

    /**
     * Landing spot and the rotation used to reach it
     */
    private class RawNode(val pos: Long, val x: Double, val y: Double, val z: Double, val yaw: Float, val pitch: Float)

    private class Node(
        val pos: Long,
        val x: Double,
        val y: Double,
        val z: Double,
        val g: Int,
        val h: Double,
        val f: Double,
        val parent: Node?,
        val yaw: Float,
        val pitch: Float,
        // see BAND_PROGRESS
        val band: Int = 0,
    )

    /**
     * Rays are cast in bands by how much they point at the goal. Sideways and backward bands are only cast once
     * the search needs them. Values are the max progress a band can make, as a fraction of the range.
     */
    private val BAND_PROGRESS = doubleArrayOf(1.0, 0.53, 0.03)
    private val BAND_MIN_DOT = doubleArrayOf(0.5, 0.0, -1.1)

    // below this a node isn't worth splitting across threads
    private const val PARALLEL_THRESHOLD_NANOS = 150_000.0

    private val nodeOrder = Comparator<Node> { a, b ->
        val c = a.f.compareTo(b.f)
        if (c != 0) c else a.h.compareTo(b.h)
    }

    private class Search(
        val world: BlockGetter,
        val config: PathConfig,
        val dist: Double,
        val offset: Boolean,
        // block to head for and aim at
        val target: BlockPos,
        // only blacklisted block that can be landed on
        val finalGoal: BlockPos,
        // ends the search early, see Waypoint
        val reached: ((BlockPos) -> Boolean)?,
    ) {
        val raycasts = getRaycasts(dist, config.pitchStep, config.yawStep)
        val targetLong = target.asLong()
        val targetValid = TeleportUtils.isValidEtherwarpBlock(world, target)
        val goalX = target.x + 0.5
        val goalY = target.y.toDouble()
        val goalZ = target.z + 0.5

        var expanded = 0
        var raysCast = 0L
        var timedOut = false

        private val landing = Long2ByteOpenHashMap()
        private val pool = PathThreads.get(config.threads.coerceAtLeast(1))

        // calling thread only
        private val mut = BlockPos.MutableBlockPos()

        fun isGoal(pos: Long): Boolean {
            if (pos == targetLong) return true
            return reached?.invoke(BlockPos.of(pos)) ?: false
        }

        fun heuristic(x: Double, y: Double, z: Double): Double {
            val dx = goalX - x
            val dy = goalY - y
            val dz = goalZ - z
            return sqrt(dx * dx + dy * dy + dz * dz) / dist
        }

        fun run(start: RawNode, deadline: Long): List<RawNode>? {
            val open = PriorityQueue(nodeOrder)
            val best = Long2IntOpenHashMap().apply { defaultReturnValue(Int.MAX_VALUE) }
            val closed = LongOpenHashSet()

            val h0 = heuristic(start.x, start.y, start.z)
            open.add(
                Node(start.pos, start.x, start.y, start.z, 0, h0, h0 * config.hWeight, null, start.yaw, start.pitch)
            )
            best[start.pos] = 0

            val pool = pool
            val workers = pool?.parallelism ?: 1
            val completion = pool?.let { ExecutorCompletionService<Part>(it) }
            val finished = ArrayDeque<Part>()
            var inFlight = 0

            fun submit(job: Job, chunk: Int) {
                val task = Callable { castChunk(job, chunk) }
                if (completion == null) finished.add(task.call()) else completion.submit(task)
                inFlight++
            }

            while (true) {
                val now = System.currentTimeMillis()
                if (now > deadline) {
                    timedOut = true
                    return null
                }

                // keep workers busy, split expensive nodes into chunks
                while (inFlight < workers && open.isNotEmpty()) {
                    val node = open.poll()
                    if (node.band == 0) {
                        if (node.g > best[node.pos] || !closed.add(node.pos)) continue
                        if (isGoal(node.pos)) return reconstruct(node)
                        expanded++
                    }
                    val next = node.band + 1
                    if (next < BAND_PROGRESS.size) {
                        val f = node.g + 1 + (node.h - BAND_PROGRESS[next]) * config.hWeight
                        open.add(
                            Node(
                                node.pos, node.x, node.y, node.z, node.g, node.h, f, node.parent, node.yaw, node.pitch,
                                next
                            )
                        )
                    }
                    val rays = selectRays(node)
                    raysCast += rays.size
                    val split = workers > 1 && rays.size * nanosPerRay > PARALLEL_THRESHOLD_NANOS
                    val job = Job(node, rays, if (split) workers else 1)
                    for (c in 0 until job.chunks) submit(job, c)
                }
                if (inFlight == 0) return null

                val part = if (completion == null) finished.removeFirst() else {
                    completion.poll(deadline - now + 1, TimeUnit.MILLISECONDS)?.get() ?: continue
                }
                inFlight--
                nanosPerRay = if (nanosPerRay == 0.0) part.nanosPerRay else nanosPerRay * 0.9 + part.nanosPerRay * 0.1

                val job = part.job
                job.parts[part.chunk] = part.hits
                if (--job.remaining > 0) continue

                val current = job.node
                val g = current.g + 1
                val seen = LongOpenHashSet()
                for (hits in job.parts) {
                    for (k in 0 until hits!!.count) {
                        val pos = hits.hits[k]
                        if (pos == current.pos || !seen.add(pos) || closed.contains(pos) || best[pos] <= g) continue
                        if (!canLand(pos)) continue
                        best[pos] = g
                        val p = BlockPos.of(pos)
                        val x = p.x + 0.5
                        val y = landingY(p)
                        val z = p.z + 0.5
                        val h = heuristic(x, y, z)
                        open.add(
                            Node(pos, x, y, z, g, h, g + h * config.hWeight, current, hits.yaws[k], hits.pitches[k])
                        )
                    }
                }
            }
        }

        private fun reconstruct(node: Node): List<RawNode> {
            val path = ArrayList<RawNode>()
            var current: Node? = node
            while (current != null) {
                path.add(RawNode(current.pos, current.x, current.y, current.z, current.yaw, current.pitch))
                current = current.parent
            }
            path.reverse()
            return path
        }

        /**
         * Hits of one chunk in ray order, with their rotations
         */
        private class Hits(capacity: Int) {
            val hits = LongArray(capacity)
            val yaws = FloatArray(capacity)
            val pitches = FloatArray(capacity)
            var count = 0

            fun add(pos: Long, yaw: Float, pitch: Float) {
                hits[count] = pos
                yaws[count] = yaw
                pitches[count] = pitch
                count++
            }
        }

        /**
         * Node being expanded, possibly split into chunks
         */
        private class Job(val node: Node, val rays: IntArray, val chunks: Int) {
            val parts = arrayOfNulls<Hits>(chunks)
            var remaining = chunks
        }

        private class Part(val job: Job, val chunk: Int, val hits: Hits, val nanosPerRay: Double)

        // average ns per ray
        private var nanosPerRay = 0.0

        /**
         * Casts one chunk of rays. Thread safe, only reads the world
         */
        private fun castChunk(job: Job, chunk: Int): Part {
            val started = System.nanoTime()
            val node = job.node
            val eyeX = node.x
            val eyeY = node.y + EYE_HEIGHT
            val eyeZ = node.z
            val rays = job.rays
            val from = rays.size * chunk / job.chunks
            val to = rays.size * (chunk + 1) / job.chunks
            val mut = BlockPos.MutableBlockPos()
            val hits = Hits(to - from + 1)

            // aimed ray first so its rotation wins over fan rays hitting the same block
            if (chunk == 0 && node.band == 0 && targetValid) {
                aim(eyeX, eyeY, eyeZ, target, mut)?.let { (yaw, pitch) -> hits.add(targetLong, yaw, pitch) }
            }
            castRange(rays, from, to, eyeX, eyeY, eyeZ, mut, hits)
            return Part(job, chunk, hits, (System.nanoTime() - started).toDouble() / (to - from).coerceAtLeast(1))
        }

        private fun castRange(
            rays: IntArray,
            from: Int,
            to: Int,
            eyeX: Double,
            eyeY: Double,
            eyeZ: Double,
            mut: BlockPos.MutableBlockPos,
            out: Hits,
        ) {
            val dx = raycasts.dx
            val dy = raycasts.dy
            val dz = raycasts.dz
            for (k in from until to) {
                val i = rays[k]
                val scale = raycasts.scale
                val lookX = dx[i] / scale
                val lookY = dy[i] / scale
                val lookZ = dz[i] / scale
                val reach = EtherwarpRaycaster.reach(eyeX, eyeY, eyeZ, lookX, lookY, lookZ, dist)
                val hit = EtherwarpRaycaster.cast(
                    world,
                    eyeX,
                    eyeY,
                    eyeZ,
                    eyeX + lookX * reach,
                    eyeY + lookY * reach,
                    eyeZ + lookZ * reach,
                    mut
                )
                if (hit != NO_HIT) out.add(hit, raycasts.yaws[i], raycasts.pitches[i])
            }
        }

        /**
         * Rays of the node's band: all forward, 1/2 sideways, 1/4 backward, none towards the parent
         */
        private fun selectRays(current: Node): IntArray {
            var dirX = goalX - current.x
            var dirY = goalY - current.y
            var dirZ = goalZ - current.z
            val d = sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ)
            if (d > 0) {
                dirX /= d
                dirY /= d
                dirZ /= d
            }

            var pDirX = 0.0
            var pDirY = 0.0
            var pDirZ = 0.0
            val parent = current.parent
            if (parent != null) {
                pDirX = parent.x - current.x
                pDirY = parent.y - current.y
                pDirZ = parent.z - current.z
                val pd = sqrt(pDirX * pDirX + pDirY * pDirY + pDirZ * pDirZ)
                if (pd > 0) {
                    pDirX /= pd
                    pDirY /= pd
                    pDirZ /= pd
                }
            }

            val minDot = BAND_MIN_DOT[current.band]
            val maxDot = if (current.band == 0) 2.0 else BAND_MIN_DOT[current.band - 1]
            val scale = raycasts.scale
            val selected = IntArray(raycasts.dx.size)
            var count = 0
            for (i in raycasts.dx.indices) {
                val dx = raycasts.dx[i] / scale
                val dy = raycasts.dy[i] / scale
                val dz = raycasts.dz[i] / scale
                val gDot = dx * dirX + dy * dirY + dz * dirZ
                if (gDot <= minDot || gDot > maxDot) continue
                if (gDot <= 0.5) {
                    if (gDot > 0.0 && i % 2 != 0) continue
                    if (gDot <= 0.0 && i % 4 != 0) continue
                }
                if (parent != null && dx * pDirX + dy * pDirY + dz * pDirZ > 0.65) continue
                selected[count++] = i
            }
            return selected.copyOf(count)
        }

        /**
         * Whether [pos] can be landed on, cached per search
         */
        fun canLand(pos: Long): Boolean {
            val cached = landing.get(pos)
            if (cached != 0.toByte()) return cached == 1.toByte()
            val p = BlockPos.of(pos)
            val ok =
                TeleportUtils.isValidEtherwarpBlock(world, p) && (p == finalGoal || !world.getBlockState(p).blackListed)
            landing.put(pos, if (ok) 1 else 2)
            return ok
        }

        fun landingY(pos: BlockPos): Double = TeleportUtils.getEtherwarpLandingY(pos, world) + if (offset) 0.05 else 0.0

        /**
         * Finds a rotation that hits [block], checked with the exact yaw and pitch the executor uses
         */
        fun aim(
            eyeX: Double,
            eyeY: Double,
            eyeZ: Double,
            block: BlockPos,
            mut: BlockPos.MutableBlockPos = this.mut,
        ): Pair<Float, Float>? {
            val cx = block.x + 0.5
            val cy = block.y + 0.5
            val cz = block.z + 0.5
            val rx = cx - eyeX
            val ry = cy - eyeY
            val rz = cz - eyeZ
            // whole blocks can reach up to 2.6 further, plus half a block diagonal
            if (rx * rx + ry * ry + rz * rz > (dist + 4) * (dist + 4)) return null
            val blockLong = block.asLong()
            val eye = Vec3(eyeX, eyeY, eyeZ)

            for (face in FACES) {
                // only faces towards the eye are visible
                val facing = (eyeX - cx) * face[0] + (eyeY - cy) * face[1] + (eyeZ - cz) * face[2]
                if (facing <= 0.5) continue
                for (p in FACE_POINTS) {
                    // offsets along the face's axes
                    val (u, v) = p
                    val px = cx + face[0] * 0.5 + if (face[0] == 0) u else 0.0
                    val py = cy + face[1] * 0.5 + if (face[1] == 0) (if (face[0] == 0) v else u) else 0.0
                    val pz = cz + face[2] * 0.5 + if (face[2] == 0) v else 0.0
                    val dir = getDirection(eye, Vec3(px, py, pz))
                    val look = getLook(dir.yaw, dir.pitch)
                    val reach = EtherwarpRaycaster.reach(eyeX, eyeY, eyeZ, look.x, look.y, look.z, dist)
                    val hit = EtherwarpRaycaster.cast(
                        world,
                        eyeX,
                        eyeY,
                        eyeZ,
                        eyeX + look.x * reach,
                        eyeY + look.y * reach,
                        eyeZ + look.z * reach,
                        mut
                    )
                    if (hit == blockLong) return dir.yaw to dir.pitch
                }
            }
            return null
        }

        /**
         * Shortens [raw] (start included) to the fewest teleports, one node per teleport
         */
        fun shorten(raw: List<RawNode>, withLast: Boolean): List<TeleportPathNode> {
            val n = raw.size
            if (n < 2) return emptyList()
            // hops[i] = fewest teleports from raw[i] to the end
            val hops = IntArray(n) { Int.MAX_VALUE }
            val next = IntArray(n)
            val yaws = FloatArray(n)
            val pitches = FloatArray(n)
            hops[n - 1] = 0
            for (i in n - 2 downTo 0) {
                val from = raw[i]
                val eyeY = from.y + EYE_HEIGHT
                hops[i] = hops[i + 1] + 1
                next[i] = i + 1
                yaws[i] = raw[i + 1].yaw
                pitches[i] = raw[i + 1].pitch
                for (j in n - 1 downTo i + 2) {
                    if (hops[j] + 1 >= hops[i]) continue
                    val aim = aim(from.x, eyeY, from.z, BlockPos.of(raw[j].pos)) ?: continue
                    hops[i] = hops[j] + 1
                    next[i] = j
                    yaws[i] = aim.first
                    pitches[i] = aim.second
                }
            }

            val result = ArrayList<TeleportPathNode>(hops[0] + 1)
            var i = 0
            var parent: TeleportPathNode? = null
            while (i < n - 1) {
                val node = raw[i]
                parent = TeleportPathNode(
                    node.x, node.y, node.z, BlockPos.of(node.pos), result.size.toDouble(), hops[i].toDouble(),
                    parent, yaws[i], pitches[i]
                )
                result.add(parent)
                i = next[i]
            }
            if (withLast) {
                val last = raw.last()
                result.add(
                    TeleportPathNode(
                        last.x, last.y, last.z, BlockPos.of(last.pos), result.size.toDouble(), 0.0, parent,
                        last.yaw, last.pitch
                    )
                )
            }
            return result
        }
    }

    // face normals and 3x3 sample points per face
    private val FACES = arrayOf(
        intArrayOf(0, 1, 0),
        intArrayOf(1, 0, 0),
        intArrayOf(-1, 0, 0),
        intArrayOf(0, 0, 1),
        intArrayOf(0, 0, -1),
        intArrayOf(0, -1, 0),
    )
    private val FACE_POINTS = arrayOf(
        doubleArrayOf(0.0, 0.0),
        doubleArrayOf(-0.35, -0.35), doubleArrayOf(0.35, -0.35), doubleArrayOf(-0.35, 0.35), doubleArrayOf(0.35, 0.35),
        doubleArrayOf(0.0, -0.35), doubleArrayOf(0.0, 0.35), doubleArrayOf(-0.35, 0.0), doubleArrayOf(0.35, 0.0),
    )

    private var lastDist = -1.0
    private var lastPitchStep = -1.0f
    private var lastYawStep = -1.0f
    private var cachedRaycasts: Raycasts? = null

    @Synchronized
    private fun getRaycasts(dist: Double, pitchStep: Float, yawStep: Float): Raycasts {
        if (dist == lastDist && pitchStep == lastPitchStep && yawStep == lastYawStep) {
            cachedRaycasts?.let { return it }
        }
        val raycasts = generateRaycasts(pitchStep, yawStep, dist)
        lastDist = dist
        lastPitchStep = pitchStep
        lastYawStep = yawStep
        cachedRaycasts = raycasts
        return raycasts
    }

    inline val BlockState?.blackListed: Boolean
        get() {
            if (this == null) return true
            val isBottomSlab =
                block is SlabBlock && hasProperty(SlabBlock.TYPE) && getValue(SlabBlock.TYPE) == SlabType.BOTTOM

            return isBottomSlab ||
                block is CarpetBlock ||
                block is WallBlock ||
                block is FenceBlock ||
                block is FenceGateBlock ||
                block is HopperBlock ||
                block is CauldronBlock ||
                block is BannerBlock
        }
}
