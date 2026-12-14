package com.qolskills.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Creativo: el color del fondo tiñe la pestaña, pero el icono (el objeto) se ve con sus colores de siempre. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeTabIconMixin {
    @Unique private final float[] qolskills$color = new float[4];

    @Inject(method = "renderTabButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;renderItem(Lnet/minecraft/world/item/ItemStack;II)V"))
    private void qolskills$white(GuiGraphics g, CreativeModeTab tab, CallbackInfo ci) {
        System.arraycopy(RenderSystem.getShaderColor(), 0, qolskills$color, 0, 4);
        g.setColor(1f, 1f, 1f, 1f);
    }

    @Inject(method = "renderTabButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V", shift = At.Shift.AFTER))
    private void qolskills$back(GuiGraphics g, CreativeModeTab tab, CallbackInfo ci) {
        g.setColor(qolskills$color[0], qolskills$color[1], qolskills$color[2], qolskills$color[3]);
    }
}
