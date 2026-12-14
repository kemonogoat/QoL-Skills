package com.qolskills.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import com.qolskills.QolSkills;
import com.qolskills.gear.Glints;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

/**
 * Brillo de encantamiento con color (componente qolskills:glint_color, se elige en la mesa de encantamientos).
 * Texturas del brillo vanilla pasadas a gris al vuelo + shader propio que las multiplica por el color del vértice;
 * los tipos de render van al final de los buffers fijos para pintarse después del objeto (prueba de profundidad EQUAL).
 */
public final class GlintTint extends RenderType {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static ShaderInstance shader;
    private static final ResourceLocation ITEM = QolSkills.id("glint_item_white"), ENTITY = QolSkills.id("glint_entity_white");
    private static boolean textures;
    /** Objeto que se está pintando (lo pone ItemRendererMixin). */
    public static final ThreadLocal<ItemStack> CURRENT = new ThreadLocal<>();

    private static final ShaderStateShard SHADER = new ShaderStateShard(() -> shader);

    private static RenderType make(String name, ResourceLocation tex, TexturingStateShard tx, OutputStateShard out) {
        return create("qolskills_" + name, DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1536,
                CompositeState.builder().setShaderState(SHADER).setTextureState(new TextureStateShard(tex, true, false))
                        .setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).setDepthTestState(EQUAL_DEPTH_TEST)
                        .setTransparencyState(GLINT_TRANSPARENCY).setTexturingState(tx).setOutputState(out).createCompositeState(false));
    }

    public static final RenderType GLINT = make("glint", ITEM, GLINT_TEXTURING, MAIN_TARGET);
    public static final RenderType GLINT_TRANSLUCENT = make("glint_translucent", ITEM, GLINT_TEXTURING, ITEM_ENTITY_TARGET);
    public static final RenderType ENTITY_GLINT = make("entity_glint", ENTITY, ENTITY_GLINT_TEXTURING, ITEM_ENTITY_TARGET);
    public static final RenderType ENTITY_GLINT_DIRECT = make("entity_glint_direct", ENTITY, ENTITY_GLINT_TEXTURING, MAIN_TARGET);
    public static final RenderType[] ALL = {GLINT, GLINT_TRANSLUCENT, ENTITY_GLINT, ENTITY_GLINT_DIRECT};

    private GlintTint() { super("x", DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {}); }

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterShadersEvent e) -> {
            try {
                e.registerShader(new ShaderInstance(e.getResourceProvider(), QolSkills.id("glint_tint"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> shader = s);
            } catch (Exception ex) { LOG.warn("glint_tint shader", ex); }
        });
    }

    /** Color del brillo del objeto que se pinta, o -1. */
    private static int color() {
        ItemStack st = CURRENT.get();
        return st == null || shader == null ? -1 : Glints.color(st);
    }

    private static void textures() {
        if (textures) return;
        textures = true;
        gray(ItemRenderer.ENCHANTED_GLINT_ITEM, ITEM);
        gray(ItemRenderer.ENCHANTED_GLINT_ENTITY, ENTITY);
    }

    private static void gray(ResourceLocation src, ResourceLocation dst) {
        var mc = Minecraft.getInstance();
        try (var in = mc.getResourceManager().open(src.withPrefix("textures/"))) {
            NativeImage img = NativeImage.read(in);
            for (int y = 0; y < img.getHeight(); y++)
                for (int x = 0; x < img.getWidth(); x++) {
                    int c = img.getPixelRGBA(x, y);   // ABGR
                    int r = c & 255, g = (c >> 8) & 255, b = (c >> 16) & 255, a = (c >>> 24);
                    int l = Math.min(255, Math.round((Math.max(r, Math.max(g, b)) * 0.7f + (r + g + b) / 3f * 0.3f) * 1.25f));
                    img.setPixelRGBA(x, y, (a << 24) | (l << 16) | (l << 8) | l);
                }
            mc.getTextureManager().register(dst, new DynamicTexture(img));
        } catch (Exception ex) { LOG.warn("glint texture", ex); }
    }

    /** Sustituye ItemRenderer.getFoilBuffer: null = deja el vanilla. */
    public static VertexConsumer foil(MultiBufferSource buf, RenderType rt, boolean isItem, boolean glint) {
        int c = glint ? color() : -1;
        if (c < 0) return null;
        textures();
        RenderType t = Minecraft.useShaderTransparency() && rt == Sheets.translucentItemSheet() ? GLINT_TRANSLUCENT : isItem ? GLINT : ENTITY_GLINT;
        return VertexMultiConsumer.create(new Tinted(buf.getBuffer(t), c), buf.getBuffer(rt));
    }

    /** Sustituye ItemRenderer.getFoilBufferDirect. */
    public static VertexConsumer foilDirect(MultiBufferSource buf, RenderType rt, boolean noEntity, boolean glint) {
        int c = glint ? color() : -1;
        if (c < 0) return null;
        textures();
        return VertexMultiConsumer.create(new Tinted(buf.getBuffer(noEntity ? GLINT : ENTITY_GLINT_DIRECT), c), buf.getBuffer(rt));
    }

    /** Escribe siempre el color del brillo e ignora el del objeto. */
    private record Tinted(VertexConsumer d, int c) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) {
            d.addVertex(x, y, z);
            d.setColor((c >> 16) & 255, (c >> 8) & 255, c & 255, 255);
            return this;
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { d.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
