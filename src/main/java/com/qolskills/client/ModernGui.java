package com.qolskills.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.qolskills.QolSkills;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/**
 * Fondos de inventario: color por panel (inventario, Curios y armadura secundaria por separado), estilo "modern"
 * (shader que pasa la paleta gris de vanilla a colores planos), texto de los títulos que se adapta al fondo,
 * sin oscurecer el mundo detrás y moverse con el inventario abierto.
 */
public final class ModernGui {
    private static final ResourceLocation GUI_ATLAS = ResourceLocation.withDefaultNamespace("textures/atlas/gui.png");
    /** Color de los títulos de vanilla (0x404040). */
    public static final int VANILLA_LABEL = 0x404040;

    private static ShaderInstance shader;
    /** Panel que se está pintando (null = nada nuestro). */
    private static HudConfig.Element ctx;
    private static ResourceLocation firstTex;
    private static String lastSprite = "";
    private static boolean labels;
    private static final float[] saved = new float[4];
    private static boolean restore;

    private ModernGui() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterShadersEvent e) -> {
            try {
                e.registerShader(new ShaderInstance(e.getResourceProvider(), QolSkills.id("gui_modern"), DefaultVertexFormat.POSITION_TEX), s -> shader = s);
            } catch (Exception ex) { QolSkills.LOG.warn("gui_modern shader", ex); }
        });
        NeoForge.EVENT_BUS.addListener(ModernGui::tick);
        NeoForge.EVENT_BUS.addListener(ModernGui::closing);
    }

    public static boolean modern() { return HudConfig.style() == HudConfig.Style.MODERN; }

    // ------------------------------------------------------------ paneles

    public static void begin(HudConfig.Element el) {
        ctx = el;
        firstTex = null;
    }

    public static void end() {
        ctx = null;
        firstTex = null;
    }

    public static void sprite(ResourceLocation id) { lastSprite = id.getPath(); }

    /** Color plano del panel en modo modern: el elegido o, si está en blanco (por defecto), gris muy oscuro. */
    public static int panelColor(HudConfig.Element el) {
        int c = HudConfig.color(el) | 0xFF000000;
        return c == 0xFFFFFFFF ? 0xF21C1C22 : (0xF2 << 24) | (c & 0xFFFFFF);
    }

    /** Lo que se ve de fondo (para elegir color de texto): en vanilla, el gris C6 multiplicado por el tinte. */
    public static int effective(HudConfig.Element el) {
        if (modern()) return panelColor(el);
        int t = HudConfig.color(el);
        int r = ((t >> 16) & 255) * 0xC6 / 255, g = ((t >> 8) & 255) * 0xC6 / 255, b = (t & 255) * 0xC6 / 255;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static boolean dark(int c) {
        return (0.299 * ((c >> 16) & 255) + 0.587 * ((c >> 8) & 255) + 0.114 * (c & 255)) / 255.0 < 0.5;
    }

    /** Color de títulos y de iconitos sobre el fondo del inventario. */
    public static int label() { return dark(effective(HudConfig.Element.GUI_PANEL)) ? 0xFFE0E0E6 : 0xFF404040; }

    /** Llamado en vez de RenderSystem.setShader dentro de GuiGraphics.innerBlit (sin color). */
    public static void shader(Supplier<ShaderInstance> vanilla, ResourceLocation tex) {
        HudConfig.Element el = ctx;
        if (el == null) { RenderSystem.setShader(vanilla); return; }
        boolean curios = "curios".equals(tex.getNamespace()) && tex.getPath().contains("inventory");
        if (curios && el == HudConfig.Element.GUI_PANEL) el = HudConfig.Element.CURIOS_PANEL;
        boolean bg;
        if (tex.equals(GUI_ATLAS)) bg = lastSprite.contains("creative_inventory/tab_");
        else if (curios) bg = true;
        else {
            if (firstTex == null) firstTex = tex;
            bg = tex.equals(firstTex);
        }
        if (modern() && shader != null && bg) {
            int p = panelColor(el), s = Bars.mix(p, 0xFF000000, 0.45f), e = Bars.mix(p, 0xFF000000, 0.7f);
            set("PanelColor", p, p >>> 24);
            set("SlotColor", s, p >>> 24);
            set("EdgeColor", e, p >>> 24);
            RenderSystem.setShader(() -> shader);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            return;
        }
        RenderSystem.setShader(vanilla);
        if (!modern() && el != ctx) {   // Curios dentro del fondo del inventario: su propio tinte
            System.arraycopy(RenderSystem.getShaderColor(), 0, saved, 0, 4);
            int c = HudConfig.color(el) | 0xFF000000;
            RenderSystem.setShaderColor(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f, 1f);
            restore = true;
        }
    }

    /** Después del blit: devuelve el tinte si se cambió. */
    public static void afterBlit() {
        if (!restore) return;
        restore = false;
        RenderSystem.setShaderColor(saved[0], saved[1], saved[2], saved[3]);
    }

    private static void set(String name, int c, int a) {
        shader.safeGetUniform(name).set(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f, a / 255f);
    }

    // ------------------------------------------------------------ texto de los títulos

    public static void labels(boolean on) { labels = on; }

    public static int text(int col) {
        if (!labels || (col & 0xFFFFFF) != VANILLA_LABEL) return col;
        return (col & 0xFF000000) | (label() & 0xFFFFFF);
    }

    // ------------------------------------------------------------ moverse con el inventario abierto

    private static boolean movable(Minecraft mc) {
        return mc.screen instanceof AbstractContainerScreen<?> s && mc.player != null && !(s.getFocused() instanceof EditBox);
    }

    private static KeyMapping[] moveKeys(Minecraft mc) {
        var o = mc.options;
        return new KeyMapping[]{o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keySprint};
    }

    private static boolean physical(Minecraft mc, KeyMapping k) {
        InputConstants.Key key = k.getKey();
        long w = mc.getWindow().getWindow();
        if (key.getValue() < 0) return false;
        return key.getType() == InputConstants.Type.MOUSE ? GLFW.glfwGetMouseButton(w, key.getValue()) == GLFW.GLFW_PRESS
                : key.getType() == InputConstants.Type.KEYSYM && InputConstants.isKeyDown(w, key.getValue());
    }

    private static void tick(ClientTickEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (!movable(mc)) return;
        for (KeyMapping k : moveKeys(mc)) k.setDown(physical(mc, k));
    }

    /** Al cerrar: suelta lo que ya no está pulsado (si no, se quedaría andando solo). */
    private static void closing(ScreenEvent.Closing e) {
        Minecraft mc = Minecraft.getInstance();
        if (!(e.getScreen() instanceof AbstractContainerScreen<?>)) return;
        for (KeyMapping k : moveKeys(mc)) k.setDown(physical(mc, k));
    }
}
