package com.qolskills.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fuego en pantalla más abajo (como Low Fire) para que no tape tanto la vista. */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
    @Inject(method = "renderFire", at = @At("HEAD"))
    private static void qolskills$lowFirePush(Minecraft mc, PoseStack ps, CallbackInfo ci) {
        ps.pushPose();
        ps.translate(0, -0.3, 0);
    }

    @Inject(method = "renderFire", at = @At("RETURN"))
    private static void qolskills$lowFirePop(Minecraft mc, PoseStack ps, CallbackInfo ci) {
        ps.popPose();
    }
}
