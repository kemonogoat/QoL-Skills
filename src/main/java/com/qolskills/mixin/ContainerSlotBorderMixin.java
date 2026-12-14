package com.qolskills.mixin;

import com.qolskills.client.ItemBorders;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class ContainerSlotBorderMixin {
    @Inject(method = "renderSlot", at = @At("HEAD"))
    private void qolskills$border(GuiGraphics g, Slot slot, CallbackInfo ci) {
        com.qolskills.client.SlotTints.draw(g, (AbstractContainerScreen<?>) (Object) this, slot);
        ItemBorders.draw(g, slot.x, slot.y, slot.getItem());
    }
}
