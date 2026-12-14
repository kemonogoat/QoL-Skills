package com.qolskills.mixin;

import com.qolskills.gear.Tiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Calidad delante del nombre. */
@Mixin(ItemStack.class)
public abstract class ItemStackNameMixin {
    @Inject(method = "getHoverName", at = @At("RETURN"), cancellable = true)
    private void qolskills$tier(CallbackInfoReturnable<Component> cir) {
        cir.setReturnValue(Tiers.name((ItemStack) (Object) this, cir.getReturnValue()));
    }
}
