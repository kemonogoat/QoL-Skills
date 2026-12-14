package com.qolskills.mixin;

import com.qolskills.client.SoundEditorScreen;
import com.qolskills.client.SoundTweaks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Música y sonidos: abajo, el editor de sonidos (volumen de cada sonido) y un botón para dejarlos todos como estaban. */
@Mixin(SoundOptionsScreen.class)
public abstract class SoundOptionsMixin extends OptionsSubScreen {
    protected SoundOptionsMixin(Screen back, Options o, Component t) { super(back, o, t); }

    @Inject(method = "addOptions", at = @At("TAIL"))
    private void qolskills$editor(CallbackInfo ci) {
        SoundTweaks.snapshot();   // los últimos sonidos de antes de abrir esta pestaña
        Screen self = this;
        list.addSmall(
                Button.builder(Component.translatable("qolskills.sounds.editor"), b -> Minecraft.getInstance().setScreen(new SoundEditorScreen(self))).build(),
                Button.builder(Component.translatable("qolskills.sounds.reset_all"), b -> SoundTweaks.resetAll()).build());
    }
}
