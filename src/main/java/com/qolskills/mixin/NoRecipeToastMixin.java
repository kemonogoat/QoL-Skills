package com.qolskills.mixin;

import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sin avisos de "receta nueva" ni del tutorial: para eso está JEI. Los de logros (y los del sistema) siguen. */
@Mixin(ToastComponent.class)
public abstract class NoRecipeToastMixin {
    @Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
    private void qolskills$skip(Toast t, CallbackInfo ci) {
        if (t instanceof RecipeToast || t instanceof TutorialToast) ci.cancel();
    }
}
