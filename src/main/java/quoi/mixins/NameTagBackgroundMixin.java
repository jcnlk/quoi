package quoi.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.SubmitNodeCollection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import quoi.module.impl.render.NameTags;

@Mixin(SubmitNodeCollection.class)
public class NameTagBackgroundMixin {
    @ModifyExpressionValue(method = "submitNameTag", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;color(FI)I", ordinal = 0))
    private int quoi$modifyBackground(int backgroundColor) {
        return NameTags.INSTANCE.getActive() && NameTags.getCustomBg() ? NameTags.getBgColour().getRgb() : backgroundColor;
    }
}
