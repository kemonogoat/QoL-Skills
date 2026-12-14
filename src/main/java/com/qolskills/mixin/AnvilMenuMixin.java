package com.qolskills.mixin;

import com.qolskills.gear.Glints;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Yunque:
 * - Pasivo: ya no dice "¡Demasiado caro!" y la penalización por uso crece más suave (ver SkillEvents).
 * - Nombre con el color elegido; con un nombre ya puesto, solo cambiar el color también vale.
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
    @Shadow private String itemName;
    @Shadow private int repairItemCountCost;
    @Shadow @org.spongepowered.asm.mixin.Final private DataSlot cost;

    protected AnvilMenuMixin(MenuType<?> t, int id, Inventory inv, ContainerLevelAccess a) { super(t, id, inv, a); }

    @ModifyConstant(method = "createResult", constant = @Constant(intValue = 40, ordinal = 2), require = 0)
    private int qolskills$noLimit(int v) { return Integer.MAX_VALUE; }

    @Inject(method = "calculateIncreasedRepairCost", at = @At("HEAD"), cancellable = true, require = 0)
    private static void qolskills$cost(int cur, CallbackInfoReturnable<Integer> cir) { cir.setReturnValue(com.qolskills.skills.SkillEvents.nextRepairCost(cur)); }

    @Inject(method = "createResult", at = @At("TAIL"))
    private void qolskills$color(CallbackInfo ci) {
        Integer col = Glints.nameColor(player);
        if (col == null || itemName == null || itemName.isBlank()) return;
        ItemStack res = resultSlots.getItem(0), left = inputSlots.getItem(0), right = inputSlots.getItem(1);
        if (!res.isEmpty()) {
            if (res.has(DataComponents.CUSTOM_NAME)) res.set(DataComponents.CUSTOM_NAME, Glints.colored(itemName, col));
            return;
        }
        // mismo nombre, solo color: sale con el nombre teñido por 1 nivel
        if (left.isEmpty() || !right.isEmpty() || !left.has(DataComponents.CUSTOM_NAME)) return;
        var cur = left.get(DataComponents.CUSTOM_NAME);
        if (cur == null || !cur.getString().equals(itemName)) return;
        var tc = cur.getStyle().getColor();
        if (tc != null && tc.getValue() == col) return;
        ItemStack out = left.copy();
        out.set(DataComponents.CUSTOM_NAME, Glints.colored(itemName, col));
        resultSlots.setItem(0, out);
        repairItemCountCost = 0;
        cost.set(1);
        broadcastChanges();
    }
}
