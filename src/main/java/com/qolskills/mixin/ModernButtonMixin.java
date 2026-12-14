package com.qolskills.mixin;

import com.qolskills.client.Modern;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Botones vanilla (normales y de ciclo) en las pantallas de opciones: estilo moderno. */
@Mixin(AbstractButton.class)
public abstract class ModernButtonMixin {
    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void qolskills$modern(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        if (!Modern.active()) return;
        Modern.button(g, (AbstractWidget) (Object) this);
        ci.cancel();
    }
}
