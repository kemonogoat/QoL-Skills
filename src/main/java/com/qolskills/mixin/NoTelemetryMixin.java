package com.qolskills.mixin;

import net.minecraft.client.telemetry.ClientTelemetryManager;
import net.minecraft.client.telemetry.TelemetryEventSender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sin telemetría: no se manda ningún evento a Mojang (ni se abre esa conexión). */
@Mixin(ClientTelemetryManager.class)
public class NoTelemetryMixin {
    @Inject(method = "createEventSender", at = @At("HEAD"), cancellable = true)
    private void qolskills$off(CallbackInfoReturnable<TelemetryEventSender> cir) { cir.setReturnValue(TelemetryEventSender.DISABLED); }
}
