package quoi.mixins;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quoi.api.events.GuiEvent;
import quoi.api.events.KeyEvent;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {
    @Unique
    Minecraft mc = Minecraft.getInstance();

    @Inject(
            method = "keyPress",
            at = @At("HEAD"),
            cancellable = true
    )
    private void quoi$onKey(long window, int action, net.minecraft.client.input.KeyEvent input, CallbackInfo ci) {
        if (input.input() == InputConstants.UNKNOWN.getValue()) return;

        if (mc.gui.screen() != null) {
            if (action == InputConstants.PRESS) {
                if (new GuiEvent.Key.Press(mc.gui.screen(), input.input()).post()) ci.cancel();
            } else if (action == InputConstants.RELEASE) {
                if (new GuiEvent.Key.Release(mc.gui.screen(), input.input()).post()) ci.cancel();
            }
            return;
        }
        if (action == InputConstants.PRESS) {
            if (new KeyEvent.Press(input.input(), input.scancode(), input.modifiers()).post()) ci.cancel();
        } else if (action == InputConstants.RELEASE) {
            if (new KeyEvent.Release(input.input(), input.scancode(), input.modifiers()).post()) ci.cancel();
        }
    }

    @Inject(
            method = "charTyped",
            at = @At("HEAD"),
            cancellable = true
    )
    public void quoi$onKeyPressed(long window, CharacterEvent characterEvent, CallbackInfo ci) {
        if (mc.gui.screen() == null || !characterEvent.isAllowedChatCharacter()) return;
        if (new GuiEvent.Char(mc.gui.screen(), (char) characterEvent.codepoint()).post()) ci.cancel();
    }
}
