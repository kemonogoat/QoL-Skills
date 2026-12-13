package com.qolskills.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.qolskills.Net;
import com.qolskills.skills.Skill;
import com.qolskills.skills.SkillConfig;
import com.qolskills.skills.SkillData;
import com.qolskills.skills.SkillNode;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Árbol de habilidades a pantalla completa: fondo oscuro transparente, el jugador en una cajita en el medio y 4 ramas
 * en diagonal. Se arrastra para mover la cámara y la ruedita hace zoom.
 * - Desbloqueado: color de la rama. Siguiente disponible: grisáceo (al pasar el ratón dice cuánta XP cuesta). Más allá: gris oscuro.
 * - Al desbloquear: destello verde y chispitas de experiencia; luego se queda coloreado.
 */
public class SkillsScreen extends Screen {
    private static final float UNIT = 34f;
    private final Screen back;
    // cámara (se recuerda entre aperturas)
    private static float camX, camY, zoom = 0.6f;
    // inercia al soltar y "gravedad" que te devuelve al árbol si te alejas mucho
    private static float velX, velY;
    private static boolean pulling;
    private static long lastDrag;
    private double pressX, pressY;
    private boolean dragging;

    private static final long[] ANIM = new long[SkillNode.values().length];
    private static final List<Spark> SPARKS = new ArrayList<>();
    private static final Random R = new Random();
    private static long last;

    private static final class Spark {
        float x, y, vx, vy, life, max;   // en unidades del árbol (siguen a la cámara)
        int color;
    }

    public SkillsScreen(Screen back) {
        super(Component.translatable("qolskills.skills.title"));
        this.back = back;
    }

