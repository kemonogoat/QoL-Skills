package com.qolskills.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.qolskills.QolSkills;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/**
 * HUD de supervivencia ordenada (sustituye vida, armadura, comida, aire y experiencia):
 * <pre>
 *   armadura   [fila 2]                [fila 2]   aire (solo si falta)
 *   vida       [fila 1]                [fila 1]   comida
 *   ─────────────────── stamina ───────────────────
 *   ═══════════════ experiencia (nivel dentro) ═════
 *   [              barra rápida                   ]
 * </pre>
 * Dos estilos (config o botón en la pantalla de habilidades):
 * - ICONS: icono por icono como vanilla; lo que pasa de 20 (vida, absorción, armadura) se pinta encima en otro color,
 *   así nunca ocupa más de una fila (como Overflowing Bars).
 * - MODERN: barras que se llenan (mismas capas de color), barra rápida plana del tamaño vanilla y todo más compacto.
 */
public final class Bars {
    /** Colores de las capas 2, 3, 4... (la 1 es la vanilla). */
    private static final int[] LAYER = {0xFFFF8C1A, 0xFFFFE030, 0xFF50E050, 0xFF40D8FF, 0xFF5070FF, 0xFFB050FF, 0xFFFF60C0, 0xFFFFFFFF};
    private static final int[] ABS_LAYER = {0xFFFFF080, 0xFFFFB0F0, 0xFFB0FFF0, 0xFFFFFFFF};

    private static final ResourceLocation HEART_W = QolSkills.id("hud/heart_full"), HEART_W_HALF = QolSkills.id("hud/heart_half");
    private static final ResourceLocation ARMOR_W = QolSkills.id("hud/armor_full"), ARMOR_W_HALF = QolSkills.id("hud/armor_half");
    private static final ResourceLocation ARMOR_EMPTY = mc("hud/armor_empty"), ARMOR_HALF = mc("hud/armor_half"), ARMOR_FULL = mc("hud/armor_full");
    private static final ResourceLocation AIR = mc("hud/air"), AIR_BURST = mc("hud/air_bursting");
    private static final ResourceLocation XP_BG = mc("hud/experience_bar_background"), XP_FG = mc("hud/experience_bar_progress"),
            XP_GRAY = QolSkills.id("hud/xp_progress_gray");

    private static final RandomSource RAND = RandomSource.create();
    private static int lastHp = -1;
    private static long blinkUntil;

    private Bars() {}

