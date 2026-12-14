package com.qolskills.mixin;

import com.qolskills.client.ItemBorders;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiHotbarBorderMixin {
    @Inject(method = "renderSlot", at = @At("HEAD"))
    private void qolskills$border(GuiGraphics g, int x, int y, DeltaTracker dt, Player p, ItemStack st, int seed, CallbackInfo ci) {
        ItemBorders.draw(g, x, y, st);
    }
}
