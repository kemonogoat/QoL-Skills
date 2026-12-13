package com.qolskills.mixin;

import com.qolskills.CosmeticData;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Cambia la pieza que se dibuja por la visible (cosmética / original / nada). */
@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin {
    // NeoForge 1.21.1 tiene 2 renderArmorPiece: el de 6 parametros (deprecado, solo delega) y el de 12, que es el que llama a getItemBySlot.
    // Con solo el nombre, Mixin elegia el de 6 y fallaba ("0/1 succeeded" -> crash al abrir el juego). Se fija la firma del de 12.
    @WrapOperation(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack sa$visible(LivingEntity e, EquipmentSlot slot, Operation<ItemStack> op) {
        return CosmeticData.visible(e, slot, op.call(e, slot));
    }
}
