package com.qolskills.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vida máxima de los jugadores: tope de 60 corazones (120), sumando árbol, cristales y otros mods. */
@Mixin(LivingEntity.class)
public abstract class PlayerMaxHealthMixin {
    @Inject(method = "getMaxHealth", at = @At("RETURN"), cancellable = true)
    private void qolskills$cap(CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof Player && cir.getReturnValueF() > 120f) cir.setReturnValue(120f);
    }
}
