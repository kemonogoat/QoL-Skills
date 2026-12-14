package com.qolskills.mixin;

import com.qolskills.client.ChatImages;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Arrastrar imágenes o GIF desde el explorador al chat. */
@Mixin(Screen.class)
public abstract class ChatDropMixin {
    @Inject(method = "onFilesDrop", at = @At("HEAD"))
    private void qolskills$drop(List<Path> files, CallbackInfo ci) {
        if ((Object) this instanceof ChatScreen chat) ChatImages.drop(chat, files);
    }
}
