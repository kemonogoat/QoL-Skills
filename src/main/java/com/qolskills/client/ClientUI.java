package com.qolskills.client;

import com.qolskills.QolSkills;
import com.qolskills.CosmeticData;
import com.qolskills.CosmeticSlot;
import com.qolskills.Net;
import com.qolskills.mixin.SlotAccessor;
import com.qolskills.mixin.SlotWrapperAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * UI de la armadura secundaria:
 * - Botón "casquito" (gris oscuro = panel cerrado, gris normal = abierto) dentro de la caja del jugador, arriba a la derecha
 *   (a la altura del botón de Curios, que va arriba a la izquierda).
 * - Panel con los 4 slots de la armadura secundaria pegado a la izquierda del inventario, arriba (como el de Curios).
 * - En cada slot (secundario y de armadura vanilla), estilo Curios: puntito arriba a la derecha = visibilidad.
 * - En los slots secundarios, abajo a la derecha: check gris (efecto activo) / X oscura (efecto negado) /
 *   candado negro no interactuable si el servidor desactiva los efectos (config secondaryArmorGivesEffects=false).
 * Se recoloca cada frame para no tapar botones/slots de otros mods (Curios, etc.) ni el libro de recetas.
 */
public final class ClientUI {
    private static final ResourceLocation INV = ResourceLocation.withDefaultNamespace("textures/gui/container/inventory.png");
    private static final ResourceLocation HELMET = QolSkills.id("helmet");
    private static final ResourceLocation DOT = QolSkills.id("dot");
    private static final ResourceLocation CHECK = QolSkills.id("check");
    private static final ResourceLocation CROSS = QolSkills.id("cross");
    private static final ResourceLocation LOCK = QolSkills.id("lock");
    private static final ResourceLocation SKILLS = QolSkills.id("skills");
    private static final int W = 26, H = 80, B = 10; // panel ancho/alto, tamaño del botón casquito
    private static final int BADGE = 6;                // puntito / check / candado (con sombra)

    private enum Kind { VIS, FX, LOCK }
    private record Badge(int x, int y, Kind kind, int bit) {}

