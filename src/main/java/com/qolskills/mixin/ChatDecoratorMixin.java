package com.qolskills.mixin;

import com.qolskills.social.ChatExtras;
import net.minecraft.network.chat.ChatDecorator;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Emojis e imágenes también en susurros (/msg, /tell, /w) y demás comandos de mensaje. */
@Mixin(MinecraftServer.class)
public abstract class ChatDecoratorMixin {
    @Inject(method = "getChatDecorator", at = @At("RETURN"), cancellable = true)
    private void qolskills$emojis(CallbackInfoReturnable<ChatDecorator> cir) {
        cir.setReturnValue(ChatExtras.wrap((MinecraftServer) (Object) this, cir.getReturnValue()));
    }
}
