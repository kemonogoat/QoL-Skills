package com.qolskills.mixin;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Si la cama está rodeada de bloques, apareces/te levantas encima de la propia cama en vez de perder el spawn. */
@Mixin(BedBlock.class)
public abstract class BedStandUpMixin {
    @Inject(method = "findStandUpPosition", at = @At("RETURN"), cancellable = true)
    private static void qolskills$onTop(EntityType<?> type, CollisionGetter level, BlockPos pos, Direction dir, float yaw,
                                        CallbackInfoReturnable<Optional<Vec3>> cir) {
        if (cir.getReturnValue().isEmpty()) cir.setReturnValue(Optional.of(new Vec3(pos.getX() + 0.5, pos.getY() + 0.5625, pos.getZ() + 0.5)));
    }
}
