package com.qolskills.client;

import com.qolskills.gear.Curios;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Luz dinámica (solo cliente): antorchas, faroles y demás bloques de luz en la mano (tuya o de cualquiera), el farol
 * colgado en el cinturón, objetos de luz tirados y entidades en llamas iluminan alrededor. Todos lo ven en su pantalla
 * porque cada cliente lo calcula; el servidor no se entera, así que no cambia dónde aparecen los mobs.
 * Se engancha a LevelRenderer.getLightColor (lo usan vanilla y Sodium al montar los chunks) y a la luz de las entidades;
 * cuando una fuente cambia de bloque se vuelven a montar las secciones de alrededor (OFF / SLOW / FAST / REALTIME).
 */
public final class DynLights {
    public enum Mode { OFF, SLOW, FAST, REALTIME }

    private record Src(int x, int y, int z, int lum) {}

    private static volatile Src[] sources = new Src[0];
    private static Map<Integer, Src> last = new HashMap<>();
    private static int tick;

    private DynLights() {}

    public static Mode mode() { try { return HudConfig.DYN_MODE.get(); } catch (IllegalStateException e) { return Mode.FAST; } }

    public static void setMode(Mode m) { try { HudConfig.DYN_MODE.set(m); HudConfig.save(); } catch (IllegalStateException ignored) {} }

    static boolean items() { try { return HudConfig.DYN_ITEMS.get(); } catch (IllegalStateException e) { return true; } }

    public static void setItems(boolean v) { try { HudConfig.DYN_ITEMS.set(v); HudConfig.save(); } catch (IllegalStateException ignored) {} }

    /** Luz que da un objeto (bloques de luz, cubo de lava...). */
    static int lum(ItemStack st) {
        if (st.isEmpty()) return 0;
        if (st.is(Items.LAVA_BUCKET)) return 15;
        if (st.getItem() instanceof BlockItem bi) return bi.getBlock().defaultBlockState().getLightEmission();
        return 0;
    }

    private static int lum(Entity e, boolean items) {
        int l = 0;
        if (e instanceof LivingEntity le) {
            l = Math.max(lum(le.getMainHandItem()), lum(le.getOffhandItem()));
            if (e instanceof Player p && l < 15) l = Math.max(l, lum(Curios.find(p, st -> st.is(Items.LANTERN) || st.is(Items.SOUL_LANTERN))));
        } else if (items && e instanceof ItemEntity ie) l = lum(ie.getItem());
        if (items && e.displayFireAnimation()) l = Math.max(l, 14);
        return l;
    }

    static void tick(Minecraft mc) {
        Mode m = mode();
        if (m == Mode.OFF || mc.level == null || mc.player == null) {
            if (!last.isEmpty()) {
                Map<Integer, Src> old = last;
                last = new HashMap<>();
                sources = new Src[0];
                for (Src s : old.values()) dirty(mc, s);
            }
            return;
        }
        int every = m == Mode.SLOW ? 10 : m == Mode.FAST ? 4 : 1;
        if (++tick % every != 0) return;
        boolean items = items();
        var cam = mc.gameRenderer.getMainCamera().getPosition();
        Map<Integer, Src> now = new HashMap<>();
        List<Src> list = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e.isRemoved() || e.isSpectator() || e.distanceToSqr(cam) > 72 * 72) continue;
            int l = lum(e, items);
            if (l <= 0) continue;
            Src s = new Src(Mth.floor(e.getX()), Mth.floor(e.getY() + e.getBbHeight() * 0.6), Mth.floor(e.getZ()), l);
            now.put(e.getId(), s);
            list.add(s);
        }
        sources = list.toArray(new Src[0]);
        for (var en : now.entrySet()) {
            Src o = last.get(en.getKey()), n = en.getValue();
            if (!n.equals(o)) { if (o != null) dirty(mc, o); dirty(mc, n); }
        }
        for (var en : last.entrySet()) if (!now.containsKey(en.getKey())) dirty(mc, en.getValue());
        last = now;
    }

    /** Vuelve a montar las secciones que alcanza la luz de la fuente. */
    private static void dirty(Minecraft mc, Src s) {
        int r = s.lum;
        int x0 = SectionPos.blockToSectionCoord(s.x - r), x1 = SectionPos.blockToSectionCoord(s.x + r);
        int y0 = SectionPos.blockToSectionCoord(s.y - r), y1 = SectionPos.blockToSectionCoord(s.y + r);
        int z0 = SectionPos.blockToSectionCoord(s.z - r), z1 = SectionPos.blockToSectionCoord(s.z + r);
        for (int x = x0; x <= x1; x++)
            for (int y = y0; y <= y1; y++)
                for (int z = z0; z <= z1; z++) mc.levelRenderer.setSectionDirty(x, y, z);
    }

    /** Luz de bloque dinámica en esa posición (0 = nada). Se llama desde los hilos que montan chunks. */
    public static int at(BlockPos p) {
        Src[] ss = sources;
        if (ss.length == 0) return 0;
        int best = 0, px = p.getX(), py = p.getY(), pz = p.getZ();
        for (Src s : ss) {
            int dx = px - s.x, dy = py - s.y, dz = pz - s.z;
            int d2 = dx * dx + dy * dy + dz * dz;
            if (d2 >= s.lum * s.lum) continue;
            int v = s.lum - (int) Math.sqrt(d2);
            if (v > best) best = v;
        }
        return best;
    }

    /** Mezcla la luz dinámica con la luz empaquetada (bloque << 4 | cielo << 20). */
    public static int apply(int packed, BlockPos p) {
        int d = at(p);
        if (d <= 0) return packed;
        int block = (packed >> 4) & 0xFFFF, sky = (packed >> 20) & 0xFFFF;
        if (d <= block) return packed;
        return (sky << 20) | (d << 4);
    }
}
