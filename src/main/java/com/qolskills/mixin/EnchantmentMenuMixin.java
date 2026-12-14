package com.qolskills.mixin;

import com.qolskills.skills.SkillData;
import com.qolskills.skills.SkillEvents;
import com.qolskills.skills.SkillNode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Magia · Libros: I encantar libros, II opciones de nivel 30, III las de nivel 30 gastan 1 nivel en vez de 3.
 * (Corre en los dos lados: si el cliente lo bloquea ni siquiera manda el clic.)
 */
@Mixin(EnchantmentMenu.class)
public abstract class EnchantmentMenuMixin extends AbstractContainerMenu {
    @Shadow @Final public int[] costs;
    @Unique private int qolskills$cost;

    EnchantmentMenuMixin(MenuType<?> t, int id) { super(t, id); }

    @Inject(method = "clickMenuButton", at = @At("HEAD"), cancellable = true)
    private void qolskills$check(Player p, int id, CallbackInfoReturnable<Boolean> cir) {
        if (id < 0 || id >= costs.length) return;
        qolskills$cost = costs[id];
        SkillNode miss = SkillEvents.enchantBlock(p, getSlot(0).getItem(), costs[id]);
        if (miss != null) {
            if (p.level().isClientSide) SkillEvents.denyAny(p, miss);
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "clickMenuButton", at = @At("RETURN"))
    private void qolskills$refund(Player p, int id, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() || p.level().isClientSide || p.getAbilities().instabuild) return;
        if (id == 2 && qolskills$cost >= 30 && SkillData.get(p).has(SkillNode.BOOK_3)) p.giveExperienceLevels(2);   // pagaste 3, devuelve 2
    }
}
