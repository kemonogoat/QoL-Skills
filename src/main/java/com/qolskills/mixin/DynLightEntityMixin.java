package com.qolskills.mixin;

import com.qolskills.client.DynLights;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Luz dinámica también en las entidades (y en la mano en primera persona). */
@Mixin(EntityRenderer.class)
public abstract class DynLightEntityMixin {
    @Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true)
    private void qolskills$dyn(Entity e, float pt, CallbackInfoReturnable<Integer> cir) {
        int v = cir.getReturnValueI(), n = DynLights.apply(v, BlockPos.containing(e.getLightProbePosition(pt)));
        if (n != v) cir.setReturnValue(n);
    }
}
