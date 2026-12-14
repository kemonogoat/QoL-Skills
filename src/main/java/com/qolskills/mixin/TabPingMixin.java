package com.qolskills.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ping en milisegundos (con color) en vez de las rayitas. */
@Mixin(PlayerTabOverlay.class)
public abstract class TabPingMixin {
    @Inject(method = "renderPingIcon", at = @At("HEAD"), cancellable = true)
    private void qolskills$ping(GuiGraphics g, int width, int x, int y, PlayerInfo info, CallbackInfo ci) {
        ci.cancel();
        int ms = info.getLatency();
        String s = ms < 0 ? "?" : String.valueOf(Math.min(9999, ms));
        int col = ms < 0 ? 0xAAAAAA : ms < 100 ? 0x55FF55 : ms < 250 ? 0xFFFF55 : 0xFF5555;
        var font = Minecraft.getInstance().font;
        float sc = 0.7f;
        g.pose().pushPose();
        g.pose().translate(x + width - 1 - font.width(s) * sc, y + 1.5f, 100);
        g.pose().scale(sc, sc, 1);
        g.drawString(font, s, 0, 0, col, true);
        g.pose().popPose();
    }
}
