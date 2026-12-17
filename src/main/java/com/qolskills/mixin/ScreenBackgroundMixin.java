package com.qolskills.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Inventarios dentro del mundo: sin oscurecer ni desenfocar lo de detrás. */
@Mixin(Screen.class)
public abstract class ScreenBackgroundMixin {
    private boolean qolskills$clear() {
        return (Object) this instanceof AbstractContainerScreen<?> && Minecraft.getInstance().level != null;
    }

    @Inject(method = "renderTransparentBackground", at = @At("HEAD"), cancellable = true)
    private void qolskills$noDark(GuiGraphics g, CallbackInfo ci) {
        if (qolskills$clear()) ci.cancel();
    }

    @Inject(method = "renderBlurredBackground", at = @At("HEAD"), cancellable = true)
    private void qolskills$noBlur(float pt, CallbackInfo ci) {
        if (qolskills$clear()) ci.cancel();
    }
}
