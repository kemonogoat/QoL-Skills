package com.qolskills.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.world.inventory.RecipeBookType;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Sin botón del libro de recetas (inventario, mesa, hornos...): para eso está JEI. El libro queda siempre cerrado. */
final class NoRecipeBook {
    private NoRecipeBook() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Pre e) -> {
            var o = Minecraft.getInstance().options;
            if (o.tutorialStep != net.minecraft.client.tutorial.TutorialSteps.NONE) o.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
            if (!(e.getScreen() instanceof RecipeUpdateListener)) return;
            var p = Minecraft.getInstance().player;
            if (p != null) for (RecipeBookType t : RecipeBookType.values()) p.getRecipeBook().setOpen(t, false);
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (!(e.getScreen() instanceof RecipeUpdateListener)) return;
            for (var w : java.util.List.copyOf(e.getListenersList()))
                if (w instanceof ImageButton b && ((com.qolskills.mixin.ImageButtonAccessor) b).qolskills$sprites() == RecipeBookComponent.RECIPE_BUTTON_SPRITES)
                    e.removeListener(b);
        });
    }
}
