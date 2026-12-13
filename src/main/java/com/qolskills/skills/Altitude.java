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
 * - Oxígeno (como Thin Air, solo por altura): muy arriba o muy abajo el aire se va gastando como bajo el agua, salvo con
 *   el respirador puesto (casco o casco secundario). Cada tier de Oxígeno amplía la zona segura 15 bloques arriba y abajo.
 * - Minería profunda: desde Y 0 hasta el fondo del mundo la piedra se pica cada vez más lento; Minería profunda I-III y
 *   la Eficiencia del pico lo compensan.
 * Corre en los dos lados (el cliente predice el aire para que la barra no salte).
 */
public final class Altitude {
    private static final Map<Player, Integer> LAST = new WeakHashMap<>();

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
        return new int[]{SkillConfig.get(SkillConfig.LOW_Y, -15) - t, SkillConfig.get(SkillConfig.HIGH_Y, 140) + t};
    }

    /** ¿Respira aire enrarecido ahora mismo (sin protección)? */
    public static boolean thin(Player p) {
        if (p.isCreative() || p.isSpectator() || !p.isAlive()) return false;
        int[] s = safe(p);
        if (s == null) return false;
        double y = p.getEyeY();
        if (y >= s[0] && y <= s[1]) return false;
        if (p.isEyeInFluid(FluidTags.WATER) || masked(p)) return false;
        return !p.hasEffect(MobEffects.WATER_BREATHING) && !p.hasEffect(MobEffects.CONDUIT_POWER);
    }

    private static void tick(PlayerTickEvent.Post e) {
        Player p = e.getEntity();
        if (!thin(p)) { LAST.remove(p); return; }
        // el tick vanilla ya rellenó el aire (+4): partimos del valor anterior y restamos como bajo el agua
        if (!LAST.containsKey(p) && !p.level().isClientSide)
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("qolskills.thin_air").withColor(0xA0E0FF), true);
        int air = LAST.getOrDefault(p, p.getAirSupply());
        double bonus = p.getAttributeValue(Attributes.OXYGEN_BONUS);
        if (!(bonus > 0 && p.getRandom().nextDouble() >= 1 / (bonus + 1))) air--;
        if (air <= -20) {
            air = 0;
            if (!p.level().isClientSide) p.hurt(p.damageSources().drown(), 2f);
        }
        p.setAirSupply(air);
        LAST.put(p, air);
    }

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
