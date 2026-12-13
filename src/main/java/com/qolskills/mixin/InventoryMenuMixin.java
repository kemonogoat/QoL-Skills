package com.qolskills.mixin;

import com.qolskills.CosmeticSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InventoryMenu.class)
public abstract class InventoryMenuMixin {
    /** Añade los 4 slots cosméticos al final del menú (solo al InventoryMenu vanilla, no a subclases de otros mods). */
    @Inject(method = "<init>", at = @At("TAIL"))
    private void sa$addSlots(Inventory inv, boolean active, Player owner, CallbackInfo ci) {
        if ((Object) this.getClass() != InventoryMenu.class) return;
        AbstractContainerMenuAccessor acc = (AbstractContainerMenuAccessor) this;
        for (int i = 0; i < 4; i++) acc.sa$addSlot(new CosmeticSlot(owner, i));
    }

    /** Shift-click desde un slot cosmético -> inventario (no a la armadura real). */
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void sa$quickMove(Player p, int index, CallbackInfoReturnable<ItemStack> cir) {
        Slot s = ((AbstractContainerMenu) (Object) this).slots.get(index);
        if (!(s instanceof CosmeticSlot) || !s.hasItem()) return;
        ItemStack st = s.getItem();
        ItemStack copy = st.copy();
        if (!((AbstractContainerMenuAccessor) this).sa$move(st, 9, 45, false)) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
        if (st.isEmpty()) s.set(ItemStack.EMPTY); else s.setChanged();
        cir.setReturnValue(copy);
    }
}
