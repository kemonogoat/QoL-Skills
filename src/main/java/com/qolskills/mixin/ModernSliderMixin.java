package com.qolskills.mixin;

import com.qolskills.client.Modern;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Deslizadores vanilla en las pantallas de opciones: estilo moderno. */
@Mixin(AbstractSliderButton.class)
public abstract class ModernSliderMixin {
    @Shadow protected double value;

    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void qolskills$modern(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        if (!Modern.active()) return;
        Modern.slider(g, (AbstractWidget) (Object) this, value);
        ci.cancel();
    }
}
