package com.qolskills.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.qolskills.QolSkills;
import com.qolskills.gear.Canvas;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/**
 * Marco de color sólido (o sin marco) + la imagen (o un lienzo blanco mientras no tenga/cargue). Paredes, suelos y
 * techos: se gira a la base (derecha, arriba, normal) del cuadro. En "forzar al tamaño" y "escala original" lo que
 * sobra alrededor de la imagen queda transparente.
 */
public class CanvasRenderer extends EntityRenderer<Canvas> {
    private static final ResourceLocation WHITE = QolSkills.id("textures/entity/white.png");
    private static final ResourceLocation BLANK = ResourceLocation.withDefaultNamespace("textures/block/white_wool.png");
    private static final float T = 1 / 16f;

    public CanvasRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override
    public void render(Canvas c, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        ps.pushPose();
        var r = c.right().getNormal(); var u = c.up().getNormal(); var n = c.facing().getNormal();
        ps.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(r.getX(), r.getY(), r.getZ(), u.getX(), u.getY(), u.getZ(), n.getX(), n.getY(), n.getZ())));
        board(ps, buf, light, c.w(), c.h(), c.frame(), c.image(), c.filter(), c.fit());
        ps.popPose();
        super.render(c, yaw, pt, ps, buf, light);
    }

    /** El cuadro en el plano XY mirando a +Z (abajo a la izquierda en -0.5, -0.5). También para el cartel en la cara. */
    static void board(PoseStack ps, MultiBufferSource buf, int light, int w, int h, int frame, String img, int filter, int fit) {
        boolean framed = frame >= 0;
        var pose = ps.last();
        float x0 = -0.5f, x1 = w - 0.5f, y0 = -0.5f, y1 = h - 0.5f, zb = -0.01f + 0.001f, zf = -0.01f + T;
        float aspect = CanvasClient.aspect(img);
        float[] ir = CanvasClient.rect(w, h, framed, fit, aspect);
        boolean contain = ir[0] > x0 + (framed ? T : 0) + 1e-3f || ir[1] > y0 + (framed ? T : 0) + 1e-3f;
        if (framed) {
            int col = 0xFF000000 | frame;
            VertexConsumer f = buf.getBuffer(RenderType.entityCutoutNoCull(WHITE));
            // marco (delante y cantos); el fondo solo detrás de la imagen si sobra espacio
            quad(f, pose, x0, y0, x1, y0 + T, zf, col, light);
            quad(f, pose, x0, y1 - T, x1, y1, zf, col, light);
            quad(f, pose, x0, y0 + T, x0 + T, y1 - T, zf, col, light);
            quad(f, pose, x1 - T, y0 + T, x1, y1 - T, zf, col, light);
            side(f, pose, x0, y0, x1, zb, zf, col, light, false);
            side(f, pose, x0, y1, x1, zb, zf, col, light, false);
            side(f, pose, y0, x0, y1, zb, zf, col, light, true);
            side(f, pose, y0, x1, y1, zb, zf, col, light, true);
            if (!contain) quad(f, pose, x0, y0, x1, y1, zb, shade(col), light);
            else quad(f, pose, ir[0], ir[1], ir[2], ir[3], zb, shade(col), light);
        }
        // imagen
        ResourceLocation tex = CanvasClient.texture(img, w, h, filter, fit, framed);
        float z = framed ? zf - 0.002f : zb + 0.002f;
        if (tex != null) {
            VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(tex));
            quadUv(vc, pose, ir[0], ir[1], ir[2], ir[3], z, 0, 0, 1, 1, light);
        } else {
            VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(BLANK));
            float bx0 = x0 + (framed ? T : 0), by0 = y0 + (framed ? T : 0), bx1 = x1 - (framed ? T : 0), by1 = y1 - (framed ? T : 0);
            quadUv(vc, pose, bx0, by0, bx1, by1, z, 0, 0, bx1 - bx0, by1 - by0, light);
        }
    }

    private static int shade(int c) {
        int r = ((c >> 16) & 255) * 3 / 4, g = ((c >> 8) & 255) * 3 / 4, b = (c & 255) * 3 / 4;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose p, float xa, float ya, float xb, float yb, float z, int col, int light) {
        v(vc, p, xa, yb, z, 0, 0, col, light, 0, 0, 1);
        v(vc, p, xa, ya, z, 0, 1, col, light, 0, 0, 1);
        v(vc, p, xb, ya, z, 1, 1, col, light, 0, 0, 1);
        v(vc, p, xb, yb, z, 1, 0, col, light, 0, 0, 1);
    }

    /** Cara frontal (mirando +Z): u de izquierda a derecha, v de arriba abajo. */
    private static void quadUv(VertexConsumer vc, PoseStack.Pose p, float xa, float ya, float xb, float yb, float z, float u0, float v0, float u1, float v1, int light) {
        v(vc, p, xa, yb, z, u0, v0, -1, light, 0, 0, 1);
        v(vc, p, xa, ya, z, u0, v1, -1, light, 0, 0, 1);
        v(vc, p, xb, ya, z, u1, v1, -1, light, 0, 0, 1);
        v(vc, p, xb, yb, z, u1, v0, -1, light, 0, 0, 1);
    }

    /** Canto: horizontal (a lo largo de x a la altura c) o vertical (a lo largo de y en x = c). */
    private static void side(VertexConsumer vc, PoseStack.Pose p, float a, float c, float b, float za, float zb, int col, int light, boolean vertical) {
        if (!vertical) {
            v(vc, p, a, c, za, 0, 0, col, light, 0, 1, 0);
            v(vc, p, a, c, zb, 0, 1, col, light, 0, 1, 0);
            v(vc, p, b, c, zb, 1, 1, col, light, 0, 1, 0);
            v(vc, p, b, c, za, 1, 0, col, light, 0, 1, 0);
        } else {
            v(vc, p, c, a, za, 0, 0, col, light, 1, 0, 0);
            v(vc, p, c, a, zb, 1, 0, col, light, 1, 0, 0);
            v(vc, p, c, b, zb, 1, 1, col, light, 1, 0, 0);
            v(vc, p, c, b, za, 0, 1, col, light, 1, 0, 0);
        }
    }

    private static void v(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float v, int col, int light, float nx, float ny, float nz) {
        vc.addVertex(p, x, y, z).setColor(col).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }

    @Override
    public ResourceLocation getTextureLocation(Canvas c) { return WHITE; }
}
