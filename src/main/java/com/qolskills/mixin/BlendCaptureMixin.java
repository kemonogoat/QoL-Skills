package com.qolskills.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import com.qolskills.client.HudCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mientras la HUD se dibuja en su textura (HudCache), el alfa se acumula bien (ONE, ONE_MINUS_SRC_ALPHA):
 * así lo semitransparente queda igual que si se dibujara directo en pantalla.
 */
@Mixin(value = GlStateManager.class, remap = false)
public abstract class BlendCaptureMixin {
    @Inject(method = "_blendFunc", at = @At("HEAD"), cancellable = true, remap = false)
    private static void qolskills$func(int src, int dst, CallbackInfo ci) {
        if (!HudCache.capturing) return;
        ci.cancel();
        GlStateManager._blendFuncSeparate(src, dst, 1, 0x0303);
    }

    @ModifyVariable(method = "_blendFuncSeparate", at = @At("HEAD"), ordinal = 2, argsOnly = true, remap = false)
    private static int qolskills$srcA(int v) { return HudCache.capturing ? 1 : v; }

    @ModifyVariable(method = "_blendFuncSeparate", at = @At("HEAD"), ordinal = 3, argsOnly = true, remap = false)
    private static int qolskills$dstA(int v) { return HudCache.capturing ? 0x0303 : v; }
}
