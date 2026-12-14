package com.qolskills.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Paquetes de recursos: "Hecho" pasa a ser "Aplicar" y solo ese botón recarga los recursos. Salir con Esc (o con el
 * botón de atrás) no aplica nada ni recarga: vuelve a la pantalla de antes tal cual.
 */
@Mixin(PackSelectionScreen.class)
public abstract class PackApplyMixin extends Screen {
    @Shadow @Final private Path packDir;
    @Shadow private void closeWatcher() {}
    @Unique private boolean qolskills$apply;
    @Unique private Screen qolskills$back;

    protected PackApplyMixin(Component t) { super(t); }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void qolskills$remember(PackRepository r, Consumer<PackRepository> out, Path dir, Component t, CallbackInfo ci) {
        qolskills$back = Minecraft.getInstance().screen;
    }

    @Unique
    private boolean qolskills$resources() { return packDir != null && packDir.equals(Minecraft.getInstance().getResourcePackDirectory()); }

    @WrapOperation(method = "init", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/gui/components/Button;builder(Lnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/components/Button$OnPress;)Lnet/minecraft/client/gui/components/Button$Builder;"))
    private Button.Builder qolskills$applyButton(Component label, Button.OnPress press, Operation<Button.Builder> op) {
        if (!qolskills$resources()) return op.call(label, press);
        Button.OnPress apply = b -> { qolskills$apply = true; press.onPress(b); };
        return op.call(Component.translatable("qolskills.packs.apply"), apply);
    }

    @Inject(method = "onClose", at = @At("HEAD"), cancellable = true)
    private void qolskills$cancel(CallbackInfo ci) {
        if (!qolskills$resources() || qolskills$apply) return;
        ci.cancel();
        closeWatcher();
        Minecraft.getInstance().setScreen(qolskills$back);
    }
}
