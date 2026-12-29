package quoi.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quoi.api.events.PacketEvent;
import quoi.api.events.TitleEvent;
import quoi.api.events.core.EventDispatcher;
import quoi.utils.StringUtils;

/**
 * based on NoammAddons (CC0-1.0)
 * author: Noamm9
 * original: https://github.com/Noamm9/NoammAddons/blob/1.1.9/src/main/java/com/github/noamm9/mixin/MixinPacketProcessorListener.java
 */
@Mixin(targets = "net.minecraft.network.PacketProcessor$ListenerAndPacket")
public abstract class PacketProcessorListenerMixin {
    @Shadow
    @Final
    private Packet<?> packet;

    // other mods can cancel the title packet before our packet event
    @Inject(method = "handle", at = @At("HEAD"))
    private void quoi$onTitle(CallbackInfo ci) {
        if (packet instanceof ClientboundSetTitleTextPacket title) {
            new TitleEvent(StringUtils.INSTANCE.getNoControlCodes(title.text().getString())).post();
        }
    }

    @WrapOperation(
            method = "handle",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/protocol/Packet;handle(Lnet/minecraft/network/PacketListener;)V"
            )
    )
    private void quoi$handlePacket(Packet<?> packet, PacketListener listener, Operation<Void> original) {
        if (listener.flow() != PacketFlow.CLIENTBOUND) {
            original.call(packet, listener);
            return;
        }
        if (EventDispatcher.onPacketReceived(packet)) return;
        original.call(packet, listener);
        new PacketEvent.ReceivedPost(packet).post();
    }
}
