package com.qolskills.client;

import com.qolskills.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.network.PacketDistributor;

/** Menú de la mascota (shift + clic derecho del dueño), con cajitas modernas. */
public class PetScreen extends Screen {
    private final Net.PetOpen pet;
    private int collar, nameColor;
    private boolean sit;
    private EditBox name;
    private String typed;
    private static final int W = 236, H = 214;

    private PetScreen(Net.PetOpen p) {
        super(Component.translatable("qolskills.pet.title"));
        pet = p;
        collar = p.collar();
        nameColor = p.nameColor();
        typed = p.name();
        sit = p.sit();
    }

    public static void open(Net.PetOpen p) { Minecraft.getInstance().setScreen(new PetScreen(p)); }

    private int left() { return (width - W) / 2; }

    private int top() { return (height - H) / 2; }

    @Override
    protected void init() {
        int x = left() + 8, y = top(), iw = W - 16;
        name = Ui.field(x, y + 30, iw, 16, Component.translatable("qolskills.pet.name"));
        name.setMaxLength(32);
        name.setValue(typed);
        name.setResponder(t -> typed = t);
        addRenderableWidget(name);
        addRenderableWidget(new Ui.Toggle(x, y + 152, iw, 14, Component.translatable("qolskills.pet.sit"), () -> sit, b -> {
            sit = b;
            PacketDistributor.sendToServer(new Net.PetEdit(pet.entity(), sit ? 3 : 4, "", 0, 0));
        }));
        int bw = pet.horse() ? (iw - 8) / 3 : (iw - 4) / 2;
        addRenderableWidget(new Ui.Btn(x, y + 172, bw, 18, Component.translatable("qolskills.pet.save"), this::save).good());
        if (pet.horse())
            addRenderableWidget(new Ui.Btn(x + bw + 4, y + 172, bw, 18, Component.translatable("qolskills.pet.inventory"), () ->
                    PacketDistributor.sendToServer(new Net.PetEdit(pet.entity(), 2, typed, collar, nameColor))));
        addRenderableWidget(new Ui.Btn(x + iw - bw, y + 172, bw, 18, Component.translatable("qolskills.pet.release"), this::confirm).danger());
    }

    private void save() {
        PacketDistributor.sendToServer(new Net.PetEdit(pet.entity(), 0, typed, collar, nameColor));
        onClose();
    }

    private void confirm() {
        var mc = Minecraft.getInstance();
        Screen me = this;
        mc.setScreen(new PetConfirm(false, ok -> {
            if (!ok) { mc.setScreen(me); return; }
            mc.setScreen(new PetConfirm(true, ok2 -> {
                if (ok2) { PacketDistributor.sendToServer(new Net.PetEdit(pet.entity(), 1, "", 0, 0)); mc.setScreen(null); }
                else mc.setScreen(me);
            }));
        }));
    }

