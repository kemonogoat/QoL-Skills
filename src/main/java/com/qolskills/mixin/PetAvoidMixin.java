package com.qolskills.mixin;

import com.qolskills.pets.Pets;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Las mascotas no huyen de los jugadores (zorros, conejos, ocelotes...). Al liberarlas vuelven a huir. */
@Mixin(AvoidEntityGoal.class)
public abstract class PetAvoidMixin {
    @Shadow @Final protected PathfinderMob mob;
    @Shadow @Final protected Class<?> avoidClass;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void qolskills$tame(CallbackInfoReturnable<Boolean> cir) {
        if (avoidClass.isAssignableFrom(Player.class) && Pets.isPet(mob)) cir.setReturnValue(false);
    }
}
