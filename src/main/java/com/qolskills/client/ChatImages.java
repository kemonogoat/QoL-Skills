package com.qolskills.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/**
 * Imágenes en el chat: Ctrl+V con una imagen en el portapapeles la sube y pone [img:...] en el mensaje; al enviarlo
 * los demás ven [imagen] y al hacer clic se abre en grande.
 */
public final class ChatImages {
    private static boolean busy;

    private ChatImages() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre e) -> {
            if (!(e.getScreen() instanceof ChatScreen chat) || e.getKeyCode() != GLFW.GLFW_KEY_V || !Screen.hasControlDown() || busy) return;
            String text = Clipboard.text();
            if (text != null && !text.isBlank() && !Clipboard.imageRef(text)) return;   // texto normal: se pega como siempre
            e.setCanceled(true);
            busy = true;
            Util.ioPool().execute(() -> {
                byte[] raw = Clipboard.image(text);
                Minecraft.getInstance().execute(() -> {
                    busy = false;
                    if (raw == null) return;
                    try {
                        String hash = CanvasClient.upload(-1, raw);
                        if (Minecraft.getInstance().screen == chat) ((com.qolskills.mixin.ChatScreenAccessor) chat).qolskills$input().insertText("[img:" + hash.substring(0, 16) + "] ");
                    } catch (Exception ex) {
                        Minecraft.getInstance().gui.getChat().addMessage(Component.translatable("qolskills.canvas.bad"));
                    }
                });
            });
        });
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent e) -> e.getDispatcher().register(Commands.literal("qolimg")
                .then(Commands.argument("hash", StringArgumentType.word()).executes(c -> {
                    String h = StringArgumentType.getString(c, "hash");
                    if (h.matches("[0-9a-f]{40}")) Minecraft.getInstance().tell(() -> Minecraft.getInstance().setScreen(new Viewer(h, Minecraft.getInstance().screen)));
                    return 1;
                }))));
    }

    /** Archivos soltados sobre el chat: cada imagen se sube y se añade al mensaje. */
    public static void drop(ChatScreen chat, java.util.List<java.nio.file.Path> files) {
        for (java.nio.file.Path p : files) {
            java.io.File f = Clipboard.file(p.toString());
            if (f == null) continue;
            Util.ioPool().execute(() -> {
                byte[] raw;
                try { raw = java.nio.file.Files.readAllBytes(f.toPath()); } catch (Exception e) { return; }
                Minecraft.getInstance().execute(() -> {
                    try {
                        String hash = CanvasClient.upload(-1, raw);
                        if (Minecraft.getInstance().screen == chat) ((com.qolskills.mixin.ChatScreenAccessor) chat).qolskills$input().insertText("[img:" + hash.substring(0, 16) + "] ");
                    } catch (Exception ex) {
                        Minecraft.getInstance().gui.getChat().addMessage(Component.translatable("qolskills.canvas.bad"));
                    }
                });
            });
        }
    }

    /** Visor: la imagen ajustada al 85 % de la pantalla; clic o Esc para cerrar. */
    static class Viewer extends Screen {
        private final String hash;
        private final Screen back;

        Viewer(String hash, Screen back) {
            super(Component.translatable("qolskills.chat.image"));
            this.hash = hash;
            this.back = back instanceof ChatScreen ? null : back;
        }

        @Override
        public void renderBackground(GuiGraphics g, int mx, int my, float pt) { g.fill(0, 0, width, height, 0xD0000000); }

        @Override
        public void render(GuiGraphics g, int mx, int my, float pt) {
            renderBackground(g, mx, my, pt);
            CanvasClient.Full f = CanvasClient.full(hash);
            if (f == null) {
                g.drawCenteredString(font, Component.translatable("qolskills.chat.image.loading"), width / 2, height / 2 - 4, Ui.DIM);
                return;
            }
            float sc = Math.min(width * 0.85f / f.w(), height * 0.85f / f.h());
            int w = Math.max(1, Math.round(f.w() * sc)), h = Math.max(1, Math.round(f.h() * sc));
            int x = (width - w) / 2, y = (height - h) / 2;
            g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0x60FFFFFF);
            g.blit(f.tex(), x, y, w, h, 0, 0, 1, 1, 1, 1);
            g.drawCenteredString(font, Component.translatable("qolskills.chat.image.close"), width / 2, y + h + 6, Ui.DIM);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int b) { onClose(); return true; }

        @Override
        public void onClose() { Minecraft.getInstance().setScreen(back); }

        @Override public boolean isPauseScreen() { return false; }
    }
}
