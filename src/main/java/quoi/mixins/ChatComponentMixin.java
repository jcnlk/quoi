package quoi.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.util.ArrayListDeque;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import quoi.api.events.ChatEvent;
import quoi.mixininterfaces.IChatComponent;
import quoi.mixininterfaces.IGuiMessage;
import quoi.mixininterfaces.ISearchMode;
import quoi.module.impl.general.Tweaks;
import quoi.module.impl.general.chat.impl.ChatPeek;
import quoi.module.impl.general.chat.impl.NoAutoScroll;
import quoi.module.impl.general.chat.impl.NoChatLimit;
import quoi.module.impl.general.chat.impl.KeepChatHistory;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin implements IChatComponent {
    @Shadow
    @Final
    @Mutable
    private List<GuiMessage.Line> trimmedMessages;
    @Shadow
    @Final
    @Mutable
    private List<GuiMessage> allMessages;

    @Shadow
    public abstract void addClientSystemMessage(Component message);

    @Unique
    private int nextId;

    // ArrayList shifts the whole history on every addFirst, which gets slow with an unlimited history.
    @Inject(method = "<init>", at = @At("TAIL"))
    private void useDequeHistory(CallbackInfo ci) {
        ArrayListDeque<GuiMessage> messages = new ArrayListDeque<>();
        messages.addAll(allMessages);
        allMessages = messages;

        ArrayListDeque<GuiMessage.Line> lines = new ArrayListDeque<>();
        lines.addAll(trimmedMessages);
        trimmedMessages = lines;
    }

    @Override
    public void quoi$add(Component message, int id) {

        if (id != 0) {
            trimmedMessages.removeIf(msg -> ((IGuiMessage) (Object) msg).quoi$getId() == id);
            allMessages.removeIf(msg -> ((IGuiMessage) (Object) msg).quoi$getId() == id);
        }

        nextId = id;
        addClientSystemMessage(message);
        nextId = 0;
    }

    @ModifyArg(
            method = "addMessageToDisplayQueue",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/List;addFirst(Ljava/lang/Object;)V"
            ),
            index = 0,
            require = 1
    )
    private Object onAddVisibleLine(Object line) {
        if (nextId != 0) {
            ((IGuiMessage) line).quoi$setId(nextId);
        }
        return line;
    }

    @Inject(
            method = "addMessageToQueue(Lnet/minecraft/client/multiplayer/chat/GuiMessage;)V",
            at = @At("TAIL")
    )
    private void onAddMessageAfterNewLine(GuiMessage message, CallbackInfo ci) {
        if (nextId != 0 && !allMessages.isEmpty()) {
            ((IGuiMessage) (Object) allMessages.getFirst()).quoi$setId(nextId);
        }
    }

    @Inject(
            method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onAddMessage(Component message, MessageSignature signatureData, GuiMessageSource source, GuiMessageTag indicator, CallbackInfo ci) {
        if (new ChatEvent.Receive(message.getString(), message, nextId).post()) ci.cancel();
    }

    @Inject(
            method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ChatComponent;addMessageToDisplayQueue(Lnet/minecraft/client/multiplayer/chat/GuiMessage;)V"
            ),
            cancellable = true,
            require = 1
    )
    private void interceptMessage(CallbackInfo ci, @Local GuiMessage queuedMessage) {
        Screen currentScreen = Minecraft.getInstance().gui.screen();
        if (currentScreen instanceof ISearchMode searchScreen) {
            if (searchScreen.quoi$isSearchActive()) {
                ((IGuiMessage) (Object) queuedMessage).quoi$setId(nextId);
                searchScreen.quoi$queueMessage(queuedMessage);
                ci.cancel();
            }
        }
    }

    @ModifyVariable(
            //$ chat_render_method
            method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private ChatComponent.DisplayMode renderFocused(ChatComponent.DisplayMode mode) {
        return ChatPeek.displayMode(mode);
    }

    @WrapOperation(
            method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ChatComponent;forEachLine(Lnet/minecraft/client/gui/components/ChatComponent$AlphaCalculator;Lnet/minecraft/client/gui/components/ChatComponent$LineConsumer;)I",
                    ordinal = 1
            )
    )
    private int renderChatLines(ChatComponent chat, @Coerce Object alpha, @Coerce Object consumer, Operation<Integer> original) {
        if (Tweaks.should(Tweaks.getFixObfuscatedChat())) {
            return ScopedValue.where(Tweaks.obfuscatedChatRender, true).call(() -> original.call(chat, alpha, consumer));
        }
        return original.call(chat, alpha, consumer);
    }

    @ModifyExpressionValue(
            method = {"getHeight()I", "addMessageToDisplayQueue"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ChatComponent;isChatFocused()Z"
            )
    )
    private boolean focusWhenPeeking(boolean original) {
        return original || ChatPeek.isDown();
    }

    @WrapOperation(
            method = "addMessageToDisplayQueue",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ChatComponent;scrollChat(I)V"
            )
    )
    private void disableAutoScroll(ChatComponent instance, int amount, Operation<Void> original) {
        if (NoAutoScroll.disablesAutoScroll()) return;
        original.call(instance, amount);
    }

    @ModifyExpressionValue(
            method = {
                    "addMessageToDisplayQueue(Lnet/minecraft/client/multiplayer/chat/GuiMessage;)V",
                    "addMessageToQueue(Lnet/minecraft/client/multiplayer/chat/GuiMessage;)V"
            },
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/List;size()I"
            ),
            slice = @Slice(
                    from = @At(value = "INVOKE", target = "Ljava/util/List;addFirst(Ljava/lang/Object;)V"),
                    to = @At(value = "INVOKE", target = "Ljava/util/List;removeLast()Ljava/lang/Object;")
            ),
            require = 2,
            expect = 2
    )
    private int applyInfiniteChatLimit(int size) {
        return NoChatLimit.keepChat() ? 0 : size;
    }

    @Inject(
            method = "clearMessages(Z)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void keepChatHistory(boolean clearRecentChat, CallbackInfo ci) {
        if (clearRecentChat && KeepChatHistory.keepChat()) {
            ci.cancel();
        } else {
            stopChatSearch();
        }
    }

    @Inject(method = "storeState", at = @At("HEAD"))
    private void onStoreState(CallbackInfoReturnable<?> cir) {
        stopChatSearch();
    }

    @Unique
    private void stopChatSearch() {
        if (Minecraft.getInstance().gui.screen() instanceof ISearchMode searchScreen) {
            searchScreen.quoi$stopSearch();
        }
    }
}
