package quoi.module.impl.misc.riftsolvers.impl

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket
import net.minecraft.network.protocol.game.ClientboundSoundPacket
import net.minecraft.sounds.SoundEvents
import quoi.api.events.GuiEvent
import quoi.api.events.KeyEvent
import quoi.api.events.MouseEvent
import quoi.api.events.PacketEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.asyncLoop
import quoi.api.events.core.await
import quoi.api.events.core.on
import quoi.api.events.core.wait
import quoi.api.input.MutableInput
import quoi.module.impl.misc.riftsolvers.MirrorverseSolvers
import quoi.module.settings.group.ToggleableGroup
import quoi.utils.ChatUtils.modMessage
import quoi.utils.skyblock.player.MovementUtils.isMovement
import quoi.utils.skyblock.player.PlayerUtils.leftClick
import quoi.utils.skyblock.player.RotationUtils.rotate

object TinyDancer : ToggleableGroup(MirrorverseSolvers, "Tiny dancer") {
    private val sneakDelay by slider("Sneak delay", 2, 0, 20, 1, unit = "t")
    private val jumpDelay by slider("Jump delay", 2, 0, 20, 1, unit = "t")
    private val punchDelay by slider("Punch delay", 4, 0, 20, 1, unit = "t")

    private var job: Job? = null
    private val active get() = job?.isActive == true
    private val keys = MutableInput()
    private var beats = 0
    private var currentSegment = 0
    private var currentAction = 0

    private var walking = false

    init {
        on<KeyEvent.Input> {
            if (active) input = keys.copy(sprint = keys.sprint || input.sprint)
        }

        on<KeyEvent.Press> {
            if (!active || !isMovement) return@on
            modMessage("&7Tiny Dancer stopped by movement input.")
            reset()
        }

        on<PacketEvent.Received, ClientboundSoundPacket> {
            if (!active) return@on
            if (packet.sound == SoundEvents.NOTE_BLOCK_BASS && packet.volume == 1.0f) {
                when (packet.pitch.toDouble()) {
                    in validPitches -> {
                        if (++beats % 2 == 1) {
                            walk()
                        }
                    }

                    COMPLETE_PITCH -> {
                        modMessage("§aCompleted!")
                        reset()
                    }
                }
            }

            if (packet.sound.value() == SoundEvents.PLAYER_BURP) {
                modMessage("&cFailed!")
                reset()
            }
        }

        on<PacketEvent.Received, ClientboundSetSubtitleTextPacket> {
            if (!active && packet.text.string.contains("Move!")) start()
        }

        on<GuiEvent.Open> {
            if (active) reset()
        }

        on<MouseEvent.Move> {
            if (active) cancel()
        }
    }

    private fun CoroutineScope.step() {
        if (!walking) return
        val segment = segments[currentSegment]
        val playerPos = if (segment.axis == "x") player.x else player.z
        if (!within(segment.target, playerPos)) return

        walking = false
        keys.stop()

        currentAction++
        val action = actions.getOrNull(currentAction) ?: return reset()
        doAction(action)

        currentSegment = (currentSegment + 1) % segments.size
    }

    private fun walk() {
        walking = true
        keys.stop()
        segments[currentSegment].press(keys)
    }

    private fun CoroutineScope.doAction(action: String) {
        if ("sneak" in action) {
            launch {
                delayed(sneakDelay)
                keys.shift = true
                repeat(10) { await<TickEvent.End>() }
                keys.shift = false
            }
        }

        if ("jump" in action) {
            launch {
                delayed(jumpDelay)
                keys.jump = true
                repeat(2) { await<TickEvent.End>() }
                keys.jump = false
            }
        }

        if ("punch" in action) {
            launch {
                delayed(punchDelay)
                player.leftClick()
            }
        }
    }

    // one more tick because the step runs at the end of a tick
    private suspend fun delayed(ticks: Int) = wait(ticks.coerceAtLeast(1) + 1)

    private fun within(target: Double, pos: Double): Boolean {
        return if (target >= 0) {
            pos in target..(target + 1.0)
        } else {
            pos in (target - 1.0)..target
        }
    }

    private fun start() {
        beats = 0
        walking = false
        keys.release()
        currentSegment = 0
        currentAction = 0

        player.rotate(90, 90)

        modMessage("&aStarting!")
        job = asyncLoop { step() }
    }

    private fun reset() {
        job?.cancel()
    }

    private val validPitches = setOf(
        0.523809552192688,
        1.047619104385376,
        0.6984127163887024,
        0.8888888955116272
    )

    private const val COMPLETE_PITCH = 0.7460317611694336

    /**
     * from SkyHanni-REPO (MIT)
     * copyright (c) 2022 hannibal2
     * original: https://github.com/hannibal002/SkyHanni-REPO/blob/main/constants/DanceRoomInstructions.json
     */
    private val actions =
        listOf(
            "move", "move", "move", "move", "move",
            "sneak", "stand",
            "sneak", "stand",
            "sneak", "stand",
            "sneak", "stand",
            "sneak jump", "jump", "sneak", "stand",
            "sneak jump", "jump", "sneak", "stand",
            "sneak jump", "jump", "sneak", "stand",
            "sneak jump", "jump", "sneak", "stand",
            "sneak jump", "jump", "sneak", "stand",
            "sneak jump punch", "jump punch", "sneak punch", "punch",
            "sneak jump punch", "jump punch", "sneak punch", "punch",
            "sneak jump punch", "jump punch", "sneak punch", "punch",
            "sneak jump punch", "jump punch", "sneak punch", "punch"
        )

    private val segments = listOf(
        Segment("z", -105.0) { left = true },
        Segment("x", -262.0) { backward = true },
        Segment("z", -107.0) { right = true },
        Segment("x", -264.0) { forward = true }
    )

    private data class Segment(val axis: String, val target: Double, val press: MutableInput.() -> Unit)
}
