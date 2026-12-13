package com.qolskills.mixin;

import com.qolskills.client.Stamina;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sin stamina no se puede empezar a correr (ni con la tecla ni con doble toque). */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Inject(method = "canStartSprinting()Z", at = @At("HEAD"), cancellable = true)
    private void qs$stamina(CallbackInfoReturnable<Boolean> cir) {
        if (Stamina.blocked()) cir.setReturnValue(false);
    }
}
