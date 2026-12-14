package com.qolskills.mixin;

import net.minecraft.server.dedicated.DedicatedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** El servidor no exige chat firmado (los clientes no tienen que mandar sus claves). */
@Mixin(DedicatedServer.class)
public class NoSecureProfileMixin {
    @Inject(method = "enforceSecureProfile", at = @At("HEAD"), cancellable = true)
    private void qolskills$off(CallbackInfoReturnable<Boolean> cir) { cir.setReturnValue(false); }
}
