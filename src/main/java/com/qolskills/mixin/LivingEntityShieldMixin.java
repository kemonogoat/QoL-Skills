package com.qolskills.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Escudos sin retraso (como Responsive Shields): bloquean desde el primer tick. Servidor y cliente. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityShieldMixin {
    @ModifyConstant(method = "isBlocking", constant = @Constant(intValue = 5), require = 0)
    private int qolskills$noDelay(int v) { return 0; }
}
