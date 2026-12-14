package com.qolskills.mixin;

import com.qolskills.client.HudConfig;
import com.qolskills.client.SlotTints;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Creativo: las flechitas de cambiar de página también llevan el color del fondo. */
@Mixin(AbstractButton.class)
public abstract class CreativeArrowTintMixin {
    @Inject(method = "renderWidget", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"))
    private void qolskills$tint(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        if (Minecraft.getInstance().screen instanceof CreativeModeInventoryScreen && ((Object) this).getClass() == Button.class)
            SlotTints.panelTint(g, HudConfig.Element.GUI_PANEL);
    }
}
