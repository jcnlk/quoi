package quoi.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import quoi.module.impl.render.ItemAnimations;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class ArmSwingMixin {

    // 26.4 moved the swing translation into positionArmPreSwing. Zero swing progress skips only that part.
    @WrapOperation(
            method = {"submitPlayerArm", "applyArmSwing"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;positionArmPreSwing(Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V")
    )
    private void quoi$disableSwingTrans(FirstPersonHandsAndItemsRenderer instance, PoseStack poseStack, float inverseArmHeight, float attack, float sqrtAttack, float invert, Operation<Void> original) {
        HumanoidArm arm = invert > 0 ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
        if (ItemAnimations.disableSwingTranslation(arm)) {
            attack = 0f;
            sqrtAttack = 0f;
        }
        original.call(instance, poseStack, inverseArmHeight, attack, sqrtAttack, invert);
    }

    @WrapOperation(
            method = "swingArmWithItem",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V")
    )
    private void quoi$disableSwingTransGeneral(PoseStack instance, float f, float g, float h, Operation<Void> original, @Local(argsOnly = true) HumanoidArm arm) {
        if (ItemAnimations.disableSwingTranslation(arm)) return;
        original.call(instance, f, g, h);
    }
}
