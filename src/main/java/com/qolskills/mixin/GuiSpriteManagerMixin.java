package com.qolskills.mixin;

import com.qolskills.client.ModernGui;
import net.minecraft.client.gui.GuiSpriteManager;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Recuerda qué sprite se va a pintar (para saber si es una pestaña del creativo). */
@Mixin(GuiSpriteManager.class)
public abstract class GuiSpriteManagerMixin {
    @Inject(method = "getSprite", at = @At("HEAD"))
    private void qolskills$sprite(ResourceLocation id, CallbackInfoReturnable<TextureAtlasSprite> cir) {
        ModernGui.sprite(id);
    }
}