    private static Screen cur;
    private static int px, py, bx, by, sx, sy, lastMx, lastMy;
    private static final List<Badge> badges = new ArrayList<>();

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ClientUI::onBackground);
        NeoForge.EVENT_BUS.addListener(ClientUI::onForeground);
        NeoForge.EVENT_BUS.addListener(ClientUI::onPost);
        NeoForge.EVENT_BUS.addListener(ClientUI::onClick);
        NeoForge.EVENT_BUS.addListener(ClientUI::onItemTooltip);
    }

    private static Slot unwrap(Slot s) {
        return s instanceof SlotWrapperAccessor w ? w.sa$target() : s;
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    /** Busca la primera x libre (hacia fuera del inventario) para una caja w*h. */
    private static int avoid(List<int[]> obs, int x, int y, int w, int h, boolean right) {
        for (int k = 0; k < 32; k++) {
            int[] hit = null;
            for (int[] o : obs)
                if (x < o[0] + o[2] && o[0] < x + w && y < o[1] + o[3] && o[1] < y + h) { hit = o; break; }
            if (hit == null) break;
            x = right ? hit[0] + hit[2] + 1 : hit[0] - w - 1;
        }
        return x;
    }

    // ---------- layout ----------
    private static boolean setup(AbstractContainerScreen<?> s) {
        cur = null;
        badges.clear();
        if (s instanceof CreativeModeInventoryScreen c && !c.isInventoryOpen()) return false;
        List<Slot> ours = new ArrayList<>(4);
        Slot[] vanilla = new Slot[4];
        for (Slot sl : s.getMenu().slots) {
            Slot u = unwrap(sl);
            if (u instanceof CosmeticSlot) ours.add(sl);
            else if (u.container instanceof Inventory && u.getContainerSlot() >= 36 && u.getContainerSlot() <= 39)
                vanilla[39 - u.getContainerSlot()] = sl; // 39 = cabeza ... 36 = pies
        }
        if (ours.size() != 4) return false;

        int left = s.getGuiLeft(), top = s.getGuiTop(), iw = s.getXSize();
        boolean creative = s instanceof CreativeModeInventoryScreen;
        int baseY = top;
        boolean right = s instanceof RecipeUpdateListener r && r.getRecipeBookComponent().isVisible();
        boolean open = CosmeticSlot.shown;

        // obstáculos: widgets de otros mods y slots fuera del GUI principal (p. ej. paneles de Curios)
        List<int[]> obs = new ArrayList<>();
        for (GuiEventListener l : s.children())
            if (l instanceof AbstractWidget wd && wd.visible) obs.add(new int[]{wd.getX(), wd.getY(), wd.getWidth(), wd.getHeight()});
        for (Slot sl : s.getMenu().slots) {
            if (unwrap(sl) instanceof CosmeticSlot || !sl.isActive() || sl.x < -1000) continue;
            int sx = left + sl.x;
            if (sx >= left && sx < left + iw) continue;
            obs.add(new int[]{sx - 1, top + sl.y - 1, 18, 18});
        }

        // casquito: dentro de la caja del jugador, arriba a la derecha (caja: 26..75 x 8..78; en creativo 73..105 x 6..49)
        bx = left + (creative ? 105 : 75) - B - 1;
        by = top + (creative ? 7 : 9);
        // habilidades: justo debajo del casquito
        sx = bx;
        sy = by + B + 2;
        // panel: pegado al inventario, arriba (como el de Curios); si hay otro panel ahi, se aparta
        px = avoid(obs, right ? left + iw + 2 : left - W - 2, baseY, W, H, right);
        py = baseY;

        for (int i = 0; i < 4; i++) {
            SlotAccessor a = (SlotAccessor) ours.get(i);
            a.sa$setX(open ? px + 5 - left : -2000);
            a.sa$setY(open ? py + 5 + i * 18 - top : -2000);
            if (open) {
                int ix = px + 5, iy = py + 5 + i * 18;
                badges.add(new Badge(ix + 11, iy - 1, Kind.VIS, CosmeticData.VIS + i));
                badges.add(new Badge(ix + 11, iy + 11, ClientNet.serverEffects ? Kind.FX : Kind.LOCK, CosmeticData.FX + i));
            }
            Slot v = vanilla[i];
            if (v != null && v.isActive() && v.x > -1000)
                badges.add(new Badge(left + v.x + 11, top + v.y - 1, Kind.VIS, CosmeticData.ORIG + i));
        }
        cur = s;
        return true;
    }

    // ---------- render ----------
    private static void onBackground(ContainerScreenEvent.Render.Background e) {
        if (!setup(e.getContainerScreen())) return;
        GuiGraphics g = e.getGuiGraphics();
        int mx = e.getMouseX(), my = e.getMouseY();
        lastMx = mx;
        lastMy = my;
        if (CosmeticSlot.shown) {
            boolean t = SlotTints.panelTint(g, HudConfig.Element.SECONDARY_PANEL);
            ModernGui.begin(HudConfig.Element.SECONDARY_PANEL);
            panel(g, px, py, W, H);
            for (int i = 0; i < 4; i++) g.blit(INV, px + 4, py + 4 + i * 18, 7, 7, 18, 18); // marco de slot vanilla
            ModernGui.end();
            if (t) g.setColor(1f, 1f, 1f, 1f);
        }
    }

    /** Casquito y puntitos/checks encima de la caja del jugador y de los ítems (el Foreground va trasladado a leftPos/topPos). */
    private static void onForeground(ContainerScreenEvent.Render.Foreground e) {
        AbstractContainerScreen<?> s = e.getContainerScreen();
        if (s != cur) return;
        GuiGraphics g = e.getGuiGraphics();
        int mx = e.getMouseX(), my = e.getMouseY(), left = s.getGuiLeft(), top = s.getGuiTop();
        CosmeticData d = CosmeticData.get(Minecraft.getInstance().player);
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        // casquito: gris oscuro cerrado, gris normal abierto; algo más claro con el ratón encima
        float hc = (CosmeticSlot.shown ? 0.78f : 0.38f) + (in(mx, my, bx, by, B, B) ? 0.18f : 0f);
        g.setColor(hc, hc, hc, 1f);
        g.blitSprite(HELMET, bx - left, by + 1 - top, 9, 7);
        float sc = 0.6f + (in(mx, my, sx, sy, B, B) ? 0.3f : 0f);
        g.setColor(sc, sc * 0.95f, sc * 0.6f, 1f);
        g.blitSprite(SKILLS, sx - left, sy - top, 9, 9);
        for (Badge b : badges) {
            boolean off = d.hidden(b.bit), hover = in(mx, my, b.x, b.y, BADGE, BADGE);
            float k = hover && b.kind != Kind.LOCK ? 1.2f : 1f;   // un poco más claro con el ratón encima
            switch (b.kind) {
                case VIS -> {   // puntito: claro = visible, oscuro = oculto
                    float c = Math.min(1f, (off ? 0.25f : 0.85f) * k);
                    g.setColor(c, c, c, 1f);
                    g.blitSprite(DOT, b.x - left, b.y - top, 5, 5);
                }
                case FX -> {    // check verde = efecto activo, X roja = efecto negado
                    if (off) g.setColor(Math.min(1f, 0.95f * k), 0.25f * k, 0.25f * k, 1f);
                    else g.setColor(0.3f * k, Math.min(1f, 0.85f * k), 0.3f * k, 1f);
                    g.blitSprite(off ? CROSS : CHECK, b.x - left, b.y - top, 6, 6);
                }
                default -> {    // candado negro: el servidor desactiva el efecto (no se puede pulsar)
                    g.setColor(1f, 1f, 1f, 1f);
                    g.blitSprite(LOCK, b.x - left, b.y - 1 - top, 5, 7);
                }
            }
        }
        g.setColor(1f, 1f, 1f, 1f);
        g.pose().popPose();
    }

    /** 9-slice del borde de inventory.png. */
    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.blit(INV, x, y, 0, 0, 4, 4);
        g.blit(INV, x + w - 4, y, 172, 0, 4, 4);
        g.blit(INV, x, y + h - 4, 0, 162, 4, 4);
        g.blit(INV, x + w - 4, y + h - 4, 172, 162, 4, 4);
        g.blit(INV, x + 4, y, w - 8, 4, 4, 0, 1, 4, 256, 256);
        g.blit(INV, x + 4, y + h - 4, w - 8, 4, 4, 162, 1, 4, 256, 256);
        g.blit(INV, x, y + 4, 4, h - 8, 0, 4, 4, 1, 256, 256);
        g.blit(INV, x + w - 4, y + 4, 4, h - 8, 172, 4, 4, 1, 256, 256);
        g.blit(INV, x + 4, y + 4, w - 8, h - 8, 4, 4, 1, 1, 256, 256);
    }

    private static Badge badgeAt(int mx, int my) {
        for (Badge b : badges) if (in(mx, my, b.x, b.y, BADGE, b.kind == Kind.LOCK ? 7 : BADGE)) return b;
        return null;
    }

    private static void onPost(ScreenEvent.Render.Post e) {
        if (e.getScreen() != cur) return;
        int mx = e.getMouseX(), my = e.getMouseY();
        String key = null;
        Badge b = badgeAt(mx, my);
        if (b != null) {
            CosmeticData d = CosmeticData.get(Minecraft.getInstance().player);
            key = switch (b.kind) {
                case VIS -> "visibility";
                case FX -> d.hidden(b.bit) ? "effect.off" : "effect.on";
                case LOCK -> "effect.locked";
            };
        } else if (in(mx, my, bx, by, B, B)) key = "toggle";
        else if (in(mx, my, sx, sy, B, B)) key = "skills.open";
        if (key != null)
            e.getGuiGraphics().renderTooltip(Minecraft.getInstance().font, Component.translatable(QolSkills.MODID + "." + key), mx, my);
    }

    // ---------- input ----------
    private static void onClick(ScreenEvent.MouseButtonPressed.Pre e) {
        if (e.getScreen() != cur || e.getButton() != 0) return;
        int mx = (int) e.getMouseX(), my = (int) e.getMouseY();
        Badge b = badgeAt(mx, my);
        if (b != null) {
            if (b.kind != Kind.LOCK) toggle(b.bit);
            e.setCanceled(true); // nunca coger/soltar el ítem del slot al pulsar el puntito/check/candado
            return;
        }
        if (in(mx, my, sx, sy, B, B)) {
            sound();
            e.setCanceled(true);
            Minecraft.getInstance().setScreen(new SkillsScreen(e.getScreen() instanceof CreativeModeInventoryScreen ? null : SkillsScreen.inventoryBack()));
            return;
        }
        if (in(mx, my, bx, by, B, B)) {
            CosmeticSlot.shown = !CosmeticSlot.shown;
            sound();
            e.setCanceled(true);
            return;
        }
        if (!CosmeticSlot.shown || !in(mx, my, px, py, W, H)) return;
        for (int i = 0; i < 4; i++)
            if (in(mx, my, px + 4, py + 4 + i * 18, 18, 18)) return; // slot: lo maneja vanilla
        e.setCanceled(true); // clic en el fondo del panel: no tirar el ítem del cursor
    }

    /** Si el ratón está sobre un puntito/check/botón propio, no se dibuja el tooltip del ítem debajo (se encimaban). */
    private static void onItemTooltip(RenderTooltipEvent.Pre e) {
        if (cur == null || Minecraft.getInstance().screen != cur || e.getItemStack().isEmpty()) return;
        if (badgeAt(lastMx, lastMy) != null || in(lastMx, lastMy, bx, by, B, B) || in(lastMx, lastMy, sx, sy, B, B))
            e.setCanceled(true);
    }

    private static void toggle(int bit) {
        CosmeticData.get(Minecraft.getInstance().player).toggle(bit); // feedback instantáneo
        PacketDistributor.sendToServer(new Net.Toggle((byte) bit));
        sound();
    }

    private static void sound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
    }
}
