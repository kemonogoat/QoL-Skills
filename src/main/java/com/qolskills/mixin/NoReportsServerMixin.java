package com.qolskills.mixin;

import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.OutgoingChatMessage;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sin reportes de chat (como No Chat Reports): todo mensaje de jugador (chat, /msg, /teammsg, /me) llega a los demás
 * como mensaje "disfrazado" (sin firma, con el nombre del que habla para Chat Heads), así que no se puede reportar a Mojang. Se ve igual que siempre.
 */
@Mixin(ServerPlayer.class)
public abstract class NoReportsServerMixin {
    @Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
    private void qolskills$unsigned(OutgoingChatMessage msg, boolean filtered, ChatType.Bound bound, CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        // "disfrazado": sin firma (no reportable) pero con el nombre de quien lo manda, así Chat Heads pone su cabeza
        if (self.getChatVisibility() == net.minecraft.world.entity.player.ChatVisiblity.FULL) self.connection.sendDisguisedChatMessage(msg.content(), bound);
        ci.cancel();
    }
}
