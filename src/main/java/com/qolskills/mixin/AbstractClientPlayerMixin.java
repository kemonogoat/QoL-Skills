package com.qolskills.mixin;

import com.qolskills.client.CapeClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Capa elegida con /capa. */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void qolskills$cape(CallbackInfoReturnable<PlayerSkin> cir) {
        cir.setReturnValue(CapeClient.withCape(((AbstractClientPlayer) (Object) this).getUUID(), cir.getReturnValue()));
    }
}
