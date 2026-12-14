package com.qolskills.gear;

import com.qolskills.Net;
import com.qolskills.QolSkills;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Cuadros: registro de la entidad y las imágenes. Se guardan en la carpeta del servidor, en images/ (para que el admin
 * vea lo que se sube): images/chat se vacía cada vez que arranca el servidor; images/cuadros se conserva. Si el admin
 * borra un archivo, desaparece también del juego (de los cuadros, del chat y de la caché de los jugadores).
 */
public final class Canvases {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, QolSkills.MODID);
    public static final Supplier<EntityType<Canvas>> CANVAS = ENTITIES.register("canvas", () -> EntityType.Builder.<Canvas>of(Canvas::new, MobCategory.MISC)
            .sized(0.5f, 0.5f).clientTrackingRange(10).updateInterval(Integer.MAX_VALUE).fireImmune().build("canvas"));

    public static final int MAX_BYTES = 4 * 1024 * 1024, UP_CHUNK = 30_000, DOWN_CHUNK = 512 * 1024;

    private static final class Upload {
        String hash;
        int entity, total, got;
        byte[][] parts;
    }

    private static final Map<UUID, Upload> UPLOADS = new HashMap<>();

    private Canvases() {}

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent e) -> start(e.getServer()));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> tick(e.getServer()));
    }

    static boolean validHash(String h) { return h != null && h.matches("[0-9a-f]{40}"); }

    private static final java.util.Set<String> KNOWN = new java.util.HashSet<>();
    private static int scan;

    static Path root(MinecraftServer s) { return s.getServerDirectory().resolve("images"); }
    static Path chatDir(MinecraftServer s) { return root(s).resolve("chat"); }
    static Path canvasDir(MinecraftServer s) { return root(s).resolve("cuadros"); }

    /** Archivo de una imagen (cuadros primero, luego chat), o null. */
    static Path find(MinecraftServer s, String hash) {
        if (!validHash(hash)) return null;
        for (Path d : new Path[]{canvasDir(s), chatDir(s)})
            for (String ext : new String[]{".gif", ".png"}) {
                Path f = d.resolve(hash + ext);
                if (Files.exists(f)) return f;
            }
        return null;
    }

    public static boolean has(MinecraftServer s, String hash) { return find(s, hash) != null; }

    /** Hash completo de una imagen guardada a partir de sus primeros caracteres (o null). */
    public static String resolve(MinecraftServer s, String prefix) {
        if (validHash(prefix)) return has(s, prefix) ? prefix : null;
        for (Path d : new Path[]{canvasDir(s), chatDir(s)})
            try (var st = Files.list(d)) {
                String h = st.map(Canvases::hashOf).filter(n -> n != null && n.startsWith(prefix)).findFirst().orElse(null);
                if (h != null) return h;
            } catch (Exception ignored) {}
        return null;
    }

    private static String hashOf(Path f) {
        String n = f.getFileName().toString();
        int dot = n.lastIndexOf('.');
        return dot == 40 && validHash(n.substring(0, 40)) ? n.substring(0, 40) : null;
    }

    private static java.util.Set<String> present(MinecraftServer s) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (Path d : new Path[]{canvasDir(s), chatDir(s)})
            try (var st = Files.list(d)) { st.map(Canvases::hashOf).filter(java.util.Objects::nonNull).forEach(out::add); } catch (Exception ignored) {}
        return out;
    }

    /** Al arrancar: vaciar las del chat, traer las de versiones anteriores (<mundo>/qolskills_images) y dejar un LEEME. */
    public static void start(MinecraftServer s) {
        KNOWN.clear();
        try {
            Files.createDirectories(canvasDir(s));
            if (Files.isDirectory(chatDir(s))) try (var st = Files.list(chatDir(s))) { for (Path f : st.toList()) Files.deleteIfExists(f); }
            Files.createDirectories(chatDir(s));
            Path old = s.getWorldPath(LevelResource.ROOT).resolve("qolskills_images");
            if (Files.isDirectory(old)) try (var st = Files.list(old)) {
                for (Path f : st.toList()) {
                    String h = hashOf(f);
                    if (h == null) continue;
                    byte[] b = Files.readAllBytes(f);
                    Path to = canvasDir(s).resolve(h + ext(b));
                    if (!Files.exists(to)) Files.write(to, b);
                    Files.delete(f);
                }
            }
            Path readme = root(s).resolve("LEEME.txt");
            if (!Files.exists(readme)) Files.writeString(readme, """
                    Imágenes subidas por los jugadores (QoL & Skills). El nombre es la huella SHA-1 de la imagen.
                    chat/     imágenes enviadas por el chat; se vacía cada vez que arranca el servidor.
                    cuadros/  imágenes puestas en cuadros; se conservan.
                    Borra un archivo para quitar esa imagen: desaparece del juego en unos segundos (cuadros, chat y caché de los jugadores).
                    """);
        } catch (Exception e) {
            QolSkills.LOG.warn("No se pudo preparar la carpeta images", e);
        }
        KNOWN.addAll(present(s));
    }

    /** Cada 5 s: si el admin borró alguna imagen, avisar a todos para que la olviden. */
    public static void tick(MinecraftServer s) {
        if (++scan % 100 != 0) return;
        java.util.Set<String> now = present(s);
        for (var it = KNOWN.iterator(); it.hasNext(); ) {
            String h = it.next();
            if (now.contains(h)) continue;
            it.remove();
            PacketDistributor.sendToAllPlayers(new Net.ImageGone(h));
        }
        KNOWN.addAll(now);
    }

    static String ext(byte[] b) { return gif(b) ? ".gif" : ".png"; }

    public static void open(ServerPlayer p, Canvas c) { PacketDistributor.sendToPlayer(p, new Net.CanvasOpen(c.getId())); }

    private static Canvas near(ServerPlayer p, int id) {
        return p.level().getEntity(id) instanceof Canvas c && !c.isRemoved() && p.distanceToSqr(c) < 32 * 32 ? c : null;
    }

    public static void edit(ServerPlayer p, int id, int w, int h, int filter, int fit, int frame, boolean lock) {
        Canvas c = near(p, id);
        if (c != null) c.edit(w, h, filter, fit, frame, lock);
    }

    static boolean png(byte[] b) { return b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'; }

    static boolean gif(byte[] b) { return b.length >= 10 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8'; }

    /** Alto/ancho de un PNG o GIF (de su cabecera), 0 si no se puede leer. */
    static float aspect(Path png) {
        try (var in = Files.newInputStream(png)) {
            byte[] b = in.readNBytes(24);
            int w, h;
            if (gif(b)) { w = (b[6] & 255) | ((b[7] & 255) << 8); h = (b[8] & 255) | ((b[9] & 255) << 8); return w > 0 && h > 0 ? h / (float) w : 0; }
            if (b.length < 24) return 0;
            w = ((b[16] & 255) << 24) | ((b[17] & 255) << 16) | ((b[18] & 255) << 8) | (b[19] & 255);
            h = ((b[20] & 255) << 24) | ((b[21] & 255) << 16) | ((b[22] & 255) << 8) | (b[23] & 255);
            return w > 0 && h > 0 ? h / (float) w : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    /** Pone la imagen en el cuadro; si venía del chat, la copia a cuadros/ para que no se borre al reiniciar. */
    static void assign(MinecraftServer s, Canvas c, String hash) {
        Path f = find(s, hash);
        if (f == null) return;
        if (!f.getParent().equals(canvasDir(s))) try {
            Path to = canvasDir(s).resolve(f.getFileName());
            Files.createDirectories(canvasDir(s));
            Files.copy(f, to, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            f = to;
        } catch (Exception e) {
            QolSkills.LOG.warn("No se pudo copiar la imagen al cuadro", e);
        }
        c.setImage(hash);
        c.setAspect(aspect(f));
    }

    /** Trozo de una imagen que sube un jugador. */
    public static void upload(ServerPlayer p, int id, String hash, int idx, int total, byte[] data) {
        if (!validHash(hash) || total <= 0 || (long) total * UP_CHUNK > MAX_BYTES || idx < 0 || idx >= total || data.length > UP_CHUNK) return;
        Canvas c = id == -1 ? null : near(p, id);   // -1 = imagen para el chat
        if (id != -1 && c == null) return;
        if (has(p.server, hash)) { if (c != null) assign(p.server, c, hash); UPLOADS.remove(p.getUUID()); return; }   // ya la tenemos
        Upload u = UPLOADS.get(p.getUUID());
        if (u == null || !u.hash.equals(hash) || u.total != total) {
            u = new Upload();
            u.hash = hash; u.entity = id; u.total = total; u.parts = new byte[total][];
            UPLOADS.put(p.getUUID(), u);
        }
        if (u.parts[idx] == null) { u.parts[idx] = data; u.got++; }
        if (u.got < u.total) return;
        UPLOADS.remove(p.getUUID());
        int len = 0;
        for (byte[] b : u.parts) len += b.length;
        byte[] all = new byte[len];
        int off = 0;
        for (byte[] b : u.parts) { System.arraycopy(b, 0, all, off, b.length); off += b.length; }
        try {
            String real = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(all));
            if (!real.equals(hash)) return;
            if (!png(all) && !gif(all)) return;   // solo PNG o GIF
            Path d = c != null ? canvasDir(p.server) : chatDir(p.server);
            Files.createDirectories(d);
            Files.write(d.resolve(hash + ext(all)), all);
            KNOWN.add(hash);
            if (c != null) assign(p.server, c, hash);
        } catch (Exception e) {
            QolSkills.LOG.warn("No se pudo guardar la imagen del cuadro", e);
        }
    }

    /** Un cliente pide una imagen que no tiene. */
    public static void request(ServerPlayer p, String hash) {
        if (!validHash(hash)) return;
        Path f = find(p.server, hash);
        if (f == null) return;
        try {
            byte[] all = Files.readAllBytes(f);
            int total = (all.length + DOWN_CHUNK - 1) / DOWN_CHUNK;
            for (int i = 0; i < total; i++) {
                int from = i * DOWN_CHUNK, to = Math.min(all.length, from + DOWN_CHUNK);
                PacketDistributor.sendToPlayer(p, new Net.ImageData(hash, i, total, java.util.Arrays.copyOfRange(all, from, to)));
            }
        } catch (Exception e) {
            QolSkills.LOG.warn("No se pudo leer la imagen del cuadro", e);
        }
    }
}
