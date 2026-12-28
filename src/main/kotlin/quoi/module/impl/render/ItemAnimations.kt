@file:Suppress("ktlint:standard:import-ordering") // Stonecutter directives are part of the import list.

package quoi.module.impl.render

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import net.minecraft.client.renderer.entity.state.FishingHookRenderState
import net.minecraft.core.component.DataComponents
//? if >=26.3
//import net.minecraft.world.InteractionHand
import net.minecraft.world.effect.MobEffectUtil
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.HumanoidArm
//? if >=26.3
//import net.minecraft.world.entity.LivingEntity.SwingDescription
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.FishingHook
import net.minecraft.world.item.EmptyMapItem
import net.minecraft.world.item.FishingRodItem
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.MapItem
//? if >=26.3
//import net.minecraft.world.item.component.SwingAnimation
import quoi.api.events.TickEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.on
import quoi.module.Module
import quoi.module.settings.Setting.Companion.json
import quoi.utils.ui.settingFromK0
import kotlin.math.pow

// Kyleen
object ItemAnimations : Module(
    "Item Animations",
    desc = "Changes how the held item looks on screen",
    area = null
) {
    private var x by slider("X", 0.0f, -1.0f, 1.0f, 0.1)
    private var y by slider("Y", 0.0f, -1.0f, 1.0f, 0.1)
    private var z by slider("Z", 0.0f, -1.0f, 1.0f, 0.1)
    private var yaw by slider("Yaw", 0.0f, -180.0f, 180.0f, 1.0)
    private var pitch by slider("Pitch", 0.0f, -180.0f, 180.0f, 1.0)
    private var roll by slider("Roll", 0.0f, -180.0f, 180.0f, 1.0)
    private var scale by slider("Scale", 0.0, -4.0, 4.0, 0.1)
    private var swingSpeed by slider("Swing speed", 0.0, -4.0, 4.0, 0.1)
    private val ignoreEffects by switch("Ignore effects")
    private val applyInThirdPerson by switch("Apply in third person").json("Third person")
    private val applyToOtherPlayers by switch("Apply to other players").json("Other players")
    private val noReequipReset by switch("No re-equip reset")
    private val inplaceSwing by switch("Swing in place")
    private val noSwing by switch("No swing animation")
    private val noHandMovement by switch("Disable hand movement", desc = "Stops hand sway when looking around.")

    @Suppress("unused")
    private val reset by button("Reset") { resetSettings() }

    private var swinging = false
    private var swingTimeTick = 0
    private var attackAnim = 0f
    private var prevAttackAnim = 0f

    //? if >=26.3
    //private var swingDescription: SwingDescription? = null
    private val thirdPersonSwings = mutableMapOf<Int, ThirdPersonSwing>()

    private data class ThirdPersonSwing(
        val startTime: Double,
        var previousVanilla: Float,
        //? if >=26.3
        //val description: SwingDescription?
    )

    override fun onDisable() {
        super.onDisable()
        swinging = false
        //? if >=26.3
        //swingDescription = null
        thirdPersonSwings.clear()
    }

    private fun resetSettings() {
        setOf(
            ::x,
            ::y,
            ::z,
            ::yaw,
            ::pitch,
            ::roll,
            ::scale,
            ::swingSpeed
        ).forEach { settingFromK0(it).reset() }
    }

    private fun calcSwingSpeed() = 2.0.pow(swingSpeed).coerceAtMost(getCurrentSwingDuration() / 2.0)

    private fun disableSwingRotation(): Boolean = active && noSwing

    private fun getCurrentSwingDuration(): Int {
        if (ignoreEffects) return 6
        return if (MobEffectUtil.hasDigSpeed(player)) {
            (6 - (1 + MobEffectUtil.getDigSpeedAmplification(player))).coerceAtLeast(2)
        } else {
            6 + (1 + (player.getEffect(MobEffects.MINING_FATIGUE)?.amplifier ?: -1)) * 2
        }
    }

    @JvmStatic
    fun disableReequip(): Boolean = active && noReequipReset

    @JvmStatic
    fun disableHandMovement(): Boolean = active && noHandMovement

    @JvmStatic
    fun disableReequip(arm: HumanoidArm): Boolean {
        return disableReequip() && !isMap(player.getItemHeldByArm(arm))
    }

    @JvmStatic
    fun isMap(stack: ItemStack): Boolean {
        return stack.item is MapItem || stack.item is EmptyMapItem || stack.has(DataComponents.MAP_ID)
    }

    @JvmStatic
    fun disableSwingTranslation(arm: HumanoidArm): Boolean {
        return active && inplaceSwing && !isMap(player.getItemHeldByArm(arm))
    }

    @JvmStatic
    fun disableSwingBob(): Boolean {
        return active && (inplaceSwing || noSwing || swingSpeed != 0.0)
    }

    @JvmStatic
    fun applyTransformations(pose: PoseStack) {
        if (!active) return

        //$ pose_rotation XP pitch
        pose.mulPose(Axis.XP.rotationDegrees(pitch))
        //$ pose_rotation YP yaw
        pose.mulPose(Axis.YP.rotationDegrees(yaw))
        //$ pose_rotation ZP roll
        pose.mulPose(Axis.ZP.rotationDegrees(roll))

        if (x != 0.0f || y != 0.0f || z != 0.0f) {
            pose.translate(x, y, z)
        }
    }

    @JvmStatic
    fun applyFishingRodLineTransformations(hook: FishingHook, state: FishingHookRenderState) {
        if (!active) return

        val player = hook.playerOwner ?: return
        if (player != mc.player) return
        if (!mc.options.cameraType.isFirstPerson) return
        if (!isHoldingFishingRod(player)) return

        val camera = mc.gameRenderer.mainCamera()
        val left = camera.leftVector()
        val up = camera.upVector()
        val look = player.lookAngle
        val offset = state.lineOriginOffset

        state.lineOriginOffset = offset.add(
            (-left.x() * x + up.x() * y).toDouble() + look.x * z,
            (-left.y() * x + up.y() * y).toDouble() + look.y * z,
            (-left.z() * x + up.z() * y).toDouble() + look.z * z
        )
    }

    private fun isHoldingFishingRod(player: Player): Boolean {
        return player.mainHandItem.item is FishingRodItem || player.offhandItem.item is FishingRodItem
    }

    @JvmStatic
    fun applyScale(pose: PoseStack) {
        applyScale(pose, null, null)
    }

    @JvmStatic
    fun applyScale(pose: PoseStack, stack: ItemStack?, context: ItemDisplayContext?) {
        if (stack != null && isMap(stack)) return
        val itemAnimationScale = if (active) 2.0.pow(scale).toFloat() else 1f
        if (itemAnimationScale != 1f) pose.scale(itemAnimationScale, itemAnimationScale, itemAnimationScale)
    }

    @JvmStatic
    fun applyThirdPersonPlayerTransformations(pose: PoseStack, playerId: Int) {
        if (!shouldApplyThirdPerson(playerId)) return

        applyTransformations(pose)
        applyScale(pose)
    }

    @JvmStatic
    fun getThirdPersonSwingAnimation(
        current: Float,
        playerId: Int,
        //? if >=26.3
        //description: SwingDescription?
    ): Float {
        if (!shouldApplyThirdPerson(playerId)) return current
        if (disableSwingRotation()) return 0f

        val pt = mc.deltaTracker.getGameTimeDeltaPartialTick(false)
        if (playerId == player.id) return getSwingAnimation(pt)

        val speed = 2.0.pow(swingSpeed).coerceAtMost(3.0)
        if (speed == 1.0) return current.also { thirdPersonSwings.remove(playerId) }
        val currentTime = level.gameTime.toDouble() + pt
        val existingSwing = thirdPersonSwings[playerId]
        val existingProgress = existingSwing?.progress(currentTime, speed)

        val previousVanilla = existingSwing?.previousVanilla ?: 0f
        val vanillaStartedSwing = current > 0f && (previousVanilla <= 0f || current < previousVanilla)
        val swing = if (vanillaStartedSwing && (existingProgress == null || existingProgress >= 0.5f))
            //~ if >=26.3 'currentTime, current)' -> 'currentTime, current, description)'
            ThirdPersonSwing(currentTime, current).also { thirdPersonSwings[playerId] = it }
        else existingSwing ?: return current

        val progress = swing.progress(currentTime, speed)
        swing.previousVanilla = current

        return if (progress >= 1f) {
            if (current <= 0f) thirdPersonSwings.remove(playerId)
            0f
        } else progress.coerceIn(0f, 1f)
    }

    private fun ThirdPersonSwing.progress(time: Double, speed: Double) = ((time - startTime) * speed / 6).toFloat()

    //? if >=26.3 {
    /*@JvmStatic
    fun getThirdPersonSwingDescription(current: SwingDescription?, playerId: Int): SwingDescription? {
        if (!shouldApplyThirdPerson(playerId)) return current
        return if (playerId == player.id) getSwingDescription(current)
        else thirdPersonSwings[playerId]?.description ?: current
    }

    @JvmStatic
    fun getSwingDescription(current: SwingDescription?): SwingDescription? {
        if (!active) return current
        return if (swinging || prevAttackAnim > 0f) swingDescription ?: current else current
    }
    *///?}

    private fun shouldApplyThirdPerson(playerId: Int): Boolean {
        return active &&
            (if (playerId == player.id) applyInThirdPerson else applyToOtherPlayers)
    }

    @JvmStatic
    fun getSwingAnimation(pt: Float): Float {
        if (disableSwingRotation()) return 0f

        var d = attackAnim - prevAttackAnim
        if (d < 0.0) d++
        return prevAttackAnim + d * pt
    }

    @JvmStatic
    //~ if >=26.3 'fun onSwing()' -> 'fun onSwing(hand: InteractionHand, animation: SwingAnimation)'
    fun onSwing() {
        if (!active) return
        if (swinging && swingTimeTick >= 0 && (swingTimeTick * calcSwingSpeed()) < getCurrentSwingDuration() / 2) return
        swingTimeTick = -1
        swinging = true
        //? if >=26.3
        //swingDescription = SwingDescription(hand, animation, getCurrentSwingDuration())
    }

    init {
        on<WorldEvent.Change> { thirdPersonSwings.clear() }

        on<TickEvent.End> {
            prevAttackAnim = attackAnim
            val total = getCurrentSwingDuration()

            if (swinging) {
                swingTimeTick++
                val currentProgress = swingTimeTick * calcSwingSpeed()
                if (currentProgress >= total) {
                    swingTimeTick = 0
                    swinging = false
                }
            } else {
                swingTimeTick = 0
            }

            attackAnim = (swingTimeTick * calcSwingSpeed()).toFloat() / total
        }
    }
}
