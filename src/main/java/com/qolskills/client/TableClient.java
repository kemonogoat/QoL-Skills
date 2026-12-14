package com.qolskills.client;

import com.qolskills.Net;
import com.qolskills.gear.Glints;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** Paneles a la izquierda del yunque (color del nombre) y de la mesa de encantamientos (color del brillo). */
public final class TableClient {
    private static final int PW = ColorPick.W + 10, PH = ColorPick.H + 46;
    private static int nameColor = -1, lastGlint = 0x8A5CF5;

    private TableClient() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (e.getScreen() instanceof AnvilScreen s) anvil(e, s);
            else if (e.getScreen() instanceof EnchantmentScreen s) enchant(e, s);
        });
    }

    private static int px(AbstractContainerScreen<?> s) { return Math.max(2, s.getGuiLeft() - PW - 4); }

    private static void anvil(ScreenEvent.Init.Post e, AnvilScreen s) {
        int x = px(s), y = s.getGuiTop();
        e.addListener(new Panel(x, y, PW, PH, Component.translatable("qolskills.anvil.color")));
        e.addListener(new ColorPick(x + 5, y + 16, nameColor < 0 ? 0xFFFFFF : nameColor, c -> {
            nameColor = c;
            PacketDistributor.sendToServer(new Net.TableColor(0, c));
        }));
        e.addListener(new Ui.Btn(x + 5, y + 16 + ColorPick.H + 6, ColorPick.W, 14, Component.translatable("qolskills.anvil.no_color"), () -> {
            nameColor = -1;
            PacketDistributor.sendToServer(new Net.TableColor(0, -1));
        }));
        if (nameColor >= 0) PacketDistributor.sendToServer(new Net.TableColor(0, nameColor));
    }

    private static void enchant(ScreenEvent.Init.Post e, EnchantmentScreen s) {
        int x = px(s), y = s.getGuiTop();
        e.addListener(new Panel(x, y, PW, PH + 4, Component.translatable("qolskills.glint.title")));
        ColorPick pick = new ColorPick(x + 5, y + 16, lastGlint, c -> lastGlint = c);
        e.addListener(pick);
        int by = y + 16 + ColorPick.H + 6;
        e.addListener(new Ui.Btn(x + 5, by, ColorPick.W, 14, Component.translatable("qolskills.glint.apply"), () -> {
            lastGlint = pick.rgb();
            PacketDistributor.sendToServer(new Net.TableColor(1, lastGlint));
        }).good());
        e.addListener(new Ui.Btn(x + 5, by + 16, ColorPick.W, 14, Component.translatable("qolskills.glint.reset"), () ->
                PacketDistributor.sendToServer(new Net.TableColor(1, -1))));
    }

    /** Fondo con título (widget sin interacción, se añade antes que los demás para quedar debajo). */
    private static final class Panel extends net.minecraft.client.gui.components.AbstractWidget {
        Panel(int x, int y, int w, int h, Component t) { super(x, y, w, h, t); active = false; }

        @Override
        protected void renderWidget(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
            ColorPick.panel(g, getX(), getY(), width, height, getMessage());
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.screen instanceof EnchantmentScreen es) {
                var st = es.getMenu().getSlot(0).getItem();
                int c = Glints.color(st);
                if (!st.isEmpty() && !Glints.enchanted(st)) g.drawWordWrap(mc.font, Component.translatable("qolskills.glint.need"), getX() + 5, getY() + height - 2, width - 8, 0xFFFF8080);
                else if (c >= 0) g.fill(getX() + width - 12, getY() + 4, getX() + width - 4, getY() + 12, 0xFF000000 | c);
            }
        }

        @Override public boolean mouseClicked(double mx, double my, int b) { return false; }

        @Override protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput n) {}
    }
}
