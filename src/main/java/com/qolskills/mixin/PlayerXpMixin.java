package com.qolskills.mixin;

import com.qolskills.skills.SkillEvents;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pasivo: pasado el nivel 30 cada nivel pide menos XP. */
@Mixin(Player.class)
public abstract class PlayerXpMixin {
    @Inject(method = "getXpNeededForNextLevel", at = @At("HEAD"), cancellable = true)
    private void qolskills$xp(CallbackInfoReturnable<Integer> cir) {
        Player p = (Player) (Object) this;
        if (p.experienceLevel >= 30) cir.setReturnValue(112 + (p.experienceLevel - 30) * SkillEvents.XP_PER_LEVEL_ABOVE_30);
    }
}
