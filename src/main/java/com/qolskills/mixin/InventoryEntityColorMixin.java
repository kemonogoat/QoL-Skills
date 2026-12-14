package com.qolskills.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** El muñeco del inventario no se tiñe con el color del fondo. */
@Mixin(InventoryScreen.class)
public abstract class InventoryEntityColorMixin {
    @Unique private static final float[] qolskills$saved = new float[4];

    @Inject(method = "renderEntityInInventory", at = @At("HEAD"))
    private static void qolskills$white(GuiGraphics g, float x, float y, float scale, Vector3f t, Quaternionf r, Quaternionf cam, LivingEntity e, CallbackInfo ci) {
        float[] c = RenderSystem.getShaderColor();
        System.arraycopy(c, 0, qolskills$saved, 0, 4);
        g.setColor(1f, 1f, 1f, 1f);
    }

    @Inject(method = "renderEntityInInventory", at = @At("RETURN"))
    private static void qolskills$restore(GuiGraphics g, float x, float y, float scale, Vector3f t, Quaternionf r, Quaternionf cam, LivingEntity e, CallbackInfo ci) {
        g.setColor(qolskills$saved[0], qolskills$saved[1], qolskills$saved[2], qolskills$saved[3]);
    }
}
