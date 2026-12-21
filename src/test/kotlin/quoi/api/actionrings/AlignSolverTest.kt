package quoi.api.actionrings

import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.util.Mth
import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.Vec3
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import quoi.api.actionrings.align.AlignPlanner
import quoi.api.actionrings.align.AlignSolver
import quoi.api.actionrings.align.AlignSolver.Body
import quoi.api.actionrings.align.AlignSolver.Grid
import quoi.api.actionrings.align.AlignSolver.Key
import quoi.api.actionrings.align.AlignSolver.Model
import quoi.api.actionrings.align.AlignSolver.Push
import java.lang.reflect.Method
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

class AlignSolverTest {
    companion object {
        private lateinit var inputVector: Method

        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
            inputVector = Entity::class.java.getDeclaredMethod(
                "getInputVector",
                Vec3::class.java,
                Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType
            ).apply { isAccessible = true }
        }

        // held key strength after LocalPlayer.modifyInput, see AlignController.keyImpulse
        private const val IMPULSE = 0.98f

        fun model(speed: Float, blockFriction: Float = 0.6f, speedFactor: Float = 1f): Model {
            val frictionSpeed = if (blockFriction.toDouble() >
                0.6
            ) speed * (0.21600002f / (blockFriction * blockFriction * blockFriction)) else speed
            return Model(
                IMPULSE.toDouble() * frictionSpeed.toDouble(),
                speedFactor.toDouble(),
                (blockFriction * 0.91f).toDouble()
            )
        }