    private static int dye(int i) { return DyeColor.byId(i).getTextureDiffuseColor() & 0xFFFFFF; }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) { g.fill(0, 0, width, height, 0x80000000); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g, mx, my, pt);
        int x = left(), y = top();
        Ui.card(g, x, y, W, H, title);
        int ix = x + 8, iw = W - 16;
        g.drawString(font, Component.translatable("qolskills.pet.name"), ix, y + 20, Ui.DIM, false);
        // vida y hambre
        g.drawString(font, Component.translatable("qolskills.pet.health", String.format("%.0f", pet.health()), String.format("%.0f", pet.maxHealth())), ix, y + 52, 0xFFFF7070, false);
        bar(g, ix + 110, y + 53, iw - 110, pet.health() / pet.maxHealth(), 0xFFD83030);
        g.drawString(font, Component.translatable("qolskills.pet.hunger", pet.hunger()), ix, y + 64, 0xFFE0A050, false);
        bar(g, ix + 110, y + 65, iw - 110, pet.hunger() / 20f, 0xFFC8802C);
        // colores
        g.drawString(font, Component.translatable("qolskills.pet.name_color"), ix, y + 94, Ui.DIM, false);
        palette(g, ix, y + 106, colorIndex(), mx, my);
        // vista previa
        String n = typed.isBlank() ? "—" : typed;
        g.fill(ix, y + 135, ix + iw, y + 148, 0x30000000);
        g.drawCenteredString(font, Component.literal(n).withColor(nameColor), x + W / 2, y + 138, 0xFFFFFF);
        super.render(g, mx, my, pt);
    }

    private int colorIndex() {
        for (int i = 0; i < 16; i++) if (dye(i) == nameColor) return i;
        return nameColor == 0xFFFFFF ? 0 : -1;
    }

    private static void bar(GuiGraphics g, int x, int y, int w, float f, int col) {
        g.fill(x - 1, y - 1, x + w + 1, y + 6, 0xC0000000);
        g.fill(x, y, x + w, y + 5, 0xFF1A1A20);
        g.fill(x, y, x + Math.round(w * Math.max(0, Math.min(1, f))), y + 5, col);
    }

    private static int cellX(int x, int i) { return x + i * 13 + (i >= 8 ? 4 : 0); }

    private void palette(GuiGraphics g, int x, int y, int sel, int mx, int my) {
        for (int i = 0; i < 16; i++) {
            int cx = cellX(x, i);
            g.fill(cx, y, cx + 12, y + 12, 0xFF000000 | dye(i));
            if (i == sel) g.renderOutline(cx - 1, y - 1, 14, 14, 0xFFFFFFFF);
            else if (Ui.in(mx, my, cx, y, 12, 12)) g.renderOutline(cx - 1, y - 1, 14, 14, 0x80FFFFFF);
        }
    }

    private int hit(double mx, double my, int y) {
        int x = left() + 8;
        for (int i = 0; i < 16; i++) if (Ui.in(mx, my, cellX(x, i), y, 12, 12)) return i;
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        int y = top();
        int c = hit(mx, my, y + 106);
        if (c >= 0) { nameColor = dye(c); return true; }
        return super.mouseClicked(mx, my, b);
    }

    @Override public boolean isPauseScreen() { return false; }

    /** Confirmación centrada. En la segunda el "Sí" cambia de lado y se activa con retraso (contra el doble clic). */
    static class PetConfirm extends Screen {
        private final boolean second;
        private final java.util.function.Consumer<Boolean> done;
        private int armed;

        PetConfirm(boolean second, java.util.function.Consumer<Boolean> done) {
            super(Component.translatable(second ? "qolskills.pet.very_sure_t" : "qolskills.pet.sure_t"));
            this.second = second;
            this.done = done;
        }

        private Ui.Btn yes;

        @Override
        protected void init() {
            int cx = width / 2, cy = height / 2, bw = 90;
            yes = new Ui.Btn(0, cy + 14, bw, 18, Component.translatable(second ? "qolskills.pet.very_yes" : "qolskills.pet.yes"), () -> done.accept(true)).danger();
            var no = new Ui.Btn(0, cy + 14, bw, 18, Component.translatable("gui.no"), () -> done.accept(false));
            // primera: Sí a la izquierda; segunda: Sí a la derecha (y un poco más abajo)
            if (!second) { yes.setX(cx - bw - 4); no.setX(cx + 4); }
            else { no.setX(cx - bw - 4); yes.setX(cx + 4); yes.setY(cy + 30); }
            addRenderableWidget(yes);
            addRenderableWidget(no);
            armed = second ? 20 : 0;   // 1 s sin poder pulsar el segundo "Sí"
            yes.active = armed == 0;
        }

        @Override
        public void tick() {
            if (armed > 0 && --armed == 0) yes.active = true;
        }

        @Override
        public void renderBackground(GuiGraphics g, int mx, int my, float pt) { g.fill(0, 0, width, height, 0xA0000000); }

        @Override
        public void render(GuiGraphics g, int mx, int my, float pt) {
            renderBackground(g, mx, my, pt);
            int cx = width / 2, cy = height / 2, w = 230;
            Ui.card(g, cx - w / 2, cy - 40, w, second ? 96 : 78, null);
            g.drawCenteredString(font, title.copy().withStyle(s -> s.withBold(second)), cx, cy - 30, second ? 0xFFFF4040 : Ui.TEXT);
            var lines = font.split(Component.translatable("qolskills.pet.release_info"), w - 16);
            int y = cy - 16;
            for (var l : lines) { g.drawCenteredString(font, l, cx, y, Ui.DIM); y += 10; }
            super.render(g, mx, my, pt);
        }

        @Override public boolean isPauseScreen() { return false; }

        @Override public boolean shouldCloseOnEsc() { return true; }

        @Override public void onClose() { done.accept(false); }
    }
}
