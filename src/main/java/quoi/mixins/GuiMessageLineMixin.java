package quoi.mixins;

import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import quoi.mixininterfaces.IGuiMessage;

/**
 * based on meteor-client (GPL-3.0)
 * copyright (c) Meteor Development
 * original: https://github.com/MeteorDevelopment/meteor-client/blob/7fc97a87f9b9108b4bf462e08129a6b2ae47350b/src/main/java/meteordevelopment/meteorclient/mixin/ChatHudLineVisibleMixin.java
 */

@Mixin(GuiMessage.Line.class)
public abstract class GuiMessageLineMixin implements IGuiMessage {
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
}
