package quoi.module.impl.misc.customtriggers.actions

import kotlinx.coroutines.launch
import quoi.QuoiMod.mc
import quoi.api.abobaui.dsl.ms
import quoi.api.abobaui.elements.ElementScope
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.*
import quoi.utils.skyblock.player.RotationUtils.pitch
import quoi.utils.skyblock.player.RotationUtils.rotateSmoothly
import quoi.utils.skyblock.player.RotationUtils.yaw

@TypeName("rotate")
class RotateAction(
    var relative: Boolean = false,
    var yaw: Float = 0f,
    var pitch: Float = 0f,
    var duration: Int = 200,
    override var waitUntilDone: Boolean = true,
) : TriggerAction,
    LastingAction {
    override fun validationError() = if (duration in 0..10000) null else "Duration must be between 0 and 10000 ms."
    override fun execute(ctx: TriggerContext) {
        start(ctx)
    }

    override fun start(ctx: TriggerContext): ActionHandle {
        val player = checkNotNull(mc.player) { "Join a world to rotate" }
        val targetYaw = if (relative) player.yaw + yaw else yaw
        val targetPitch = (if (relative) player.pitch + pitch else pitch).coerceIn(-90f, 90f)
        val turn = CustomTriggers.asyncScope.launch {
            player.rotateSmoothly(targetYaw, targetPitch, duration.coerceAtLeast(1).ms)
        }
        return object : ActionHandle {
            override val done get() = turn.isCompleted
            override fun cancel() = turn.cancel()
        }
    }

    override fun displayString() = "${if (relative) "Turn by" else "Look at"} $yaw / $pitch over $duration ms"
    override fun ElementScope<*>.draw() = settingRow(
        {
            choiceField("Mode", {
                relative
            }, listOf(false, true), { if (it) "Turn by" else "Look at" }) { relative = it }
        },
        { numberField("Yaw", { yaw.toString().toDouble() }, -180.0, 180.0) { yaw = it.toFloat() } },
        { numberField("Pitch", { pitch.toString().toDouble() }, -90.0, 90.0) { pitch = it.toFloat() } },
        { intField("Duration (ms)", { duration }, 0, 10000) { duration = it } },
        { toggleField("Wait until done", ::waitUntilDone) },
    )
}