        fun gridStep(sensitivity: Double): Float {
            val f = sensitivity * 0.6 + 0.2
            return (f * f * f * 8.0 * 0.15).toFloat()
        }
    }

    /**
     * Uses the game's own Entity.getInputVector for the push
     */
    private fun vanillaTick(body: Body, push: Push?, speed: Float, blockFriction: Float, speedFactor: Float) {
        var vx = body.vx
        var vz = body.vz
        if (vx * vx + vz * vz < 9.0E-6) {
            vx = 0.0
            vz = 0.0
        }
        if (push != null) {
            val (xxa, zza) = when (push.key) {
                Key.FORWARD -> 0f to IMPULSE
                Key.BACKWARD -> 0f to -IMPULSE
                Key.LEFT -> IMPULSE to 0f
                Key.RIGHT -> -IMPULSE to 0f
            }
            val frictionSpeed = if (blockFriction.toDouble() >
                0.6
            ) speed * (0.21600002f / (blockFriction * blockFriction * blockFriction)) else speed
            val add = inputVector.invoke(
                null,
                Vec3(xxa.toDouble(), 0.0, zza.toDouble()),
                frictionSpeed,
                push.yaw
            ) as Vec3
            vx += add.x
            vz += add.z
        }
        body.x += vx
        body.z += vz
        val drag = blockFriction * 0.91f
        body.vx = vx * speedFactor.toDouble() * drag.toDouble()
        body.vz = vz * speedFactor.toDouble() * drag.toDouble()
    }

    @Test
    fun `body tick matches vanilla movement bit for bit`() {
        val random = Random(1)
        repeat(2000) {
            val speed = listOf(0.1f, 0.13f, 0.25f, 0.4f).random(random)
            val friction = listOf(0.6f, 0.8f, 0.98f, 0.989f).random(random)
            val factor = listOf(1f, 0.4f).random(random)
            val model = model(speed, friction, factor)
            val start =
                Body(
                    random.nextDouble(-500.0, 500.0),
                    random.nextDouble(-500.0, 500.0),
                    random.nextDouble(-0.3, 0.3),
                    random.nextDouble(-0.3, 0.3)
                )
            val push = if (random.nextInt(5) ==
                0
            ) null else Push(random.nextDouble(-720.0, 720.0).toFloat(), Key.entries.random(random))

            val ours = start.copy().also { it.tick(push, model) }
            val vanilla = start.copy().also { vanillaTick(it, push, speed, friction, factor) }
            assertEquals(vanilla.x, ours.x, 0.0)
            assertEquals(vanilla.z, ours.z, 0.0)
            assertEquals(vanilla.vx, ours.vx, 0.0)
            assertEquals(vanilla.vz, ours.vz, 0.0)
        }
    }

    @Test
    fun `heading picks the key that turns the look least`() {
        val grid = Grid(from = 0f, step = 0f, turnKeys = true)
        assertEquals(Key.FORWARD, AlignSolver.heading(10f, grid).key)
        assertEquals(Key.LEFT, AlignSolver.heading(-90f, grid).key)
        assertEquals(Key.RIGHT, AlignSolver.heading(90f, grid).key)
        assertEquals(Key.BACKWARD, AlignSolver.heading(180f, grid).key)
        assertEquals(Key.FORWARD, AlignSolver.heading(180f, grid.copy(turnKeys = false)).key)

        // the push still moves along the requested direction
        listOf(-135f, -90f, -30f, 45f, 100f, 179f).forEach { move ->
            val push = AlignSolver.heading(move, grid)
            val x = AlignSolver.pushX(push, 1.0)
            val z = AlignSolver.pushZ(push, 1.0)
            assertEquals(-sin(Math.toRadians(move.toDouble())), x, 1e-3)
            assertEquals(cos(Math.toRadians(move.toDouble())), z, 1e-3)
        }
    }

    @Test
    fun `solver lands within a millimetre from reachable states`() {
        val random = Random(7)
        var worst = 0.0
        var worstCoarse = 0.0
        repeat(500) {
            val model = model(listOf(0.1f, 0.13f, 0.3f).random(random), listOf(0.6f, 0.8f).random(random))
            val body =
                Body(
                    random.nextDouble(-100.0, 100.0),
                    random.nextDouble(-100.0, 100.0),
                    random.nextDouble(-0.05, 0.05),
                    random.nextDouble(-0.05, 0.05)
                )
            val (restX, restZ) = AlignSolver.restPoint(body, model)
            val angle = random.nextDouble(0.0, Math.PI * 2)
            val distance = random.nextDouble(0.0, 1.5) * model.accel / (1 - model.keep)
            val tx = restX + cos(angle) * distance
            val tz = restZ + sin(angle) * distance
            val sensitivity = random.nextDouble(0.0, 1.0)
            val grid = Grid(random.nextDouble(-180.0, 180.0).toFloat(), gridStep(sensitivity), random.nextBoolean())

            val plan = AlignSolver.solve(body, tx, tz, model, grid)
            val (lx, lz) = AlignSolver.landing(body, model, plan.first, plan.second)
            val error = hypot(lx - tx, lz - tz)
            assertEquals(plan.error, error, 1e-12)
            // default sensitivity (0.5) and below turns in steps of at most 0.15 degrees
            if (sensitivity <= 0.5) worst = maxOf(worst, error) else worstCoarse = maxOf(worstCoarse, error)
        }
        println("solver: worst ${"%.6f".format(worst)} (fine grid), ${"%.6f".format(worstCoarse)} (coarse grid)")
        assertTrue(worst < 1e-3, "worst landing error $worst")
        assertTrue(worstCoarse < 5e-3, "worst landing error on a coarse grid $worstCoarse")
    }

    @Test
    fun `planner aligns from far away, while moving, on the mouse grid`() {
        val random = Random(42)
        var worst = 0.0
        var longest = 0
        repeat(400) { case ->
            val speed = listOf(0.1f, 0.13f, 0.2f, 0.35f, 0.5f).random(random)
            val friction = listOf(0.6f, 0.6f, 0.8f).random(random)
            val model = model(speed, friction)
            val tx = random.nextDouble(-200.0, 200.0)
            val tz = random.nextDouble(-200.0, 200.0)
            val distance = random.nextDouble(0.0, 6.0)
            val angle = random.nextDouble(0.0, Math.PI * 2)
            val body =
                Body(
                    tx + cos(angle) * distance,
                    tz + sin(angle) * distance,
                    random.nextDouble(-0.3, 0.3),
                    random.nextDouble(-0.3, 0.3)
                )
            val step = gridStep(random.nextDouble(0.0, 1.0))
            var yaw = random.nextDouble(-180.0, 180.0).toFloat()
            val planner = AlignPlanner(tx, tz, 0.005)

            var ticks = 0
            while (true) {
                if (++ticks > 200) fail("case $case did not finish, error ${hypot(tx - body.x, tz - body.z)}")
                when (val next = planner.next(body, model, Grid(yaw, step, turnKeys = random.nextBoolean()))) {
                    is AlignPlanner.Step.Move -> {
                        val turns = (next.push.yaw - yaw) / step
                        assertEquals(
                            turns.toDouble().roundToLong().toDouble(),
                            turns.toDouble(),
                            1e-2,
                            "yaw left the mouse grid"
                        )
                        yaw = next.push.yaw
                        body.tick(next.push, model)
                    }

                    AlignPlanner.Step.Wait -> body.tick(null, model)
                    AlignPlanner.Step.Done -> break
                    is AlignPlanner.Step.Fail -> fail("case $case failed: ${next.reason}")
                }
            }
            assertTrue(body.speedSqr < AlignSolver.CUTOFF_SQR, "player still moving")
            worst = maxOf(worst, hypot(tx - body.x, tz - body.z))
            longest = maxOf(longest, ticks)
        }
        assertTrue(worst <= 0.005, "worst final error $worst")
        println("planner: worst error ${"%.6f".format(worst)} blocks, longest run $longest ticks")
    }

    @Test
    fun `planner re-plans after knockback`() {
        val model = model(0.1f)
        val planner = AlignPlanner(0.5, 0.5, 0.005)
        val body = Body(-1.0, 0.2, 0.0, 0.0)
        var kicked = false
        repeat(200) {
            when (val next = planner.next(body, model, Grid(0f, 0f, true))) {
                is AlignPlanner.Step.Move -> body.tick(next.push, model)
                AlignPlanner.Step.Wait -> {
                    if (!kicked) {
                        body.vx += 0.2
                        kicked = true
                    }
                    body.tick(null, model)
                }

                AlignPlanner.Step.Done -> {
                    assertTrue(kicked)
                    assertTrue(hypot(0.5 - body.x, 0.5 - body.z) <= 0.005)
                    return
                }

                is AlignPlanner.Step.Fail -> fail(next.reason)
            }
        }
        fail("did not finish")
    }

    @Test
    fun `mouse grid step matches the vanilla sensitivity formula`() {
        val f = 0.5 * 0.6 + 0.2
        assertEquals((f * f * f * 8.0 * 0.15).toFloat(), gridStep(0.5))
        assertTrue(abs(Mth.wrapDegrees(370f) - 10f) < 1e-4)
    }
}
