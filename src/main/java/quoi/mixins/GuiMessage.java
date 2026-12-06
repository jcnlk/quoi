package quoi.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import quoi.mixininterfaces.IGuiMessage;
import quoi.module.impl.render.RevertMasterStars;

@Mixin(net.minecraft.client.multiplayer.chat.GuiMessage.class)
public abstract class GuiMessage implements IGuiMessage {
    @Unique
    private int quoi$id;

    @Override
    public int quoi$getId() {
        return quoi$id;
    }

    @Override
    public void quoi$setId(int id) {
        this.quoi$id = id;
    }

    @ModifyExpressionValue(
            method = "splitLines",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/multiplayer/chat/GuiMessage;content:Lnet/minecraft/network/chat/Component;"
            )
    )
    private Component quoi$revertMasterStars(Component content) {
        return RevertMasterStars.modifyHoverName(content);
    }
}
