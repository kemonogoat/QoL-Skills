package com.qolskills.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Sustituye la pantalla de "Asignar teclas": fondo oscuro transparente, un desplegable por mod, buscador, y por cada
 * función: tecla (clic para cambiarla), activar/desactivar y restablecer. Desactivada = sin tecla, se ve "-" y en gris.
 * Si la tecla ya la usa otra función, sale un aviso "Usada en: mod: función" (y la tecla queda en rojo).
 */
public class KeysScreen extends Screen {
    private static final int BG = 0xB0101014, CARD = 0x88141418, LINE = 0x40FFFFFF, HOVER = 0x30FFFFFF, TEXT = 0xFFE8E8E8,
            DIM = 0xFF9A9AA0, BAD = 0xFFFF5A5A, GOOD = 0xFF5BD46B, BLUE = 0xFF7C8CFF, OFF = 0xFF55555C;
    private static final int ROW = 20, HEAD = 18;
    private static final Set<String> DISABLED = new HashSet<>();
    private static final Set<String> OPEN = new HashSet<>(Set.of("QoL & Skills"));
    private static final Map<String, JsonObject> PRESETS = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    /** Teclas ya vistas: las de otros mods llegan sin asignar la primera vez que aparecen. */
    private static final Set<String> SEEN = new HashSet<>();
    private static boolean loaded, enforced, hadSeen;
    private boolean presetsOpen, offOpen;
    private int offScroll;
    private EditBox presetName;

    private final Screen parent;
    private EditBox search;
    private KeyMapping waiting;
    private InputConstants.Key pendingMod;
    private double scroll;
    private List<Component> popup;
    private final List<Object[]> rows = new ArrayList<>();   // {tipo, dato, y} : tipo 0 = cabecera (String), 1 = tecla (KeyMapping), 2 = subcategoría (String)

    public KeysScreen(Screen parent) {
        super(Component.translatable("controls.keybinds.title"));
        this.parent = parent;
    }

    // ------------------------------------------------------------ enganche y guardado

