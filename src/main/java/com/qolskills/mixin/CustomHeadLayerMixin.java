package com.qolskills.mixin;

import com.qolskills.CosmeticData;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Cambia la pieza que se dibuja por la visible (cosmética / original / nada). */
@Mixin(CustomHeadLayer.class)
public abstract class CustomHeadLayerMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack sa$visible(LivingEntity e, EquipmentSlot slot, Operation<ItemStack> op) {
        ItemStack st = CosmeticData.visible(e, slot, op.call(e, slot));
        return st.is(com.qolskills.gear.Gear.CANVAS.get()) ? ItemStack.EMPTY : st;   // el cuadro lo dibuja FaceLayer (como cartel)
    }
}
