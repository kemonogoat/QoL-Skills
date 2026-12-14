package com.qolskills.mixin;

import com.qolskills.sleep.Sleep;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** La noche no se salta de golpe: la acelera Sleep, así que vanilla nunca ve a nadie "dormido del todo". */
@Mixin(Player.class)
public abstract class PlayerSleepMixin {
    @Inject(method = "isSleepingLongEnough", at = @At("HEAD"), cancellable = true)
    private void qolskills$noSkip(CallbackInfoReturnable<Boolean> cir) {
        Player p = (Player) (Object) this;
        if (!p.level().isClientSide && Sleep.handles(p.level())) cir.setReturnValue(false);
    }
}