    static void unlocked(long bits) {
        long now = System.currentTimeMillis();
        var mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2f, 0.8f));
        int[] cols = {0xFFC8FF5A, 0xFF7FFF3A, 0xFFF0FF80, 0xFF50E030};
        for (SkillNode n : SkillNode.values()) {
            if ((bits & n.bit()) == 0) continue;
            ANIM[n.ordinal()] = now;
            for (int i = 0; i < 30; i++) {
                Spark s = new Spark();
                double a = R.nextDouble() * Math.PI * 2, v = 1 + R.nextDouble() * 2.2;
                s.x = n.ux;
                s.y = n.uy;
                s.vx = (float) (Math.cos(a) * v);
                s.vy = (float) (Math.sin(a) * v) - 1.2f;
                s.max = s.life = 0.6f + R.nextFloat() * 0.7f;
                s.color = cols[R.nextInt(cols.length)];
                SPARKS.add(s);
            }
        }
    }

    private net.minecraft.client.gui.components.Button hudBtn;

    private static Component hudLabel() {
        return Component.translatable("qolskills.hud.style", Component.translatable(
                HudConfig.style() == HudConfig.Style.ICONS ? "qolskills.hud.icons" : "qolskills.hud.bars"));
    }

    @Override
    protected void init() {
        hudBtn = addWidget(net.minecraft.client.gui.components.Button.builder(hudLabel(), b -> {
            HudConfig.toggleStyle();
            b.setMessage(hudLabel());
        }).bounds(width - 116, height - 24, 110, 18).build());
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void onClose() { Minecraft.getInstance().setScreen(back); }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) { g.fill(0, 0, width, height, 0xB4000000); }

    private float u() { return UNIT * zoom; }

    private float sx(float ux) { return width / 2f + (ux - camX) * u(); }

    private float sy(float uy) { return height / 2f + (uy - camY) * u(); }

    private int at(double mx, double my) {
        for (SkillNode n : SkillNode.values()) if (Math.hypot(mx - sx(n.ux), my - sy(n.uy)) <= n.radius() * u() + 1) return n.ordinal();
        return -1;
    }

    /** Tamaño del "pixel" de los círculos (en px de la GUI). */
    private int px() { return Math.max(2, Math.round(2.2f * zoom)); }

    /** Círculo pixelado: filas de bloques de px x px. */
    private static void disc(GuiGraphics g, float cx, float cy, float r, int px, int col) {
        if (r <= 0) return;
        int n = (int) Math.ceil(r / px);
        int x0 = Math.round(cx / px) * px, y0 = Math.round(cy / px) * px;   // centrado en la rejilla para que encajen
        for (int j = -n; j < n; j++) {
            float yc = (j + 0.5f) * px;
            if (Math.abs(yc) > r) continue;
            int k = Math.round((float) Math.sqrt(r * r - yc * yc) / px);
            if (k <= 0) continue;
            g.fill(x0 - k * px, y0 + j * px, x0 + k * px, y0 + (j + 1) * px, col);
        }
    }

    /** Aro pixelado: borde + relleno. */
    private static void ring(GuiGraphics g, float cx, float cy, float r, int px, int border, int fill) {
        disc(g, cx, cy, r, px, border);
        disc(g, cx, cy, r - px, px, fill);
    }

    private static int gray(int c, float f) {
        int l = (((c >> 16) & 255) + ((c >> 8) & 255) + (c & 255)) / 3;
        return 0xFF000000 | ((int) (l * f) << 16) | ((int) (l * f) << 8) | (int) (l * f);
    }

    /** Línea curva: interpola radio y ángulo; se salta lo que cae dentro de los círculos de los extremos. */
    private void curve(GuiGraphics g, float r0, float a0, float rad0, float r1, float a1, float rad1, int col, int th) {
        float x0 = (float) Math.cos(a0) * r0, y0 = (float) Math.sin(a0) * r0, x1 = (float) Math.cos(a1) * r1, y1 = (float) Math.sin(a1) * r1;
        float len = (float) Math.hypot(x1 - x0, y1 - y0) * u();
        int steps = Math.max(2, (int) (len / th * 2));
        int lx = Integer.MIN_VALUE, ly = Integer.MIN_VALUE;
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps, r = r0 + (r1 - r0) * t, a = a0 + (a1 - a0) * t;
            float ux = (float) Math.cos(a) * r, uy = (float) Math.sin(a) * r;
            if (Math.hypot(ux - x0, uy - y0) < rad0 || Math.hypot(ux - x1, uy - y1) < rad1) continue;
            int x = Math.round(sx(ux) / th) * th, y = Math.round(sy(uy) / th) * th;
            if (x == lx && y == ly) continue;
            lx = x; ly = y;
            g.fill(x - th / 2, y - th / 2, x - th / 2 + th, y - th / 2 + th, col);
        }
    }

    /** Inercia al soltar y atracción de vuelta al punto del árbol más cercano si te alejas mucho. */
    private void camera(float dt) {
        if (dragging || dt <= 0) return;
        float bx = 0, by = 0, best = (float) Math.hypot(camX, camY);
        for (SkillNode n : SkillNode.values()) {
            float dd = (float) Math.hypot(camX - n.ux, camY - n.uy);
            if (dd < best) { best = dd; bx = n.ux; by = n.uy; }
        }
        if (best > 4f) pulling = true;
        if (pulling) {
            if (best < 0.3f) pulling = false;
            velX += (bx - camX) * 14f * dt;
            velY += (by - camY) * 14f * dt;
            float damp = (float) Math.exp(-5f * dt);
            velX *= damp;
            velY *= damp;
        } else {
            float f = (float) Math.exp(-3.2f * dt);   // se frena poco a poco
            velX *= f;
            velY *= f;
        }
        if (Math.abs(velX) < 0.01f && Math.abs(velY) < 0.01f && !pulling) { velX = velY = 0; return; }
        camX = Mth.clamp(camX + velX * dt, -60, 60);
        camY = Mth.clamp(camY + velY * dt, -60, 60);
    }

    /** Línea pixelada (bloques de th x th en la rejilla). */
    private void line(GuiGraphics g, float x0, float y0, float x1, float y1, int col, int th) {
        float d = (float) Math.hypot(x1 - x0, y1 - y0);
        int steps = Math.max(1, (int) (d / th * 2));
        int lx = Integer.MIN_VALUE, ly = Integer.MIN_VALUE;
        for (int i = 0; i <= steps; i++) {
            int x = Math.round((x0 + (x1 - x0) * i / steps) / th) * th, y = Math.round((y0 + (y1 - y0) * i / steps) / th) * th;
            if (x == lx && y == ly) continue;
            lx = x; ly = y;
            g.fill(x - th / 2, y - th / 2, x - th / 2 + th, y - th / 2 + th, col);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        var mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null) return;
        SkillData d = SkillData.get(p);
        long now = System.currentTimeMillis();
        float dt = last == 0 ? 0 : Math.min(0.1f, (now - last) / 1000f);
        last = now;
        int px = px(), th = px;
        float u = u();

        camera(dt);

        // ramas: líneas curvas (interpolando en polares) de borde a borde
        for (SkillNode n : SkillNode.values()) {
            SkillNode par = n.parent();
            float r0 = par == null ? SkillNode.connR() : par.pr, a0 = par == null ? SkillNode.connA(n.branch) : par.pa;
            float rad0 = par == null ? SkillNode.CONN_R : par.radius();
            int col = d.has(n) ? n.branch.color : d.available(n) ? 0xC0909090 : 0x50707070;
            curve(g, r0, a0, rad0, n.pr, n.pa, n.radius(), col, th);
        }

        // círculo central con el jugador
        float ccx = sx(0), ccy = sy(0), cr = SkillNode.CENTER_R * u;
        ring(g, ccx, ccy, cr + px, px, 0xFF4A4A56, 0xFF2A2A34);
        disc(g, ccx, ccy, cr - px, px, 0xE0101014);
        int bw = Math.round(cr * 1.3f), bh = Math.round(cr * 1.7f), bx = Math.round(ccx) - bw / 2, by = Math.round(ccy) - bh / 2;
        int esc = Math.max(10, Math.round(bh * 0.42f));
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, bx, by, bx + bw, by + bh, esc, 0.0625f, mx, my, p);

        // conectores grises pegados al círculo central (solo unen; no son habilidades)
        for (Skill k : Skill.values()) {
            float a = SkillNode.connA(k), cx = sx((float) Math.cos(a) * SkillNode.connR()), cy = sy((float) Math.sin(a) * SkillNode.connR());
            float r = SkillNode.CONN_R * u;
            ring(g, cx, cy, r, px, 0xFF5A5A66, 0xFF2C2C34);
            float is = r * 1.2f / 16f;
            g.pose().pushPose();
            g.pose().translate(cx - 8 * is, cy - 8 * is, 0);
            g.pose().scale(is, is, 1);
            RenderSystem.enableBlend();
            g.setColor(0.55f, 0.55f, 0.6f, 1f);
            g.blitSprite(k.sprite(), 0, 0, 16, 16);
            g.setColor(1f, 1f, 1f, 1f);
            g.pose().popPose();
        }

        // nodos
        int hover = dragging ? -1 : at(mx, my);
        for (SkillNode n : SkillNode.values()) {
            int i = n.ordinal();
            float cx = sx(n.ux), cy = sy(n.uy), r = n.radius() * u;
            if (cx - r > width || cy - r > height || cx + r < 0 || cy + r < 0) continue;
            boolean has = d.has(n), av = d.available(n), hov = hover == i;
            float anim = ANIM[i] == 0 ? 1 : Math.min(1, (now - ANIM[i]) / 900f);
            if (anim < 1) {   // destello verde: aros que se expanden
                int a = (int) ((1 - anim) * 200);
                disc(g, cx, cy, r + (4 + anim * 16) * zoom, px, (a << 24) | 0x40FF40);
                disc(g, cx, cy, r + (2 + anim * 8) * zoom, px, (Math.min(255, a + 40) << 24) | 0x90FF60);
            }
            int border = anim < 1 ? 0xFF60FF60 : has ? (hov ? Bars.mix(n.branch.color, 0xFFFFFFFF, 0.4f) : n.branch.color)
                    : av ? (hov ? 0xFFE0E0E0 : 0xFF8A8A8A) : 0xFF3A3A3A;
            int fill = has ? (0xFF000000 | ((n.branch.color & 0xFEFEFE) >> 1)) : av ? (hov ? 0xFF5A5A5A : 0xFF4A4A4A) : 0xFF1E1E1E;
            ring(g, cx, cy, r, px, border, fill);
            if (has) disc(g, cx - r * 0.25f, cy - r * 0.35f, r * 0.35f, px, 0x18FFFFFF);   // brillo
            float is = r * 1.25f / 16f;   // icono ~ 62 % del diámetro
            g.pose().pushPose();
            g.pose().translate(cx - 8 * is, cy - 8 * is, 0);
            g.pose().scale(is, is, 1);
            if (n.sprite != null) {
                RenderSystem.enableBlend();
                g.blitSprite(com.qolskills.QolSkills.id(n.sprite), 0, 0, 16, 16);
            } else g.renderItem(new ItemStack(n.icon), 0, 0);
            g.pose().popPose();
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            if (!has && !n.root()) disc(g, cx, cy, r - px, px, av ? 0x90383838 : 0xD0161616);   // grisáceo encima del icono
            if (zoom >= 0.5f) {   // número romano abajo a la derecha
                String rs = SkillNode.roman(n.tier);
                float ts = Math.min(1f, zoom);
                g.pose().pushPose();
                g.pose().translate(cx + r * 0.75f, cy + r * 0.75f - 7 * ts, 0);
                g.pose().scale(ts, ts, 1);
                g.drawString(font, rs, -font.width(rs) / 2, 0, has ? 0xFFFFFFFF : 0xFF808080, true);
                g.pose().popPose();
            }
            g.pose().popPose();
        }

        // chispitas de experiencia
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        for (Iterator<Spark> it = SPARKS.iterator(); it.hasNext(); ) {
            Spark s = it.next();
            s.life -= dt;
            if (s.life <= 0) { it.remove(); continue; }
            s.vy += 5 * dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            int a = (int) (255 * Math.min(1, s.life / s.max * 1.5f)), sz = Math.max(1, Math.round((s.life > s.max * 0.5f ? 2 : 1) * Math.max(1, zoom)));
            int spx = Math.round(sx(s.x)), spy = Math.round(sy(s.y));
            g.fill(spx - sz / 2, spy - sz / 2, spx + sz, spy + sz, (a << 24) | (s.color & 0xFFFFFF));
        }
        g.pose().popPose();

        // cabecera
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(0, 0, width, 28, 0x90000000);
        g.drawCenteredString(font, title, width / 2, 5, 0xFFFFFFFF);
        g.drawCenteredString(font, Component.translatable("qolskills.skills.xp", p.experienceLevel), width / 2, 16, 0xFF80FF20);
        g.drawString(font, Component.translatable("qolskills.skills.hint"), 6, height - 12, 0xFF808088, false);
        g.pose().popPose();

        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        hudBtn.render(g, mx, my, pt);
        g.pose().popPose();

        if (hover >= 0 && !hudBtn.isMouseOver(mx, my)) {
            SkillNode n = SkillNode.values()[hover];
            List<Component> tip = new ArrayList<>();
            tip.add(com.qolskills.skills.Requirements.name(n).copy().withColor(n.branch.color & 0xFFFFFF));
            tip.add(Component.translatable(n.key() + ".desc", n.amountText()).withColor(0xAAAAAA));
            if (n.root()) tip.add(Component.translatable("qolskills.skills.default").withColor(0x55FF55));
            else if (d.has(n)) tip.add(Component.translatable("qolskills.skills.owned").withColor(0x55FF55));
            else if (d.available(n)) {
                int c = SkillConfig.cost(n);
                boolean can = p.isCreative() || p.experienceLevel >= c;
                tip.add(Component.translatable("qolskills.skills.cost", c).withColor(can ? 0x80FF80 : 0xFF6060));
            } else tip.add(Component.translatable("qolskills.skills.locked", com.qolskills.skills.Requirements.name(n.parent())).withColor(0x777777));
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            g.renderComponentTooltip(font, tip, mx, my);
            g.pose().popPose();
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (hudBtn != null && hudBtn.mouseClicked(mx, my, button)) return true;
        if (button == 0) { pressX = mx; pressY = my; dragging = false; velX = velY = 0; pulling = false; return true; }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (button == 0) {
            if (!dragging && Math.hypot(mx - pressX, my - pressY) > 3) dragging = true;
            if (dragging) {
                long t = System.currentTimeMillis();
                float el = Math.max(0.004f, Math.min(0.1f, (t - lastDrag) / 1000f));
                lastDrag = t;
                float vx = -(float) dx / u() / el, vy = -(float) dy / u() / el;
                velX = velX * 0.5f + vx * 0.5f;
                velY = velY * 0.5f + vy * 0.5f;
                camX = Mth.clamp(camX - (float) dx / u(), -60, 60);
                camY = Mth.clamp(camY - (float) dy / u(), -60, 60);
            }
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0 && !dragging && !hudBtn.isMouseOver(mx, my)) click(mx, my);
        if (button == 0 && dragging && System.currentTimeMillis() - lastDrag > 80) { velX = velY = 0; }   // soltado quieto: no sigue
        float sp = (float) Math.hypot(velX, velY), maxV = 40f;
        if (sp > maxV) { velX *= maxV / sp; velY *= maxV / sp; }
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        // zoom hacia el cursor: el punto bajo el ratón se queda quieto
        float ux = camX + (float) (mx - width / 2f) / u(), uy = camY + (float) (my - height / 2f) / u();
        zoom = Mth.clamp(zoom * (sy > 0 ? 1.12f : 1 / 1.12f), 0.45f, 2.2f);
        camX = ux - (float) (mx - width / 2f) / u();
        camY = uy - (float) (my - height / 2f) / u();
        return true;
    }

    private void click(double mx, double my) {
        var p = Minecraft.getInstance().player;
        int i = at(mx, my);
        if (p == null || i < 0) return;
        SkillNode n = SkillNode.values()[i];
        SkillData d = SkillData.get(p);
        if (d.available(n) && (p.isCreative() || p.experienceLevel >= SkillConfig.cost(n))) {
            PacketDistributor.sendToServer(new Net.LevelUp((byte) i));
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
        } else Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f));
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (SkillsClient.KEY.matches(key, scan) || Minecraft.getInstance().options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    static Screen inventoryBack() {
        var p = Minecraft.getInstance().player;
        return p == null ? null : new InventoryScreen(p);
    }
}
