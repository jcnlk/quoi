package quoi.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quoi.module.impl.general.Tweaks;

@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {

    @Unique
    private boolean quoi$muted;

    @Shadow
    public abstract void refreshCategoryVolume(SoundSource source);

    @Inject(method = "tick", at = @At("HEAD"))
    private void quoi$updateMuted(CallbackInfo ci) {
        boolean muted = Tweaks.shouldMuteSounds();
        if (muted == quoi$muted) return;
        quoi$muted = muted;
        refreshCategoryVolume(SoundSource.MASTER);
    }

    @ModifyExpressionValue(
            method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/Options;getFinalSoundSourceVolume(Lnet/minecraft/sounds/SoundSource;)F"
            )
    )
    private float quoi$muteSoundsWhileUnfocused(float original) {
        return quoi$muted ? 0.0F : original;
    }
}
