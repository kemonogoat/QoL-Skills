package com.qolskills.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.player.ProfileKeyPair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cliente: si el servidor no exige chat firmado, no se mandan las claves ni se firman los mensajes (nada que reportar),
 * y no sale el aviso "los mensajes no se pueden verificar". En servidores que lo exigen se firma como siempre.
 */
@Mixin(ClientPacketListener.class)
public abstract class NoReportsClientMixin {
    @Shadow private boolean serverEnforcesSecureChat;
    @Shadow private boolean seenInsecureChatWarning;

    @Inject(method = "setKeyPair", at = @At("HEAD"), cancellable = true)
    private void qolskills$noKeys(ProfileKeyPair keys, CallbackInfo ci) {
        if (!serverEnforcesSecureChat) ci.cancel();
    }

    @Inject(method = "handleLogin", at = @At("HEAD"))
    private void qolskills$noToast(CallbackInfo ci) { seenInsecureChatWarning = true; }
}
