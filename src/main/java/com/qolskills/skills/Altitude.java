package com.qolskills.skills;

import com.qolskills.CosmeticData;
import com.qolskills.QolSkills;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Altura:
 * - Oxígeno (como Thin Air, solo por altura): fuera de la zona segura el aire baja y no vuelve a subir hasta que regresas
 *   a ella. Justo en el umbral baja muuuy lento; cuanto más arriba (hasta el techo del mundo) o más abajo (hasta el fondo)
 *   más rápido, con la misma curva gradual que la minería profunda. Correr seguido y los dashes lo gastan un poco más.
 *   Sin aire: medio corazón por segundo (ignora la armadura). El respirador (casco o casco secundario) lo evita.
 *   Cada tier de Oxígeno amplía la zona segura 15 bloques arriba y abajo.
 * - Minería profunda: desde Y 0 hasta el fondo del mundo la piedra se pica cada vez más lento; Minería profunda I-III y
 *   la Eficiencia del pico lo compensan.
 * Corre en los dos lados (el cliente predice el aire para que la barra no salte; manda el servidor).
 */
public final class Altitude {
    private static final class State {
        int air;
        double acc;
        int sprint, hurt;
        long dash = -1000;
    }

    private static final Map<Player, State> STATE = new WeakHashMap<>();

    private Altitude() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Altitude::tick);
    }

    public static boolean masked(Player p) {
        if (p.getItemBySlot(EquipmentSlot.HEAD).is(QolSkills.RESPIRATOR.get())) return true;
        return CosmeticData.get(p).items.get(0).is(QolSkills.RESPIRATOR.get());
    }

    /** Zona segura [low, high] para el jugador, o null si en su dimensión no hay aire enrarecido. */
    public static int[] safe(Player p) {
        if (!SkillConfig.get(SkillConfig.OXYGEN, false)) return null;
        var dim = p.level().dimensionType();
        if (!dim.hasSkyLight() || dim.hasCeiling()) return null;
        int t = SkillData.get(p).line("OXY") * SkillConfig.get(SkillConfig.OXY_RANGE, 15);
        return new int[]{SkillConfig.get(SkillConfig.LOW_Y, 0) - t, SkillConfig.get(SkillConfig.HIGH_Y, 200) + t};
    }

    /**
     * Qué tan metido está en el aire enrarecido: -1 = en la zona segura; 0 = justo en el umbral; 1 = en el techo / fondo
     * del mundo. Null-safe: -1 si no aplica (creativo, agua, respirador, otra dimensión...).
     */
    public static float thinness(Player p) {
        if (p.isCreative() || p.isSpectator() || !p.isAlive()) return -1;
        int[] s = safe(p);
        if (s == null) return -1;
        double y = p.getEyeY();
        if (y >= s[0] && y <= s[1]) return -1;
        if (p.isEyeInFluid(FluidTags.WATER) || masked(p)) return -1;
        if (p.hasEffect(MobEffects.WATER_BREATHING) || p.hasEffect(MobEffects.CONDUIT_POWER)) return -1;
        var lv = p.level();
        if (y < s[0]) return Mth.clamp((float) ((s[0] - y) / Math.max(1, s[0] - lv.getMinBuildHeight())), 0f, 1f);
        return Mth.clamp((float) ((y - s[1]) / Math.max(1, lv.getMaxBuildHeight() - s[1])), 0f, 1f);
    }

    public static boolean thin(Player p) { return thinness(p) >= 0; }

    /** Lo llaman el dash del cliente y el del servidor: los dashes gastan algo más de aire un rato. */
    public static void markDash(Player p) { STATE.computeIfAbsent(p, k -> new State()).dash = p.level().getGameTime(); }

    private static void tick(PlayerTickEvent.Post e) {
        Player p = e.getEntity();
        State st = STATE.computeIfAbsent(p, k -> new State());
        st.sprint = p.isSprinting() ? st.sprint + 1 : Math.max(0, st.sprint - 3);
        float f = thinness(p);
        if (f < 0) { st.air = -1; st.acc = 0; st.hurt = 0; return; }
        if (st.air < 0) {   // acaba de entrar
            st.air = p.getAirSupply();
            if (!p.level().isClientSide)
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("qolskills.thin_air").withColor(0xA0E0FF), true);
        }
        // el tick vanilla rellenó el aire (+4): seguimos desde nuestro valor
        double rate = 0.03 + 1.3 * f * f;   // aire por tick: umbral ~8 min, extremo ~11 s
        double effort = 0;
        if (p.isSprinting()) effort += 0.25 + 0.5 * Math.min(1, st.sprint / 200.0);   // correr seguido
        if (p.level().getGameTime() - st.dash < 60) effort += 0.6;                     // dashes recientes
        rate *= 1 + effort * (0.5 + f);   // y pesa más cuanto más arriba / abajo
        rate /= 1 + p.getAttributeValue(Attributes.OXYGEN_BONUS);   // Respiración
        st.acc += rate;
        int dec = (int) st.acc;
        st.acc -= dec;
        st.air = Math.max(0, st.air - dec);
        p.setAirSupply(st.air);
        if (st.air == 0) {   // sin aire: medio corazón por segundo, ignora la armadura
            if (++st.hurt >= 20) {
                st.hurt = 0;
                if (!p.level().isClientSide) p.hurt(p.damageSources().drown(), 1f);
            }
        } else st.hurt = 0;
    }

    /** Aire que le queda (0-1) para la stamina. */
    public static float oxygen(Player p) { return Mth.clamp(p.getAirSupply() / (float) p.getMaxAirSupply(), 0f, 1f); }

    // ------------------------------------------------------------ minería profunda

    /** Multiplicador de velocidad de picado en una altura (1 = normal). */
    public static float deepFactor(Player p, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState st) {
        if (!SkillConfig.get(SkillConfig.DEEP, false) || pos.getY() >= 0) return 1f;
        int min = p.level().getMinBuildHeight();
        if (min >= 0 || !st.is(BlockTags.MINEABLE_WITH_PICKAXE)) return 1f;
        float f = Mth.clamp(pos.getY() / (float) min, 0f, 1f);   // 0 en Y 0, 1 en el fondo
        int eff = 0;
        try {
            var h = p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY);
            eff = EnchantmentHelper.getItemEnchantmentLevel(h, p.getMainHandItem());
        } catch (RuntimeException ignored) {}
        double pen = SkillConfig.deepPenalty(SkillData.get(p).line("DEEP")) - eff * SkillConfig.get(SkillConfig.DEEP_EFFICIENCY, 0.03);
        return pen <= 0 ? 1f : (float) (1 - pen * f);
    }

    public static void breakSpeed(PlayerEvent.BreakSpeed e) {
        e.getPosition().ifPresent(pos -> {
            float m = deepFactor(e.getEntity(), pos, e.getState());
            if (m < 1f) e.setNewSpeed(e.getNewSpeed() * m);
        });
    }
}
