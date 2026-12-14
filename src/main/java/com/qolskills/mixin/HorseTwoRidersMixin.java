package com.qolskills.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dos jinetes en caballos (y burros, mulas, llamas): el segundo va detrás. */
@Mixin(AbstractHorse.class)
public abstract class HorseTwoRidersMixin extends Entity {
    HorseTwoRidersMixin(net.minecraft.world.entity.EntityType<?> t, net.minecraft.world.level.Level l) { super(t, l); }

    @Override
    protected boolean canAddPassenger(Entity e) { return getPassengers().size() < 2; }

    @Inject(method = "getPassengerAttachmentPoint", at = @At("RETURN"), cancellable = true)
    private void qolskills$back(Entity passenger, EntityDimensions dims, float scale, CallbackInfoReturnable<Vec3> cir) {
        if ((Object) this instanceof Camel) return;
        if (getPassengers().indexOf(passenger) == 1) cir.setReturnValue(cir.getReturnValue().add(0, 0, -0.55 * scale));
    }
}
