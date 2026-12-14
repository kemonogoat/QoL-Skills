package com.qolskills.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.qolskills.Net;
import com.qolskills.QolSkills;
import com.qolskills.gear.Canvas;
import com.qolskills.gear.Canvases;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

/** Imágenes de los cuadros en el cliente: descarga, caché en disco, filtros y texturas. */
public final class CanvasClient {
    private static final Map<String, Img> SRC = new HashMap<>();
    private static final Map<String, byte[][]> PARTS = new HashMap<>();
    private static final Set<String> ASKED = new HashSet<>();
    private static final Map<String, Tex> TEX = new HashMap<>();

    private CanvasClient() {}

    private static File cache(String hash) { return new File(Minecraft.getInstance().gameDirectory, "qolskills/images/" + hash + ".png"); }

    public static void open(int entity) {
        var mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(entity) instanceof Canvas c) mc.setScreen(new CanvasScreen(c));
    }

    /** El admin borró la imagen del servidor: fuera de la memoria y de la caché. */
    public static void forget(String hash) {
        TEX.entrySet().removeIf(e -> {
            if (!e.getKey().startsWith(hash + "_")) return false;
            Minecraft.getInstance().getTextureManager().release(e.getValue().rl);
            if (e.getValue().frames != null) for (NativeImage n : e.getValue().frames) n.close();
            return true;
        });
        SRC.remove(hash);
        ASKED.remove(hash);
        cache(hash).delete();
    }

    public static void clear() {
        // la caché en disco solo vale para la sesión: si el admin borra una imagen, no debe volver a verse
        File[] old = new File(Minecraft.getInstance().gameDirectory, "qolskills/images").listFiles();
        if (old != null) for (File f : old) f.delete();
        var tm = Minecraft.getInstance().getTextureManager();
        for (Tex t : TEX.values()) {
            tm.release(t.rl);
            if (t.frames != null) for (NativeImage n : t.frames) n.close();
        }
        TEX.clear();
        SRC.clear();
        PARTS.clear();
        ASKED.clear();
    }

    public static void data(Net.ImageData p) {
        byte[][] parts = PARTS.computeIfAbsent(p.hash(), h -> new byte[Math.max(1, Math.min(64, p.total()))][]);
        if (p.idx() < 0 || p.idx() >= parts.length) return;
        parts[p.idx()] = p.data();
        for (byte[] b : parts) if (b == null) return;
        PARTS.remove(p.hash());
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        for (byte[] b : parts) all.writeBytes(b);
        byte[] bytes = all.toByteArray();
        if (!sha1(bytes).equals(p.hash())) return;
        try {
            File f = cache(p.hash());
            f.getParentFile().mkdirs();
            Files.write(f.toPath(), bytes);
            Img img = decode(bytes);
            if (img != null) SRC.put(p.hash(), img);
        } catch (Exception e) {
            QolSkills.LOG.warn("Imagen de cuadro inválida", e);
        }
    }

    static String sha1(byte[] b) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(b));
        } catch (Exception e) {
            return "";
        }
    }

    /** Imagen decodificada: uno o varios fotogramas (GIF) con su duración en ms. */
    record Img(BufferedImage[] frames, int[] delays) {
        float aspect() { return frames[0].getHeight() / (float) frames[0].getWidth(); }
    }

    /** Textura de un cuadro: si es animada guarda los fotogramas y va cambiando el que se ve. */
    private static final class Tex {
        ResourceLocation rl;
        DynamicTexture dt;
        NativeImage[] frames;
        int[] delays;
        int total, cur;
        float aspect;
    }

    static boolean gif(byte[] b) { return b.length >= 10 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8'; }

    static Img decode(byte[] bytes) throws Exception {
        if (gif(bytes)) {
            Img g = Gif.read(bytes);
            if (g != null) return g;
        }
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
        return img == null ? null : new Img(new BufferedImage[]{img}, new int[]{1000});
    }

    private static Img source(String hash) {
        Img img = SRC.get(hash);
        if (img != null) return img;
        File f = cache(hash);
        if (f.isFile()) {
            try {
                img = decode(Files.readAllBytes(f.toPath()));
                if (img != null) { SRC.put(hash, img); return img; }
            } catch (Exception ignored) {}
        }
        if (ASKED.add(hash)) PacketDistributor.sendToServer(new Net.ImageRequest(hash));
        return null;
    }

    /** Imagen entera (para el visor del chat): textura y tamaño en píxeles, o null mientras se descarga. */
    record Full(ResourceLocation tex, int w, int h) {}

    static Full full(String hash) {
        Img src = source(hash);
        if (src == null) return null;
        Tex t = tex(hash, 1, 1, 0, 4, false);
        return t == null ? null : new Full(t.rl, src.frames()[0].getWidth(), src.frames()[0].getHeight());
    }

    /** Proporción alto/ancho de la imagen (0 si aún no está). */
    static float aspect(String hash) {
        if (hash.isEmpty()) return 0;
        Img src = source(hash);
        return src == null ? 0 : src.aspect();
    }

    /** Textura lista para un cuadro de w x h bloques (o null mientras carga). Anima los GIF. */
    static ResourceLocation texture(String hash, int w, int h, int filter, int fit, boolean framed) {
        if (hash.isEmpty()) return null;
        Tex t = tex(hash, w, h, filter, fit, framed);
        return t == null ? null : t.rl;
    }

    private static Tex tex(String hash, int w, int h, int filter, int fit, boolean framed) {
        boolean crop = fit == 0 || fit == 2;
        String key = hash + "_" + w + "_" + h + "_" + filter + "_" + (crop ? "c" : fit == 4 ? "s" : "f") + (framed ? "1" : "0");
        Tex t = TEX.get(key);
        if (t == null) {
            Img src = source(hash);
            if (src == null) return null;
            try {
                t = build(src, w, h, filter, fit, framed);
                t.rl = QolSkills.id("canvas/" + key);
                Minecraft.getInstance().getTextureManager().register(t.rl, t.dt);
                TEX.put(key, t);
            } catch (Exception e) {
                QolSkills.LOG.warn("No se pudo preparar la imagen del cuadro", e);
                SRC.remove(hash);
                return null;
            }
        }
        if (t.frames != null && t.total > 0) {   // GIF: fotograma según el reloj
            long ms = net.minecraft.Util.getMillis() % t.total;
            int i = 0;
            for (int acc = 0; i < t.delays.length - 1; i++) { acc += t.delays[i]; if (ms < acc) break; }
            if (i != t.cur) {
                t.cur = i;
                t.dt.getPixels().copyFrom(t.frames[i]);
                t.dt.upload();
            }
        }
        return t;
    }

    /** Rectángulo de la imagen dentro del cuadro (coordenadas locales: el cuadro va de -0.5 a w-0.5). */
    static float[] rect(int w, int h, boolean framed, int fit, float aspect) {
        float T = 1 / 16f, x0 = -0.5f + (framed ? T : 0), y0 = -0.5f + (framed ? T : 0), x1 = w - 0.5f - (framed ? T : 0), y1 = h - 0.5f - (framed ? T : 0);
        if ((fit == 1 || fit == 3) && aspect > 0) {   // entera, centrada; lo que sobra queda transparente
            float bw = x1 - x0, bh = y1 - y0, dw = bw, dh = bw * aspect;
            if (dh > bh) { dh = bh; dw = bh / aspect; }
            float cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
            return new float[]{cx - dw / 2, cy - dh / 2, cx + dw / 2, cy + dh / 2};
        }
        return new float[]{x0, y0, x1, y1};
    }

    private static final long BUDGET = 24L * 1024 * 1024;   // píxeles para todos los fotogramas de un GIF

    private static Tex build(Img src, int w, int h, int filter, int fit, boolean framed) {
        BufferedImage[] frames = src.frames();
        int[] delays = src.delays();
        float[] r = rect(w, h, framed, fit, src.aspect());
        float dw = r[2] - r[0], dh = r[3] - r[1];
        boolean crop = fit == 0 || fit == 2;
        int sw = frames[0].getWidth(), sh = frames[0].getHeight();
        int cx = 0, cy = 0, cw = sw, ch = sh;
        if (crop) {
            double want = dw / dh, have = sw / (double) sh;
            if (have > want) cw = (int) Math.round(ch * want); else ch = (int) Math.round(cw / want);
            cw = Math.max(1, Math.min(sw, cw)); ch = Math.max(1, Math.min(sh, ch));
            cx = (sw - cw) / 2; cy = (sh - ch) / 2;
        }
        int ow, oh;
        if (filter == 0) {
            int max = frames.length > 1 ? 512 : 1024;
            double sc;
            if (crop || fit == 4 && w == 1 && h == 1) sc = Math.min(1.0, (double) max / Math.max(cw, ch));
            else sc = Math.min(1.0, (double) max / Math.max(cw, ch));
            ow = Math.max(1, (int) Math.round(cw * sc));
            oh = Math.max(1, (int) Math.round(ch * sc));
        } else {
            int res = Math.min(Canvas.resolution(filter), 4096 / Math.max(w, h));
            ow = Math.max(1, Math.round(dw * res));
            oh = Math.max(1, Math.round(dh * res));
        }
        // GIF muy grande: menos fotogramas
        while (frames.length > 1 && (long) frames.length * ow * oh > BUDGET) {
            int n = (frames.length + 1) / 2;
            BufferedImage[] f2 = new BufferedImage[n];
            int[] d2 = new int[n];
            for (int i = 0; i < n; i++) {
                f2[i] = frames[i * 2];
                d2[i] = delays[i * 2] + (i * 2 + 1 < delays.length ? delays[i * 2 + 1] : 0);
            }
            frames = f2;
            delays = d2;
        }
        Tex t = new Tex();
        NativeImage[] out = new NativeImage[frames.length];
        for (int i = 0; i < frames.length; i++) out[i] = toNative(process(frames[i].getSubimage(cx, cy, cw, ch), ow, oh, filter));
        t.dt = new DynamicTexture(copy(out[0]));
        if (filter == 0) t.dt.setFilter(true, false);
        if (frames.length > 1) {
            t.frames = out;
            t.delays = delays;
            for (int d : delays) t.total += d;
            t.cur = 0;
        } else out[0].close();
        t.aspect = src.aspect();
        return t;
    }

    private static NativeImage copy(NativeImage n) {
        NativeImage c = new NativeImage(n.getWidth(), n.getHeight(), false);
        c.copyFrom(n);
        return c;
    }

    private static NativeImage toNative(BufferedImage b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = b.getRGB(0, 0, w, h, null, 0, w);
        NativeImage n = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int c = px[y * w + x];   // ARGB -> ABGR
                n.setPixelRGBA(x, y, (c & 0xFF00FF00) | ((c & 0xFF) << 16) | ((c >> 16) & 0xFF));
            }
        return n;
    }

    /** Escala la imagen (ya recortada) y aplica el filtro pixel art. */
    static BufferedImage process(BufferedImage crop, int ow, int oh, int filter) {
        BufferedImage out = new BufferedImage(ow, oh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        if (filter == 0) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(crop, 0, 0, ow, oh, null);
        } else g.drawImage(crop.getScaledInstance(ow, oh, Image.SCALE_AREA_AVERAGING), 0, 0, null);   // promedio por píxel
        g.dispose();
        if (filter != 0) {   // pixel art: colores más planos y un poco más vivos
            for (int y = 0; y < oh; y++)
                for (int x = 0; x < ow; x++) {
                    int c = out.getRGB(x, y);
                    if ((c >>> 24) < 128) { out.setRGB(x, y, 0); continue; }
                    float[] hsb = java.awt.Color.RGBtoHSB((c >> 16) & 255, (c >> 8) & 255, c & 255, null);
                    int rgb = java.awt.Color.HSBtoRGB(hsb[0], Math.min(1f, hsb[1] * 1.15f), hsb[2]);
                    int r = q((rgb >> 16) & 255), gg = q((rgb >> 8) & 255), b = q(rgb & 255);
                    out.setRGB(x, y, 0xFF000000 | (r << 16) | (gg << 8) | b);
                }
        }
        return out;
    }

    private static int q(int v) { return Math.min(255, Math.round(v / 32f) * 32); }

    /** Prepara la imagen (máx. 1024 px de lado, PNG) y la sube al servidor para ese cuadro. */
    static String upload(int entity, byte[] raw) throws Exception {
        if (gif(raw) && raw.length <= Canvases.MAX_BYTES) {   // GIF animado: tal cual
            Img g = decode(raw);
            if (g != null && g.frames().length > 1) return send(entity, raw, g);
        }
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(raw));
        if (img == null) throw new IllegalArgumentException("no image");
        double sc = Math.min(1.0, 1024.0 / Math.max(img.getWidth(), img.getHeight()));
        int w = Math.max(1, (int) Math.round(img.getWidth() * sc)), h = Math.max(1, (int) Math.round(img.getHeight() * sc));
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(img, 0, 0, w, h, null);
        g.dispose();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        ImageIO.write(out, "png", bo);
        byte[] png = bo.toByteArray();
        if (png.length > Canvases.MAX_BYTES) throw new IllegalArgumentException("too big");
        return send(entity, png, new Img(new BufferedImage[]{out}, new int[]{1000}));
    }

    private static String send(int entity, byte[] png, Img decoded) {
        String hash = sha1(png);
        SRC.put(hash, decoded);
        try {
            File f = cache(hash);
            f.getParentFile().mkdirs();
            Files.write(f.toPath(), png);
        } catch (Exception ignored) {}
        int total = (png.length + Canvases.UP_CHUNK - 1) / Canvases.UP_CHUNK;
        for (int i = 0; i < total; i++) {
            int from = i * Canvases.UP_CHUNK, to = Math.min(png.length, from + Canvases.UP_CHUNK);
            PacketDistributor.sendToServer(new Net.CanvasUpload(entity, hash, i, total, java.util.Arrays.copyOfRange(png, from, to)));
        }
        return hash;
    }
}
