package quoi.mixins;

//? if >=26.3 {
/*import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
*///?}
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import quoi.api.events.EntityEvent;
import quoi.api.events.KeyEvent;
import quoi.api.events.PlayerEvent;

@Mixin(Minecraft.class)
public class MinecraftMixin {

    @Unique
    private static boolean cancelSwing = false;

    @Unique
    private KeyEvent.Hold quoi$held;

    /**
     * based on NoammAddons (CC0-1.0)
     * author: Noamm9
     * original: https://github.com/Noamm9/NoammAddons/blob/3fe8feff94494d48a8d2fa76ee8b6eff1f57e70c/src/main/java/com/github/noamm9/mixin/MixinMinecraft.java
     */
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void quoi$onRightClick(CallbackInfo ci) {
        if (quoi$postInteract(false)) ci.cancel();
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void quoi$onLeftClick(CallbackInfoReturnable<Boolean> cir) {
        if (quoi$postInteract(true)) cir.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void quoi$onContinueAttack(boolean pressed, CallbackInfo ci) {
        if (pressed && quoi$postInteract(true)) ci.cancel();
    }

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void quoi$holdKeys(CallbackInfo ci) {
        Options options = ((Minecraft) (Object) this).options;
        quoi$held = new KeyEvent.Hold(options.keyAttack.isDown(), options.keyUse.isDown());
        quoi$held.post();
    }

    @WrapOperation(
            method = "handleKeybinds",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z")
    )
    private boolean quoi$isHeld(KeyMapping key, Operation<Boolean> original) {
        Minecraft client = (Minecraft) (Object) this;
        // a screen that was just opened by another key releases everything
        if (client.gui.screen() != null) return original.call(key);
        Options options = client.options;
        if (key == options.keyAttack) return quoi$held.getAttack();
        if (key == options.keyUse) return quoi$held.getUse();
        return original.call(key);
    }

    @Unique
    private boolean quoi$postInteract(boolean leftClick) {
        Minecraft client = (Minecraft) (Object) this;
        if (client.player == null || client.level == null) return false;
        PlayerEvent.Interact event = leftClick
                ? new PlayerEvent.Interact.LeftClick(client.player.getMainHandItem(), client.hitResult)
                : new PlayerEvent.Interact.RightClick(client.player.getMainHandItem(), InteractionHand.MAIN_HAND, client.hitResult);
        return event.post();
    }

    @Redirect(
            method = "startAttack()Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;attack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V"
            )
    )
    private void redirectAttack(MultiPlayerGameMode gameMode, Player player, Entity entity) {
        if (new EntityEvent.Attack(entity).post()) {
            cancelSwing = true;
        } else {
            gameMode.attack(player, entity);
        }
    }

    @Redirect(
            method = "startAttack()Z",
            at = @At(
                    value = "INVOKE",
                    //~ if >=26.3 'InteractionHand;)V' -> 'InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z'
                    target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;)V"
            )
    )
    //~ if >=26.3 'void redirectSwing' -> 'boolean redirectSwing'
    //~ if >=26.3 'InteractionHand hand)' -> 'InteractionHand hand, SwingAnimation animation, boolean sendToSwingingEntity)'
    private void redirectSwing(LocalPlayer instance, InteractionHand hand) {
        if (cancelSwing) {
            // 26.3 resets the flag in quoi$sendPunch instead.
            //~ if >=26.3 'cancelSwing = false' -> 'return false'
            cancelSwing = false;
        } else {
            //~ if >=26.3 'instance.swing(hand)' -> 'return instance.swing(hand, animation, sendToSwingingEntity)'
            instance.swing(hand);
        }
    }

    // 26.3 sends the punch packet separately after the swing.
    //? if >=26.3 {
    /*@WrapWithCondition(
            method = "startAttack()Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"
            )
    )
    private boolean quoi$sendPunch(ClientPacketListener connection, Packet<?> packet) {
        if (!cancelSwing) return true;
        cancelSwing = false;
        return false;
    }
    *///?}
}
