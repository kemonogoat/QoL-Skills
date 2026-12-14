package com.qolskills.mixin;

import com.qolskills.client.HudConfig;
import com.qolskills.client.SlotTints;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Color del fondo de los inventarios (el panel gris/blanco), elegido en el engranaje. */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerPanelTintMixin {
    @Inject(method = "renderBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"))
    private void qolskills$tint(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        SlotTints.panelTint(g, HudConfig.Element.GUI_PANEL);
    }

    @Inject(method = "renderBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V", shift = At.Shift.AFTER))
    private void qolskills$untint(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        g.setColor(1f, 1f, 1f, 1f);
    }
}
