package com.qolskills.mixin;

import com.qolskills.client.BedClient;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Abrazo: el brazo del lado de quien duerme al lado se estira por encima. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelHugMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void qolskills$hug(LivingEntity e, float a, float b, float c, float d, float f, CallbackInfo ci) {
        int side = BedClient.hugSide(e);
        if (side == 0) return;
        PlayerModel<?> m = (PlayerModel<?>) (Object) this;
        if (side > 0) {
            m.rightArm.zRot = 1.45f; m.rightArm.xRot = -0.15f;
            m.rightSleeve.copyFrom(m.rightArm);
        } else {
            m.leftArm.zRot = -1.45f; m.leftArm.xRot = -0.15f;
            m.leftSleeve.copyFrom(m.leftArm);
        }
    }
}