    private static ResourceLocation mc(String p) { return ResourceLocation.withDefaultNamespace(p); }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Bars::layer);
    }

    private static boolean survival(Minecraft mc) {
        return mc.player != null && mc.gameMode != null && mc.gameMode.canHurtPlayer() && !mc.player.isSpectator();
    }

    private static void layer(RenderGuiLayerEvent.Pre e) {
        var n = e.getName();
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = e.getGuiGraphics();
        if (mc.options.hideGui) {   // F1: nada de la HUD
            if (n.equals(VanillaGuiLayers.HOTBAR) || n.equals(VanillaGuiLayers.PLAYER_HEALTH) || n.equals(VanillaGuiLayers.FOOD_LEVEL)
                    || n.equals(VanillaGuiLayers.EXPERIENCE_BAR) || n.equals(VanillaGuiLayers.ARMOR_LEVEL) || n.equals(VanillaGuiLayers.AIR_LEVEL)
                    || n.equals(VanillaGuiLayers.EXPERIENCE_LEVEL)) e.setCanceled(true);
            return;
        }
        if (bars() && mc.player != null && !mc.player.isSpectator()) {   // modo barras: todo junto, con caché de FPS
            if (n.equals(VanillaGuiLayers.HOTBAR)) {
                e.setCanceled(true);
                var dt = e.getPartialTick();
                HudCache.render(g, HudConfig.fps(), () -> {
                    hotbar(g, mc, dt);
                    bottom(g, mc, dt.getGameTimeDeltaPartialTick(false));
                    if (survival(mc)) { left(g, mc); right(g, mc); }
                });
                heights(mc);
            } else if (n.equals(VanillaGuiLayers.PLAYER_HEALTH) || n.equals(VanillaGuiLayers.FOOD_LEVEL) || n.equals(VanillaGuiLayers.EXPERIENCE_BAR)
                    || n.equals(VanillaGuiLayers.ARMOR_LEVEL) || n.equals(VanillaGuiLayers.AIR_LEVEL) || n.equals(VanillaGuiLayers.EXPERIENCE_LEVEL)) {
                e.setCanceled(true);
            }
            return;
        }
        if (n.equals(VanillaGuiLayers.PLAYER_HEALTH)) {
            e.setCanceled(true);
            if (survival(mc)) left(g, mc);
        } else if (n.equals(VanillaGuiLayers.FOOD_LEVEL)) {
            e.setCanceled(true);
            if (survival(mc)) right(g, mc);
        } else if (n.equals(VanillaGuiLayers.EXPERIENCE_BAR)) {
            e.setCanceled(true);
            bottom(g, mc, e.getPartialTick().getGameTimeDeltaPartialTick(false));
        } else if (n.equals(VanillaGuiLayers.ARMOR_LEVEL) || n.equals(VanillaGuiLayers.AIR_LEVEL) || n.equals(VanillaGuiLayers.EXPERIENCE_LEVEL)) {
            e.setCanceled(true);
        }
    }

    // ------------------------------------------------------------ geometría

    /**
     * Filas de 9 px (iconos vanilla en ICONS; barra con marco en BARS), separadas 1 px entre sí y de la línea de stamina,
     * que va pegada (1 px) encima de la experiencia.
     */
    private static int row1(GuiGraphics g) { return g.guiHeight() - (bars() ? 38 : 42); }

    private static int row2(GuiGraphics g) { return g.guiHeight() - (bars() ? 46 : 52); }

    /** Lo que ocupa la HUD por la izquierda / derecha (para los mods que dibujan encima). */
    private static int sideHeight(boolean two) { return bars() ? (two ? 47 : 39) : (two ? 53 : 43); }

    /** Alto interior de las barras (con el marco quedan en 9 px, como los iconos). */
    private static final int H = 3;   // con el marco: 5 px
    private static final float NUM_SC = 0.75f;
    private static final int ICON = 6;   // iconos de corazón/pollo/armadura/aire en modo modern (la fila mide 7 px)

    /** Huecos de los lados (para que los mods que dibujan encima sepan dónde) aunque el frame venga de la caché. */
    private static void heights(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (!survival(mc)) return;
        mc.gui.leftHeight = sideHeight(p.getArmorValue() > 0);
        boolean food = !(p.getVehicle() instanceof LivingEntity le && le.showVehicleHealth());
        boolean air = p.isEyeInFluid(FluidTags.WATER) || p.getAirSupply() < p.getMaxAirSupply();
        mc.gui.rightHeight = sideHeight(food && air);
    }

    // ------------------------------------------------------------ barra rápida (modo barras)

    private static void hotbar(GuiGraphics g, Minecraft mc, net.minecraft.client.DeltaTracker dt) {
        LocalPlayer p = mc.player;
        int cx = g.guiWidth() / 2, x0 = cx - 91, y = g.guiHeight() - 22;
        int sel = p.getInventory().selected;
        // mismo tamaño que la vanilla: 182x22, casillas de 20 con 1 px de marco
        g.fill(x0, y, x0 + 182, y + 22, HudConfig.color(HudConfig.Element.HOTBAR_FRAME));
        for (int i = 0; i < 9; i++) slotBox(g, x0 + 1 + i * 20, y + 1, i == sel);
        var gui = (com.qolskills.mixin.GuiAccessor) mc.gui;
        int seed = 1;
        for (int i = 0; i < 9; i++) gui.qolskills$renderSlot(g, x0 + i * 20 + 3, y + 3, dt, p, p.getInventory().items.get(i), seed++);
        var off = p.getOffhandItem();
        boolean leftSide = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        if (!off.isEmpty()) {
            int ox = leftSide ? x0 - 29 : x0 + 189;
            g.fill(ox, y, ox + 22, y + 22, HudConfig.color(HudConfig.Element.HOTBAR_FRAME));
            slotBox(g, ox + 1, y + 1, false);
            gui.qolskills$renderSlot(g, ox + 3, y + 3, dt, p, off, seed);
        }
        if (mc.options.attackIndicator().get() == net.minecraft.client.AttackIndicatorStatus.HOTBAR) {
            float f = p.getAttackStrengthScale(0f);
            if (f < 1f) {
                int ax = leftSide ? x0 + 189 : x0 - 9;
                g.fill(ax - 1, y + 1, ax + 4, y + 21, 0xC0000000);
                int fh = Math.round(18 * f);
                g.fill(ax, y + 20 - fh, ax + 3, y + 20, HudConfig.color(HudConfig.Element.XP));
            }
        }
    }

    static void slotBox(GuiGraphics g, int x, int y, boolean sel) {
        // casilla de 20 con 1 px de separación a cada lado (como las de vanilla); la elegida, con contorno blanco
        g.fill(x + 1, y + 1, x + 19, y + 19, HudConfig.color(sel ? HudConfig.Element.HOTBAR_SELECTED : HudConfig.Element.HOTBAR_SLOT));
        g.fill(x + 1, y + 18, x + 19, y + 19, sel ? 0xFFE8E8E8 : 0x40FFFFFF);
        if (sel) g.renderOutline(x, y, 20, 20, 0xFFFFFFFF);
    }

    /** Ancho del icono + número (para que la barra empiece justo después). */
    private static int label(String main, String extra) {
        if (!HudConfig.numbers()) return ICON + 1;
        var font = Minecraft.getInstance().font;
        int w = font.width(main) + (extra == null ? 0 : font.width(extra));
        return ICON + 1 + Math.round(w * NUM_SC) + 2;
    }

    private static boolean bars() { return HudConfig.style() == HudConfig.Style.MODERN; }

    // ------------------------------------------------------------ izquierda: vida + armadura

    private static void left(GuiGraphics g, Minecraft mc) {
        LocalPlayer p = mc.player;
        int x = g.guiWidth() / 2 - 91;
        int hp = Mth.ceil(p.getHealth()), abs = Mth.ceil(p.getAbsorptionAmount()), max = Mth.ceil(p.getMaxHealth());
        long now = mc.gui.getGuiTicks();
        if (lastHp >= 0 && hp < lastHp && p.invulnerableTime > 0) blinkUntil = now + 20;
        else if (lastHp >= 0 && hp > lastHp && p.invulnerableTime > 0) blinkUntil = now + 10;
        lastHp = hp;
        boolean blink = blinkUntil > now && (blinkUntil - now) / 3 % 2 == 1;
        int armor = p.getArmorValue();
        if (bars()) {
            boolean hc = p.level().getLevelData().isHardcore();
            String hpTxt = String.valueOf(hp + abs);   // con absorción (manzana dorada): el número en dorado
            int y1 = row1(g), l1 = label(hpTxt, null);
            g.blitSprite(heart(heartType(p), hc, false, blink), x, y1, ICON, ICON);
            number(g, x + ICON + 1, y1, false, hpTxt, null, abs > 0 ? 0xFFFFD040 : 0xFFFFFFFF);
            healthBar(g, p, x + l1 + 1, y1 + 2, 88 - l1 - 1, H, hp, abs, max, blink);
            if (armor > 0) {
                int y2 = row2(g), l2 = label(String.valueOf(armor), null);
                g.blitSprite(ARMOR_FULL, x, y2, ICON, ICON);
                number(g, x + ICON + 1, y2, false, String.valueOf(armor), null, 0xFFFFFFFF);
                layeredBar(g, x + l2 + 1, y2 + 2, 88 - l2 - 1, H, armor, HudConfig.color(HudConfig.Element.ARMOR), LAYER, false, null);
            }
        } else {
            hearts(g, p, x, row1(g), hp, abs, max, blink, now);
            if (armor > 0) armorIcons(g, x, row2(g), armor);
        }
        mc.gui.leftHeight = sideHeight(armor > 0);
    }

    private static String heartType(LocalPlayer p) {
        if (p.hasEffect(MobEffects.POISON)) return "poisoned_";
        if (p.hasEffect(MobEffects.WITHER)) return "withered_";
        if (p.isFullyFrozen()) return "frozen_";
        return "";
    }

    private static ResourceLocation heart(String type, boolean hc, boolean half, boolean blink) {
        return mc("hud/heart/" + type + (hc ? "hardcore_" : "") + (half ? "half" : "full") + (blink ? "_blinking" : ""));
    }

    private static void tinted(GuiGraphics g, ResourceLocation s, int x, int y, int col) {
        RenderSystem.enableBlend();
        g.setColor(((col >> 16) & 255) / 255f, ((col >> 8) & 255) / 255f, (col & 255) / 255f, 1f);
        g.blitSprite(s, x, y, 9, 9);
        g.setColor(1f, 1f, 1f, 1f);
    }

    /** Capas: el valor se reparte en "pisos" de 20; cada icono se pinta con el piso más alto que lo cubre. */
    private static void hearts(GuiGraphics g, LocalPlayer p, int x, int y, int hp, int abs, int max, boolean blink, long now) {
        boolean hc = p.level().getLevelData().isHardcore();
        String type = heartType(p);
        int slots = Math.max(1, Math.min(10, Mth.ceil(Math.max(max, Math.min(20, hp)) / 2f)));
        RAND.setSeed(now * 312871L);
        boolean shake = hp + abs <= 4;
        int hl = hp <= 0 ? 0 : (hp - 1) / 20, htop = hp - hl * 20;
        int al = abs <= 0 ? 0 : (abs - 1) / 20, atop = abs - al * 20;
        for (int i = 0; i < slots; i++) {
            int hx = x + i * 8, hy = y + (shake ? RAND.nextInt(2) : 0);
            g.blitSprite(mc("hud/heart/container" + (hc ? "_hardcore" : "") + (blink ? "_blinking" : "")), hx, hy, 9, 9);
            // vida (desde la izquierda)
            int k = i * 2 + 1;
            if (hp > 0) {
                if (k < htop) drawHeart(g, hx, hy, hl, false, type, hc, blink);
                else if (k == htop) {
                    if (hl > 0) drawHeart(g, hx, hy, hl - 1, false, type, hc, blink);
                    drawHeart(g, hx, hy, hl, true, type, hc, blink);
                } else if (hl > 0) drawHeart(g, hx, hy, hl - 1, false, type, hc, blink);
            }
            // absorción (desde la derecha, por encima)
            if (abs > 0) {
                int j = slots - 1 - i, ka = j * 2 + 1;
                if (ka < atop) drawAbs(g, hx, hy, al, false, hc, blink);
                else if (ka == atop) {
                    if (al > 0) drawAbs(g, hx, hy, al - 1, false, hc, blink);
                    drawAbs(g, hx, hy, al, true, hc, blink);
                } else if (al > 0) drawAbs(g, hx, hy, al - 1, false, hc, blink);
            }
        }
        if (hl > 0 || al > 0) {   // "x3" pequeñito al final de la fila
            String s = "×" + (Math.max(hl, al) + 1);
            small(g, s, x + slots * 8 + 2, y + 2, 0.6f, hl > 0 ? LAYER[(hl - 1) % LAYER.length] : ABS_LAYER[(al - 1) % ABS_LAYER.length], false);
        }
    }

    private static void drawHeart(GuiGraphics g, int x, int y, int layer, boolean half, String type, boolean hc, boolean blink) {
        if (layer == 0) g.blitSprite(heart(type, hc, half, blink), x, y, 9, 9);
        else tinted(g, half ? HEART_W_HALF : HEART_W, x, y, shade(LAYER[(layer - 1) % LAYER.length], type));
    }

    private static void drawAbs(GuiGraphics g, int x, int y, int layer, boolean half, boolean hc, boolean blink) {
        if (layer == 0) g.blitSprite(heart("absorbing_", hc, half, blink), x, y, 9, 9);
        else tinted(g, half ? HEART_W_HALF : HEART_W, x, y, ABS_LAYER[(layer - 1) % ABS_LAYER.length]);
    }

    /** Veneno / wither / congelado tiñen también las capas de color. */
    private static int shade(int c, String type) {
        return switch (type) {
            case "poisoned_" -> mix(c, 0xFF7A9A2A, 0.6f);
            case "withered_" -> mix(c, 0xFF2A2A2A, 0.7f);
            case "frozen_" -> mix(c, 0xFFA0E0FF, 0.6f);
            default -> c;
        };
    }

    private static void armorIcons(GuiGraphics g, int x, int y, int armor) {
        int l = (armor - 1) / 20, top = armor - l * 20;
        for (int i = 0; i < 10; i++) {
            int ax = x + i * 8, k = i * 2 + 1;
            if (l == 0) {
                g.blitSprite(k < top ? ARMOR_FULL : k == top ? ARMOR_HALF : ARMOR_EMPTY, ax, y, 9, 9);
                continue;
            }
            // capa de abajo completa
            if (l - 1 == 0) g.blitSprite(ARMOR_FULL, ax, y, 9, 9);
            else tinted(g, ARMOR_W, ax, y, LAYER[(l - 2) % LAYER.length]);
            if (k <= top) tinted(g, k < top ? ARMOR_W : ARMOR_W_HALF, ax, y, LAYER[(l - 1) % LAYER.length]);
        }
        if (l > 0) small(g, "×" + (l + 1), x + 82, y + 2, 0.6f, LAYER[(l - 1) % LAYER.length], false);
    }

    // ------------------------------------------------------------ derecha: comida + aire

    private static void right(GuiGraphics g, Minecraft mc) {
        LocalPlayer p = mc.player;
        int r = g.guiWidth() / 2 + 91;
        boolean food = !(p.getVehicle() instanceof LivingEntity le && le.showVehicleHealth());
        var fd = p.getFoodData();
        int air = p.getAirSupply(), maxAir = p.getMaxAirSupply();
        boolean showAir = p.isEyeInFluid(FluidTags.WATER) || air < maxAir;
        int ry = row2(g);
        int gain = heldFood(p);
        if (bars()) {
            if (food) {
                int y1 = row1(g);
                String n = String.valueOf(fd.getFoodLevel());
                int l1 = label(n, null);
                g.blitSprite(mc("hud/food_full" + (p.hasEffect(MobEffects.HUNGER) ? "_hunger" : "")), r - ICON, y1, ICON, ICON);
                number(g, r - ICON - 1, y1, true, n, null, 0xFFFFFFFF);
                foodBar(g, p, r - 88, y1 + 2, 88 - l1 - 1, H, fd.getFoodLevel(), fd.getSaturationLevel(), gain, mc.gui.getGuiTicks());
            }
            if (showAir) {
                String n = Math.max(0, air * 100 / maxAir) + "%";
                int l2 = label(n, null);
                g.blitSprite(AIR, r - ICON, ry, ICON, ICON);
                number(g, r - ICON - 1, ry, true, n, null, 0xFFFFFFFF);
                airBar(g, r - 88, ry + 2, 88 - l2 - 1, H, air, maxAir, mc.gui.getGuiTicks());
            }
        } else {
            if (food) foodIcons(g, p, r, row1(g), fd.getFoodLevel(), fd.getSaturationLevel(), mc.gui.getGuiTicks(), gain);
            if (showAir) {
                int full = Mth.ceil((air - 2) * 10.0 / maxAir), pop = Mth.ceil(air * 10.0 / maxAir) - full;
                for (int i = 0; i < full + pop; i++) g.blitSprite(i < full ? AIR : AIR_BURST, r - i * 8 - 9, ry, 9, 9);
            }
        }
        mc.gui.rightHeight = sideHeight(food && showAir);   // montado: los corazones de la montura van en la fila 1
    }

    /** Comida que da lo que tienes en la mano (para la vista previa), 0 si no es comida. */
    private static int heldFood(LocalPlayer p) {
        for (var st : new net.minecraft.world.item.ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) {
            var fp = st.getFoodProperties(p);
            if (fp != null) return fp.nutrition();
        }
        return 0;
    }

    private static float pulse(int ticks) { return 0.35f + 0.35f * (float) Math.sin(ticks * 0.35); }

    private static void foodIcons(GuiGraphics g, LocalPlayer p, int r, int y, int food, float sat, int ticks, int gain) {
        boolean hunger = p.hasEffect(MobEffects.HUNGER);
        String suf = hunger ? "_hunger" : "";
        RAND.setSeed(ticks * 312871L);
        for (int i = 0; i < 10; i++) {
            int fy = y, fx = r - i * 8 - 9;
            if (sat <= 0f && ticks % (food * 3 + 1) == 0) fy += RAND.nextInt(3) - 1;
            g.blitSprite(mc("hud/food_empty" + suf), fx, fy, 9, 9);
            int k = i * 2 + 1;
            if (k < food) g.blitSprite(mc("hud/food_full" + suf), fx, fy, 9, 9);
            else if (k == food) g.blitSprite(mc("hud/food_half" + suf), fx, fy, 9, 9);
            int after = Math.min(20, food + gain);   // vista previa (AppleSkin): lo que recuperarías, parpadeando
            if (gain > 0 && k > food - 1 && k <= after) {
                RenderSystem.enableBlend();
                g.setColor(1f, 1f, 1f, pulse(ticks));
                g.blitSprite(mc(k < after ? "hud/food_full" : "hud/food_half"), fx, fy, 9, 9);
                g.setColor(1f, 1f, 1f, 1f);
            }
        }
    }

    // ------------------------------------------------------------ abajo: stamina + experiencia

    private static void bottom(GuiGraphics g, Minecraft mc, float pt) {
        LocalPlayer p = mc.player;
        if (p == null) return;
        int x = g.guiWidth() / 2 - 91, y = g.guiHeight() - 29;
        if (p.jumpableVehicle() == null && mc.gameMode != null && mc.gameMode.hasExperience()) {
            if (bars()) {   // 2 px de alto; con el marco, justo del ancho de la barra rápida y a 1 px de ella
                int yx = g.guiHeight() - 26;
                frame(g, x + 1, yx, 180, 2);
                gradient(g, x + 1, yx, Math.round(180 * p.experienceProgress), 2, HudConfig.color(HudConfig.Element.XP));
                boxes(g, x + 1, yx, 180, 2, 18);
            } else {
                g.blitSprite(XP_BG, x, y, 182, 5);
                int w = (int) (p.experienceProgress * 183f);
                int col = HudConfig.color(HudConfig.Element.XP);
                if (w > 0 && col == HudConfig.Element.XP.def) g.blitSprite(XP_FG, 182, 5, 0, 0, x, y, w, 5);
                else if (w > 0) {   // con color propio: la misma textura en gris, teñida
                    g.setColor(((col >> 16) & 255) / 255f, ((col >> 8) & 255) / 255f, (col & 255) / 255f, 1f);
                    g.blitSprite(XP_GRAY, 182, 5, 0, 0, x, y, w, 5);
                    g.setColor(1f, 1f, 1f, 1f);
                }
            }
            if (p.experienceLevel > 0) small(g, String.valueOf(p.experienceLevel), x + 91, (bars() ? g.guiHeight() - 25f : y + 2.5f) - 3.5f * 0.75f, 0.75f, HudConfig.color(HudConfig.Element.XP), true);
        }
        // stamina: 1 px por encima de la experiencia y del mismo largo (en barras, la XP lleva marco de 1 px)
        if (!p.isPassenger()) {
            if (bars()) Stamina.drawBar(g, x, g.guiHeight() - 30, 182, pt);
            else Stamina.drawBar(g, x, g.guiHeight() - 32, 182, pt);
        }
    }

    // ------------------------------------------------------------ barras

    private static void frame(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xC0000000);
        g.fill(x, y, x + w, y + h, 0xFF1A1A20);
    }

    /** Relleno con brillo arriba y sombra abajo. */
    private static void gradient(GuiGraphics g, int x, int y, int w, int h, int col) {
        if (w <= 0) return;
        g.fill(x, y, x + w, y + h, col);
        g.fill(x, y, x + w, y + 1, mix(col, 0xFFFFFFFF, 0.35f));
        if (h > 2) g.fill(x, y + h - 1, x + w, y + h, mix(col, 0xFF000000, 0.35f));
    }

    /** Cajitas sutiles: separadores oscuros de 1 px (como los corazones / muslos de vanilla). */
    private static void boxes(GuiGraphics g, int x, int y, int w, int h, int n) {
        for (int i = 1; i < n; i++) {
            int xx = x + Math.round(w * i / (float) n);
            g.fill(xx, y, xx + 1, y + h, 0x48000000);
        }
    }

    private static int fillW(int w, float f) { return Math.round(w * Mth.clamp(f, 0f, 1f)); }

    /** Barra por capas de 20: la de abajo completa y la de arriba por la parte que toca. */
    private static void layeredBar(GuiGraphics g, int x, int y, int w, int h, int v, int base, int[] layers, boolean fromRight, String text) {
        frame(g, x, y, w, h);
        int l = v <= 0 ? 0 : (v - 1) / 20, top = v - l * 20;
        int under = l == 0 ? 0 : l == 1 ? base : layers[(l - 2) % layers.length], over = l == 0 ? base : layers[(l - 1) % layers.length];
        if (l > 0) gradient(g, x, y, w, h, under);
        int fw = fillW(w, top / 20f);
        gradient(g, fromRight ? x + w - fw : x, y, fw, h, over);
        boxes(g, x, y, w, h, 10);
        if (text != null) small(g, text, x + w / 2f, y + h / 2f - 2.6f * (h >= 8 ? 1.15f : 0.85f), h >= 8 ? 0.7f : 0.55f, 0xFFFFFFFF, true);
    }

    private static void healthBar(GuiGraphics g, LocalPlayer p, int x, int y, int w, int h, int hp, int abs, int max, boolean blink) {
        int base = switch (heartType(p)) {
            case "poisoned_" -> 0xFF7A9A2A;
            case "withered_" -> 0xFF3A3A3A;
            case "frozen_" -> 0xFF80C8F0;
            default -> HudConfig.color(HudConfig.Element.HEALTH);
        };
        if (blink) base = mix(base, 0xFFFFFFFF, 0.5f);
        if (max < 20 && hp <= max) {   // menos de 10 corazones: la barra entera es el máximo
            frame(g, x, y, w, h);
            gradient(g, x, y, fillW(w, hp / (float) max), h, base);
            boxes(g, x, y, w, h, Math.max(1, (max + 1) / 2));
        } else layeredBar(g, x, y, w, h, hp, base, LAYER, false, null);
        if (abs > 0) {   // absorción: franja dorada arriba, también por capas
            int l = (abs - 1) / 20, top = abs - l * 20;
            if (l > 0) g.fill(x, y, x + w, y + 1, ABS_LAYER[(l - 1) % ABS_LAYER.length]);
            g.fill(x, y, x + fillW(w, top / 20f), y + 1, l == 0 ? HudConfig.color(HudConfig.Element.ABSORPTION) : ABS_LAYER[l % ABS_LAYER.length]);
        }

    }

    private static void foodBar(GuiGraphics g, LocalPlayer p, int x, int y, int w, int h, int food, float sat, int gain, int ticks) {
        boolean hunger = p.hasEffect(MobEffects.HUNGER);
        frame(g, x, y, w, h);
        int fw = fillW(w, food / 20f);
        int col = hunger ? 0xFF6C8A2A : HudConfig.color(HudConfig.Element.FOOD);
        if (gain > 0) {   // vista previa de lo que recuperarías
            int gw = fillW(w, Math.min(20, food + gain) / 20f);
            int a = (int) (255 * pulse(ticks));
            g.fill(x + w - gw, y, x + w - fw, y + h, (a << 24) | (mix(col, 0xFFFFFFFF, 0.4f) & 0xFFFFFF));
        }
        gradient(g, x + w - fw, y, fw, h, col);
        int sw = fillW(w, sat / 20f);   // saturación: franja amarilla arriba
        if (sw > 0) g.fill(x + w - sw, y, x + w, y + 1, HudConfig.color(HudConfig.Element.SATURATION));
        boxes(g, x, y, w, h, 10);
    }

    /** Aire estilo breeze: blanco-celeste con remolinos que se mueven. */
    private static void airBar(GuiGraphics g, int x, int y, int w, int h, int air, int max, int ticks) {
        frame(g, x, y, w, h);
        int fw = fillW(w, Math.max(0, air) / (float) max);
        int x0 = x + w - fw;
        if (fw > 0) {
            int ac = HudConfig.color(HudConfig.Element.AIR);
            g.fill(x0, y, x + w, y + h, ac);
            g.fill(x0, y, x + w, y + 1, mix(ac, 0xFFFFFFFF, 0.8f));
            if (h > 2) g.fill(x0, y + 1, x + w, y + 2, mix(ac, 0xFFFFFFFF, 0.5f));
            for (int i = 0; i < fw; i++) {   // remolinos: rayitas blancas que avanzan
                int xx = x + w - 1 - i, ph = (i + ticks) % 14;
                if (ph < 3) g.fill(xx, y + h - 2 - (ph == 1 ? 1 : 0), xx + 1, y + h - 1 - (ph == 1 ? 1 : 0), 0xC0FFFFFF);
            }
        }
        if (air < max / 4 && ticks / 4 % 2 == 0) g.fill(x, y, x + w, y + h, 0x40FF3030);   // casi sin aire: parpadea
        boxes(g, x, y, w, h, 10);

    }

    /** Número junto al icono, centrado en la fila de 9 px; rightAlign = termina en x. */
    private static void number(GuiGraphics g, int x, int rowY, boolean rightAlign, String main, String extra, int col) {
        if (!HudConfig.numbers()) return;
        var font = Minecraft.getInstance().font;
        int w = font.width(main) + (extra == null ? 0 : font.width(extra));
        float y = rowY + 3f - 3.5f * NUM_SC;
        float x0 = rightAlign ? x - w * NUM_SC : x;
        small(g, main, x0, y, NUM_SC, col, false);
        if (extra != null) small(g, extra, x0 + font.width(main) * NUM_SC, y, NUM_SC, 0xFFFFD040, false);
    }

    // ------------------------------------------------------------ util

    static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int gg = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bb = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (gg << 8) | bb;
    }

    /** Texto pequeño (escalado); centrado = x es el centro. Con contorno negro como el número de nivel vanilla. */
    static void small(GuiGraphics g, String s, float x, float y, float scale, int col, boolean centered) {
        var font = Minecraft.getInstance().font;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        int tx = centered ? -font.width(s) / 2 : 0;
        g.drawString(font, s, tx + 1, 0, 0xFF000000, false);
        g.drawString(font, s, tx - 1, 0, 0xFF000000, false);
        g.drawString(font, s, tx, 1, 0xFF000000, false);
        g.drawString(font, s, tx, -1, 0xFF000000, false);
        g.drawString(font, s, tx, 0, col, false);
        g.pose().popPose();
    }
}
