package com.qolskills.mixin;

import com.qolskills.client.HudConfig;
import com.qolskills.client.ModernGui;
import com.qolskills.client.SlotTints;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Color / estilo del fondo de los inventarios (el panel gris), elegido en el engranaje; y títulos que se leen sobre él. */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerPanelTintMixin {
    @Inject(method = "renderBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"))
    private void qolskills$tint(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        SlotTints.panelTint(g, HudConfig.Element.GUI_PANEL);
        ModernGui.begin(HudConfig.Element.GUI_PANEL);
    }

    @Inject(method = "renderBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V", shift = At.Shift.AFTER))
    private void qolskills$untint(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        ModernGui.end();
        g.setColor(1f, 1f, 1f, 1f);
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderLabels(Lnet/minecraft/client/gui/GuiGraphics;II)V"))
    private void qolskills$labels(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        ModernGui.labels(true);
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderLabels(Lnet/minecraft/client/gui/GuiGraphics;II)V", shift = At.Shift.AFTER))
    private void qolskills$labelsEnd(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        ModernGui.labels(false);
    }
}