    static void hook() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> {
            if (e.getNewScreen() instanceof KeyBindsScreen && !(e.getNewScreen() instanceof Marker))
                e.setNewScreen(new KeysScreen(e.getCurrentScreen()));
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            if (enforced) return;
            enforced = true;
            load();
            boolean ch = false, seen = false;
            for (KeyMapping k : Minecraft.getInstance().options.keyMappings) {
                if (DISABLED.contains(k.getName()) && !k.isUnbound()) { unbind(k); ch = true; }
                if (SEEN.add(k.getName())) {
                    seen = true;
                    String mod = modOf(k.getCategory());
                    // tecla nueva de otro mod (no Minecraft ni este): sin asignar, salvo que ya la hayas cambiado tú
                    if (!mod.equals("Minecraft") && !mod.equals("QoL & Skills") && k.isDefault() && !k.isUnbound()) { unbind(k); ch = true; }
                }
            }
            if (ch) { KeyMapping.resetMapping(); Minecraft.getInstance().options.save(); }
            if (seen || ch) save();
        });
    }

    /** Para abrir la pantalla vanilla desde aquí sin que la volvamos a cambiar. */
    private static final class Marker extends KeyBindsScreen {
        Marker(Screen p) { super(p, Minecraft.getInstance().options); }
    }

    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("qolskills-keys.json"); }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            if (!Files.exists(file())) return;
            JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
            for (var e : o.getAsJsonArray("disabled")) DISABLED.add(e.getAsString());
            if (o.has("seen")) for (var e : o.getAsJsonArray("seen")) SEEN.add(e.getAsString());
            if (o.has("presets")) for (var e : o.getAsJsonObject("presets").entrySet()) PRESETS.put(e.getKey(), e.getValue().getAsJsonObject());
        } catch (Exception ignored) {}
    }

    private static void save() {
        try {
            JsonObject o = new JsonObject();
            JsonArray a = new JsonArray();
            DISABLED.forEach(a::add);
            o.add("disabled", a);
            JsonArray sn = new JsonArray();
            SEEN.forEach(sn::add);
            o.add("seen", sn);
            JsonObject ps = new JsonObject();
            PRESETS.forEach(ps::add);
            o.add("presets", ps);
            Files.writeString(file(), o.toString());
        } catch (Exception ignored) {}
    }

    // ------------------------------------------------------------ presets

    private static void savePreset(String name) {
        JsonObject keys = new JsonObject();
        for (KeyMapping k : Minecraft.getInstance().options.keyMappings) keys.addProperty(k.getName(), k.saveString() + "|" + k.getKeyModifier().name());
        JsonArray dis = new JsonArray();
        DISABLED.forEach(dis::add);
        JsonObject p = new JsonObject();
        p.add("keys", keys);
        p.add("disabled", dis);
        PRESETS.put(name, p);
        save();
    }

    private static void loadPreset(String name) {
        JsonObject p = PRESETS.get(name);
        if (p == null) return;
        JsonObject keys = p.getAsJsonObject("keys");
        for (KeyMapping k : Minecraft.getInstance().options.keyMappings) {
            if (keys == null || !keys.has(k.getName())) continue;
            String[] v = keys.get(k.getName()).getAsString().split("\\|");
            try {
                InputConstants.Key key = InputConstants.getKey(v[0]);
                KeyModifier mod = v.length > 1 ? KeyModifier.valueFromString(v[1]) : KeyModifier.NONE;
                k.setKeyModifierAndCode(mod, key);
                Minecraft.getInstance().options.setKey(k, key);
            } catch (Exception ignored) {}
        }
        DISABLED.clear();
        if (p.has("disabled")) for (var e : p.getAsJsonArray("disabled")) DISABLED.add(e.getAsString());
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
        save();
    }

    private static void unbind(KeyMapping k) {
        k.setKeyModifierAndCode(KeyModifier.NONE, InputConstants.UNKNOWN);
        Minecraft.getInstance().options.setKey(k, InputConstants.UNKNOWN);
    }

    // ------------------------------------------------------------ datos

    private static final Set<String> VANILLA = Set.of("key.categories.movement", "key.categories.gameplay", "key.categories.inventory",
            "key.categories.creative", "key.categories.multiplayer", "key.categories.ui", "key.categories.misc");

    /** Nombre del mod al que pertenece una categoría (por su id dentro de la clave) o "Minecraft". */
    private static String modOf(String cat) {
        if (VANILLA.contains(cat)) return "Minecraft";
        if (cat.contains("qolskills")) return "QoL & Skills";
        String low = cat.toLowerCase(Locale.ROOT);
        String best = null;
        for (var m : ModList.get().getMods())
            if (m.getModId().length() > 2 && low.contains(m.getModId()) && (best == null || m.getModId().length() > best.length())) best = m.getModId();
        if (best != null) {
            String id = best;
            return ModList.get().getModContainerById(id).map(c -> c.getModInfo().getDisplayName()).orElse(id);
        }
        return I18n.get(cat);
    }

    private static List<KeyMapping> conflicts(KeyMapping k) {
        List<KeyMapping> out = new ArrayList<>();
        if (k.isUnbound()) return out;
        for (KeyMapping o : Minecraft.getInstance().options.keyMappings)
            if (o != k && !o.isUnbound() && (k.same(o) || o.same(k))) out.add(o);
        return out;
    }

    private void rebuild() {
        rows.clear();
        String q = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        Map<String, Map<String, List<KeyMapping>>> byMod = new LinkedHashMap<>();
        KeyMapping[] all = Minecraft.getInstance().options.keyMappings.clone();
        java.util.Arrays.sort(all);
        for (KeyMapping k : all) {
            if (DISABLED.contains(k.getName())) continue;   // apagadas: en su menú de abajo a la izquierda
            String mod = modOf(k.getCategory());
            if (!q.isEmpty()) {
                String hay = (I18n.get(k.getName()) + " " + mod + " " + I18n.get(k.getCategory()) + " " + k.getTranslatedKeyMessage().getString()).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            byMod.computeIfAbsent(mod, x -> new LinkedHashMap<>()).computeIfAbsent(k.getCategory(), x -> new ArrayList<>()).add(k);
        }
        List<String> mods = new ArrayList<>(byMod.keySet());
        mods.sort((a, b) -> a.equals("Minecraft") ? -1 : b.equals("Minecraft") ? 1 : a.equals("QoL & Skills") ? -1 : b.equals("QoL & Skills") ? 1 : a.compareToIgnoreCase(b));
        for (String mod : mods) {
            rows.add(new Object[]{0, mod});
            if (!q.isEmpty() || OPEN.contains(mod)) {
                var cats = byMod.get(mod);
                for (var e : cats.entrySet()) {
                    if (cats.size() > 1) rows.add(new Object[]{2, I18n.get(e.getKey())});
                    for (KeyMapping k : e.getValue()) rows.add(new Object[]{1, k});
                }
            }
        }
    }

    private int count(String mod) {
        int n = 0;
        for (KeyMapping k : Minecraft.getInstance().options.keyMappings) if (!DISABLED.contains(k.getName()) && modOf(k.getCategory()).equals(mod)) n++;
        return n;
    }

    // ------------------------------------------------------------ pantalla

    private int lw() { return Math.min(460, width - 20); }

    private int lx() { return (width - lw()) / 2; }

    private int top() { return 46; }

    private int bottom() { return height - 34; }

    @Override
    protected void init() {
        load();
        search = new EditBox(font, width / 2 - 120, 24, 240, 16, Component.translatable("qolskills.keys.search"));
        search.setHint(Component.translatable("qolskills.keys.search").withColor(0xFF66666C));
        search.setResponder(s -> { scroll = 0; rebuild(); });
        search.setBordered(false);
        addRenderableWidget(search);
        presetName = new EditBox(font, 0, 0, 120, 14, Component.translatable("qolskills.keys.preset_name"));
        presetName.setHint(Component.translatable("qolskills.keys.preset_name").withColor(0xFF66666C));
        presetName.setMaxLength(32);
        addWidget(presetName);
        rebuild();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) { g.fill(0, 0, width, height, BG); }

    private int contentH() {
        int h = 0;
        for (Object[] r : rows) h += (int) r[0] == 1 ? ROW : HEAD;
        return h;
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }

    private void button(GuiGraphics g, int x, int y, int w, int h, String label, int text, boolean hov, int accent) {
        g.fill(x, y, x + w, y + h, hov ? 0xFF2C2C36 : 0xFF1C1C22);
        g.fill(x, y + h - 1, x + w, y + h, accent);
        g.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, text);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, 8, TEXT);
        // buscador
        g.fill(width / 2 - 124, 20, width / 2 + 124, 40, 0xC0000000);
        g.fill(width / 2 - 124, 39, width / 2 + 124, 40, search.isFocused() ? BLUE : LINE);
        search.render(g, mx, my, pt);

        int x = lx(), w = lw(), t = top(), b = bottom();
        g.fill(x, t, x + w, b, 0x50000000);
        g.enableScissor(x, t, x + w, b);
        int y = t - (int) scroll;
        List<Component> tip = null;
        boolean modal = popup != null;
        for (Object[] r : rows) {
            int type = (int) r[0], h = type == 1 ? ROW : HEAD;
            if (y + h >= t && y <= b) {
                if (type == 0) {
                    String mod = (String) r[1];
                    boolean open = !search.getValue().isBlank() || OPEN.contains(mod), hov = !modal && in(mx, my, x, y, w, h) && my >= t && my < b;
                    // gris; el desplegado (el que estás usando) en verde apagado
                    g.fill(x, y, x + w, y + h - 1, open ? (hov ? 0x903A6244 : 0x80304E38) : (hov ? 0x70484850 : 0x6030303A));
                    g.fill(x, y + h - 1, x + w, y + h, open ? 0xC06A9A72 : 0x60808088);
                    g.drawString(font, (open ? "▼ " : "▶ ") + mod, x + 6, y + 5, open ? 0xFFC8EACC : 0xFFD0D0D8, false);
                    String c = String.valueOf(count(mod));
                    g.drawString(font, c, x + w - 8 - font.width(c), y + 5, DIM, false);
                } else if (type == 2) {
                    g.drawString(font, (String) r[1], x + 12, y + 6, 0xFF7C7C88, false);
                } else {
                    KeyMapping k = (KeyMapping) r[1];
                    boolean off = DISABLED.contains(k.getName()), wait = waiting == k;
                    List<KeyMapping> cf = off ? List.of() : conflicts(k);
                    boolean rowHov = !modal && in(mx, my, x, y, w, h) && my >= t && my < b;
                    if (rowHov) g.fill(x, y, x + w, y + h, HOVER);
                    g.drawString(font, I18n.get(k.getName()), x + 14, y + 6, off ? OFF : TEXT, false);
                    // tecla
                    int kx = x + w - 168, kw = 110;
                    boolean kh = rowHov && in(mx, my, kx, y + 2, kw, h - 4);
                    String label = wait ? "> " + (pendingMod != null ? pendingMod.getDisplayName().getString() + " + ..." : "...") + " <"
                            : off ? "-" : k.getTranslatedKeyMessage().getString();
                    button(g, kx, y + 2, kw, h - 4, label, wait ? 0xFFFFE070 : off ? OFF : !cf.isEmpty() ? BAD : TEXT, kh && !off, wait ? 0xFFFFE070 : !cf.isEmpty() ? BAD : off ? 0xFF303036 : LINE);
                    if (kh && !cf.isEmpty()) tip = usedIn(cf);
                    // activar / desactivar
                    int tx = kx + kw + 4;
                    boolean th = rowHov && in(mx, my, tx, y + 2, 24, h - 4);
                    button(g, tx, y + 2, 24, h - 4, "✖", th ? BAD : DIM, th, th ? BAD : LINE);
                    if (th) tip = List.of(Component.translatable("qolskills.keys.hide"));
                    // restablecer
                    int rx = tx + 28;
                    boolean rh = rowHov && in(mx, my, rx, y + 2, 24, h - 4), def = k.isDefault() && !off;
                    button(g, rx, y + 2, 24, h - 4, "↺", def ? OFF : TEXT, rh && !def, LINE);
                    if (rh) tip = List.of(Component.translatable("controls.reset"));
                }
            }
            y += h;
        }
        g.disableScissor();
        // barra de scroll
        int ch = contentH(), vh = b - t;
        if (ch > vh) {
            int bh = Math.max(16, vh * vh / ch), by = t + (int) ((vh - bh) * scroll / (ch - vh));
            g.fill(x + w - 3, by, x + w - 1, by + bh, 0x90FFFFFF);
        }
        // abajo
        int bw = 120, by = height - 26;
        button(g, width / 2 - bw - 4, by, bw, 18, I18n.get("controls.resetAll"), TEXT, !modal && in(mx, my, width / 2 - bw - 4, by, bw, 18), BAD);
        button(g, width / 2 + 4, by, bw, 18, I18n.get("gui.done"), TEXT, !modal && in(mx, my, width / 2 + 4, by, bw, 18), GOOD);

        // funciones apagadas (abajo a la izquierda)
        int ob = 150, obx = 6, oby = height - 26;
        button(g, obx, oby, ob, 18, I18n.get("qolskills.keys.hidden", DISABLED.size()) + (offOpen ? " ▴" : " ▾"), DISABLED.isEmpty() ? DIM : TEXT,
                !modal && in(mx, my, obx, oby, ob, 18), offOpen ? 0xFFB07A4A : LINE);
        if (offOpen) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            List<KeyMapping> off = offList();
            int pw = 240, vis = offVisible(off.size()), ph = 8 + Math.max(1, vis) * 16, ppx = obx, ppy = oby - ph - 4;
            g.fill(ppx - 1, ppy - 1, ppx + pw + 1, ppy + ph + 1, 0xFFB07A4A);
            g.fill(ppx, ppy, ppx + pw, ppy + ph, 0xF0141418);
            if (off.isEmpty()) g.drawString(font, I18n.get("qolskills.keys.hidden_none"), ppx + 8, ppy + 8, DIM, false);
            int yy = ppy + 4;
            for (int i = offScroll; i < Math.min(off.size(), offScroll + vis); i++) {
                KeyMapping k = off.get(i);
                String n = font.plainSubstrByWidth(modOf(k.getCategory()) + ": " + I18n.get(k.getName()), pw - 40);
                g.drawString(font, n, ppx + 6, yy + 3, TEXT, false);
                boolean hr = !modal && in(mx, my, ppx + pw - 28, yy, 24, 14);
                button(g, ppx + pw - 28, yy, 24, 14, "↺", hr ? GOOD : TEXT, hr, GOOD);
                if (hr) tip = List.of(Component.translatable("qolskills.keys.restore"));
                yy += 16;
            }
            g.pose().popPose();
        }

        // presets (abajo a la derecha)
        int pbx = width - 110, pby = height - 26;
        button(g, pbx, pby, 104, 18, I18n.get("qolskills.keys.presets") + (presetsOpen ? " ▴" : " ▾"), TEXT,
                !modal && in(mx, my, pbx, pby, 104, 18), presetsOpen ? 0xFF6A9A72 : LINE);
        if (presetsOpen) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            int pw = 200, rows = Math.max(1, PRESETS.size()), ph = 8 + rows * 16 + 24, ppx = width - pw - 6, ppy = pby - ph - 4;
            g.fill(ppx - 1, ppy - 1, ppx + pw + 1, ppy + ph + 1, 0xFF6A9A72);
            g.fill(ppx, ppy, ppx + pw, ppy + ph, 0xF0141418);
            int yy = ppy + 4;
            if (PRESETS.isEmpty()) g.drawString(font, I18n.get("qolskills.keys.no_presets"), ppx + 8, yy + 4, DIM, false);
            for (String n : PRESETS.keySet()) {
                boolean hl = !modal && in(mx, my, ppx + 4, yy, pw - 30, 14), hd = !modal && in(mx, my, ppx + pw - 24, yy, 20, 14);
                button(g, ppx + 4, yy, pw - 30, 14, n, hl ? 0xFFFFFFFF : TEXT, hl, 0xFF6A9A72);
                button(g, ppx + pw - 24, yy, 20, 14, "✖", BAD, hd, BAD);
                if (hl) tip = List.of(Component.translatable("qolskills.keys.load"));
                yy += 16;
            }
            int ey = ppy + ph - 20;
            g.fill(ppx + 4, ey, ppx + 4 + 128, ey + 16, 0xC0000000);
            presetName.setPosition(ppx + 8, ey + 4);
            presetName.setBordered(false);
            presetName.render(g, mx, my, pt);
            button(g, ppx + 136, ey, pw - 140, 16, I18n.get("qolskills.keys.save"), TEXT, !modal && in(mx, my, ppx + 136, ey, pw - 140, 16), GOOD);
            g.pose().popPose();
        }

        if (popup != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            int pw = 40;
            for (Component c : popup) pw = Math.max(pw, font.width(c) + 20);
            int ph = 16 + popup.size() * 11 + 24, px = (width - pw) / 2, py = (height - ph) / 2;
            g.fill(0, 0, width, height, 0x80000000);
            g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, BAD);
            g.fill(px, py, px + pw, py + ph, 0xF0141418);
            for (int i = 0; i < popup.size(); i++) g.drawString(font, popup.get(i), px + 10, py + 8 + i * 11, i == 0 ? BAD : TEXT, false);
            button(g, px + pw / 2 - 30, py + ph - 20, 60, 14, "OK", TEXT, in(mx, my, px + pw / 2 - 30, py + ph - 20, 60, 14), BAD);
            g.pose().popPose();
        } else if (tip != null) g.renderComponentTooltip(font, tip, mx, my);
    }

    private List<KeyMapping> offList() {
        List<KeyMapping> l = new ArrayList<>();
        for (KeyMapping k : Minecraft.getInstance().options.keyMappings) if (DISABLED.contains(k.getName())) l.add(k);
        l.sort(java.util.Comparator.comparing((KeyMapping k) -> modOf(k.getCategory())).thenComparing(k -> I18n.get(k.getName())));
        return l;
    }

    private int offVisible(int n) { return Math.min(n, Math.max(3, (height - 80) / 16)); }

    private static List<Component> usedIn(List<KeyMapping> cf) {
        List<Component> l = new ArrayList<>();
        l.add(Component.translatable("qolskills.keys.used"));
        for (KeyMapping o : cf) l.add(Component.literal(modOf(o.getCategory()) + ": " + I18n.get(o.getName())));
        return l;
    }

    // ------------------------------------------------------------ entrada

    private void bind(KeyMapping k, InputConstants.Key key, KeyModifier mod) {
        k.setKeyModifierAndCode(mod, key);
        Minecraft.getInstance().options.setKey(k, key);
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
        waiting = null;
        pendingMod = null;
        List<KeyMapping> cf = conflicts(k);
        if (!cf.isEmpty()) popup = usedIn(cf);
    }

    private void sound() { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f)); }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (popup != null) { popup = null; sound(); return true; }
        if (waiting != null) {   // un botón del ratón como tecla
            bind(waiting, InputConstants.Type.MOUSE.getOrCreate(button), KeyModifier.NONE);
            return true;
        }
        int ob = 150, obx = 6, oby = height - 26;
        if (in(mx, my, obx, oby, ob, 18)) { offOpen = !offOpen; offScroll = 0; presetsOpen = false; sound(); return true; }
        if (offOpen) {
            List<KeyMapping> off = offList();
            int pw = 240, vis = offVisible(off.size()), ph = 8 + Math.max(1, vis) * 16, ppx = obx, ppy = oby - ph - 4;
            if (in(mx, my, ppx, ppy, pw, ph)) {
                int yy = ppy + 4;
                for (int i = offScroll; i < Math.min(off.size(), offScroll + vis); i++) {
                    if (in(mx, my, ppx + pw - 28, yy, 24, 14)) {   // vuelve a la lista con su tecla por defecto
                        KeyMapping k = off.get(i);
                        DISABLED.remove(k.getName());
                        save();
                        bind(k, k.getDefaultKey(), k.getDefaultKeyModifier());
                        offScroll = Math.max(0, Math.min(offScroll, off.size() - 1 - vis));
                        sound();
                        rebuild();
                        return true;
                    }
                    yy += 16;
                }
                return true;
            }
            offOpen = false;
        }
        int pbx = width - 110, pby = height - 26;
        if (in(mx, my, pbx, pby, 104, 18)) { presetsOpen = !presetsOpen; setFocused(presetsOpen ? presetName : null); sound(); return true; }
        if (presetsOpen) {
            int pw = 200, rows = Math.max(1, PRESETS.size()), ph = 8 + rows * 16 + 24, ppx = width - pw - 6, ppy = pby - ph - 4;
            if (in(mx, my, ppx, ppy, pw, ph)) {
                int yy = ppy + 4;
                for (String n : new ArrayList<>(PRESETS.keySet())) {
                    if (in(mx, my, ppx + 4, yy, pw - 30, 14)) { loadPreset(n); presetName.setValue(n); sound(); rebuild(); return true; }
                    if (in(mx, my, ppx + pw - 24, yy, 20, 14)) { PRESETS.remove(n); save(); sound(); return true; }
                    yy += 16;
                }
                int ey = ppy + ph - 20;
                if (in(mx, my, ppx + 136, ey, pw - 140, 16)) {
                    String n = presetName.getValue().trim();
                    if (!n.isEmpty()) { savePreset(n); sound(); }
                    return true;
                }
                if (in(mx, my, ppx + 4, ey, 128, 16)) { setFocused(presetName); presetName.setFocused(true); return true; }
                return true;
            }
            presetsOpen = false;
        }
        int x = lx(), w = lw(), t = top(), b = bottom();
        int bw = 120, by = height - 26;
        if (in(mx, my, width / 2 - bw - 4, by, bw, 18)) {   // restablecer todo
            for (KeyMapping k : Minecraft.getInstance().options.keyMappings) {
                k.setKeyModifierAndCode(k.getDefaultKeyModifier(), k.getDefaultKey());
                Minecraft.getInstance().options.setKey(k, k.getDefaultKey());
            }
            DISABLED.clear();
            save();
            KeyMapping.resetMapping();
            Minecraft.getInstance().options.save();
            sound();
            rebuild();
            return true;
        }
        if (in(mx, my, width / 2 + 4, by, bw, 18)) { sound(); onClose(); return true; }
        if (in(mx, my, x, t, w, b - t)) {
            int y = t - (int) scroll;
            for (Object[] r : rows) {
                int type = (int) r[0], h = type == 1 ? ROW : HEAD;
                if (my >= y && my < y + h) {
                    if (type == 0) {
                        String mod = (String) r[1];
                        if (!OPEN.remove(mod)) OPEN.add(mod);
                        sound();
                        rebuild();
                    } else if (type == 1) {
                        KeyMapping k = (KeyMapping) r[1];
                        boolean off = DISABLED.contains(k.getName());
                        int kx = x + w - 168, tx = kx + 114, rx = tx + 28;
                        if (in(mx, my, kx, y + 2, 110, h - 4) && !off) { waiting = k; pendingMod = null; sound(); }
                        else if (in(mx, my, tx, y + 2, 24, h - 4)) {   // quitar de la lista: a "funciones apagadas"
                            DISABLED.add(k.getName());
                            unbind(k);
                            KeyMapping.resetMapping();
                            Minecraft.getInstance().options.save();
                            save();
                            sound();
                            rebuild();
                        } else if (in(mx, my, rx, y + 2, 24, h - 4)) {
                            DISABLED.remove(k.getName());
                            save();
                            bind(k, k.getDefaultKey(), k.getDefaultKeyModifier());
                            sound();
                        }
                    }
                    return true;
                }
                y += h;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (offOpen && mx < 250 && my > height / 3) {
            int n = offList().size();
            offScroll = Math.max(0, Math.min(Math.max(0, n - offVisible(n)), offScroll - (int) Math.signum(sy)));
            return true;
        }
        int max = Math.max(0, contentH() - (bottom() - top()));
        scroll = Math.max(0, Math.min(max, scroll - sy * 24));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (popup != null) {
            if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_RETURN) popup = null;
            return true;
        }
        if (waiting != null) {
            InputConstants.Key k = InputConstants.getKey(key, scan);
            if (key == InputConstants.KEY_ESCAPE) { unbind(waiting); KeyMapping.resetMapping(); Minecraft.getInstance().options.save(); waiting = null; return true; }
            if (pendingMod == null && KeyModifier.isKeyCodeModifier(k)) { pendingMod = k; return true; }
            bind(waiting, k, pendingMod != null ? KeyModifier.getKeyModifier(pendingMod) : KeyModifier.NONE);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (waiting != null && pendingMod != null && InputConstants.getKey(key, scan).equals(pendingMod)) {
            bind(waiting, pendingMod, KeyModifier.NONE);   // solo la tecla modificadora
            return true;
        }
        return super.keyReleased(key, scan, mods);
    }

    @Override
    public void onClose() {
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
        Minecraft.getInstance().setScreen(parent);
    }
}
