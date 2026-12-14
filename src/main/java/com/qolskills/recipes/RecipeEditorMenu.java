package com.qolskills.recipes;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Rejilla 3x3 + resultado para crear recetas (los ítems vuelven al inventario al cerrar). */
public class RecipeEditorMenu extends AbstractContainerMenu {
    public final Container grid;

    public RecipeEditorMenu(int id, Inventory inv) { this(id, inv, new SimpleContainer(10)); }

    public RecipeEditorMenu(int id, Inventory inv, Container grid) {
        super(RecipeEdits.MENU.get(), id);
        this.grid = grid;
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++) addSlot(new Slot(grid, r * 3 + c, 30 + c * 18, 17 + r * 18));
        addSlot(new Slot(grid, 9, 124, 35));
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, 84 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 142));
    }

    @Override
    public ItemStack quickMoveStack(Player p, int i) {
        Slot s = slots.get(i);
        if (!s.hasItem()) return ItemStack.EMPTY;
        ItemStack st = s.getItem(), copy = st.copy();
        if (i < 10) { if (!moveItemStackTo(st, 10, slots.size(), true)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(st, 0, 9, false)) return ItemStack.EMPTY;
        if (st.isEmpty()) s.set(ItemStack.EMPTY);
        else s.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player p) { return p.hasPermissions(2); }

    @Override
    public void removed(Player p) {
        super.removed(p);
        clearContainer(p, grid);
    }
}
