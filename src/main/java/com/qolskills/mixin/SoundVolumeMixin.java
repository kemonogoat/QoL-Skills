package com.qolskills.mixin;

import com.qolskills.client.SoundTweaks;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Editor de sonidos: volumen propio de cada sonido y lista de los últimos que sonaron. */
@Mixin(SoundEngine.class)
public abstract class SoundVolumeMixin {
    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"), cancellable = true)
    private void qolskills$volume(SoundInstance s, CallbackInfoReturnable<Float> cir) {
        float f = SoundTweaks.factor(s.getLocation());
        if (f != 1f) cir.setReturnValue(cir.getReturnValue() * f);
    }

    @Inject(method = "play", at = @At("HEAD"))
    private void qolskills$heard(SoundInstance s, CallbackInfo ci) {
        SoundTweaks.heard(s.getLocation());
    }
}
