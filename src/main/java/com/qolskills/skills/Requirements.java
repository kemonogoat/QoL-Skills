package com.qolskills.skills;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TridentItem;

/** Qué nodos pide cada ítem: escrito en la config o calculado por su material/tipo. */
public final class Requirements {
    private static final Map<Item, List<SkillNode>> EXPLICIT = new HashMap<>();
    private static final Map<Item, List<SkillNode>> CACHE = new HashMap<>();

    private Requirements() {}

    public static synchronized void reload() {
        EXPLICIT.clear();
        CACHE.clear();
        try {
            for (String line : SkillConfig.REQUIREMENTS.get()) {
                int eq = line.indexOf('=');
                if (eq < 0) continue;
                ResourceLocation rl = ResourceLocation.tryParse(line.substring(0, eq).trim());
                if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) continue;
                List<SkillNode> m = new ArrayList<>();
                for (String part : line.substring(eq + 1).split(",")) {
                    SkillNode n = parse(part.trim());
                    if (n != null && !n.root()) m.add(n);
                }
                EXPLICIT.put(BuiltInRegistries.ITEM.get(rl), m);
            }
        } catch (IllegalStateException notLoaded) {
            // config aún no cargada
        }
    }

    private static SkillNode parse(String s) {
        if (s.isEmpty()) return null;
        String[] kv = s.split(":");
        try {
            if (kv.length == 2) {
                Skill b = Skill.byId(kv[0]);
                return b == null || b == Skill.AGILITY || b == Skill.MAGIC ? null : SkillNode.main(b, Integer.parseInt(kv[1].trim()));
            }
            return SkillNode.valueOf(s.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static synchronized List<SkillNode> of(ItemStack st) {
        if (st.isEmpty()) return List.of();
        Item it = st.getItem();
        List<SkillNode> m = EXPLICIT.get(it);
        if (m != null) return m;
        return CACHE.computeIfAbsent(it, Requirements::auto);
    }

    /** ¿Es un arma de Scorched Guns o de TaCZ? (por la clase, sin depender de esos mods) */
    private static boolean gun(Item it) {
        for (Class<?> c = it.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            String n = c.getName();
            if (n.startsWith("top.ribs.scguns.item") && n.contains("Gun")) return true;
            for (Class<?> i : c.getInterfaces()) if (i.getName().equals("com.tacz.guns.api.item.IGun")) return true;
        }
        return false;
    }

    /** Daño de un ítem en la mano (1 del puño + sus modificadores de ataque). */
    static double damage(Item it) {
        var mods = it.components().get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
        if (mods == null) return 0;
        double d = 1;
        for (var e : mods.modifiers())
            if (e.attribute().is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
                    && e.modifier().operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) d += e.modifier().amount();
        return d;
    }

    /**
     * Armas de mods: tier según el daño comparado con las espadas vanilla (madera 4, piedra 5, hierro 6, diamante 7,
     * netherita 8). Igual o un poco más que la netherita = V; bastante más (> 8.75) = VI (Ultimate).
     */
    static int weaponTier(double dmg) {
        return dmg <= 4.5 ? 1 : dmg <= 5.5 ? 2 : dmg <= 6.5 ? 3 : dmg <= 7.5 ? 4 : dmg <= 8.75 ? 5 : 6;
    }

    private static boolean vanilla(Item it) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it).getNamespace().equals("minecraft");
    }

    private static int tier(TieredItem t) {
        var tier = t.getTier();
        if (tier == Tiers.WOOD) return 1;
        if (tier == Tiers.STONE) return 2;
        if (tier == Tiers.IRON || tier == Tiers.GOLD) return 3;
        if (tier == Tiers.DIAMOND) return 4;
        if (tier == Tiers.NETHERITE) return 5;
        return Math.max(1, Math.min(5, Math.round(tier.getAttackDamageBonus()) + 1));   // de otros mods: por su daño
    }

    /** Herramientas de mods: como las vanilla, pero bastante mejores que la netherita (daño +5 o velocidad 10.5+) = VI. */
    private static int toolTier(TieredItem t) {
        var tier = t.getTier();
        if (tier.getAttackDamageBonus() >= 5f || tier.getSpeed() >= 10.5f) return 6;
        return tier(t);
    }

    private static int tier(ArmorItem a) {
        var m = a.getMaterial();
        if (m.is(ArmorMaterials.LEATHER)) return 1;
        if (m.is(ArmorMaterials.CHAIN)) return 2;
        if (m.is(ArmorMaterials.IRON) || m.is(ArmorMaterials.GOLD) || m.is(ArmorMaterials.TURTLE)) return 3;
        if (m.is(ArmorMaterials.DIAMOND)) return 4;
        if (m.is(ArmorMaterials.NETHERITE)) return 5;
        var mat = m.value();   // de otros mods: armadura del pecho + dureza (cuero 3, malla 5, hierro 6, diamante 10, netherita 11)
        int score = mat.defense().getOrDefault(ArmorItem.Type.CHESTPLATE, 0) + Math.round(mat.toughness());
        // bastante más que la netherita (> 12) = VI (Ultimate)
        return score <= 3 ? 1 : score <= 5 ? 2 : score <= 8 ? 3 : score <= 10 ? 4 : score <= 12 ? 5 : 6;
    }

    private static List<SkillNode> auto(Item it) {
        try {
            if (!SkillConfig.AUTO.get()) return List.of();
        } catch (IllegalStateException e) {
            return List.of();
        }
        SkillNode n = null;
        if (gun(it)) n = SkillNode.GUNS;
        else if (it instanceof BowItem || it instanceof CrossbowItem) n = SkillNode.BOWS;
        else if (it instanceof TridentItem) n = SkillNode.TRIDENT;
        else if (it instanceof ShieldItem) n = SkillNode.SHIELD;
        else if (it instanceof net.minecraft.world.item.EnderpearlItem) n = SkillNode.PEARL;
        else if (it instanceof net.minecraft.world.item.PotionItem) n = SkillNode.POTION;
        else if (it instanceof ArmorItem a) n = SkillNode.main(Skill.DEFENSE, tier(a));
        else if (it instanceof DiggerItem d) n = SkillNode.main(Skill.STRENGTH, vanilla(it) ? tier(d) : toolTier(d));
        else if (it instanceof TieredItem t) n = SkillNode.main(Skill.ATTACK, vanilla(it) ? tier(t) : weaponTier(damage(it)));
        else if (!vanilla(it) && damage(it) > 2) n = SkillNode.main(Skill.ATTACK, weaponTier(damage(it)));   // otras armas de mods
        return n == null || n.root() ? List.of() : List.of(n);
    }

    /** Primer nodo que le falta al jugador para usar el ítem (o null si puede). */
    public static SkillNode missing(Player p, ItemStack st) {
        if (p.isCreative() || st.isEmpty()) return null;
        SkillData d = SkillData.get(p);
        for (SkillNode n : of(st)) if (!d.has(n)) return n;
        return null;
    }

    public static boolean isArmorSlot(EquipmentSlot s) { return s.getType() == EquipmentSlot.Type.HUMANOID_ARMOR; }

    /** Nombre corto del requisito: "Ataque III", "Arcos"... */
    public static net.minecraft.network.chat.Component name(SkillNode n) {
        return net.minecraft.network.chat.Component.translatable(n.key()).append(n.main() || n.name().matches(".*_\\d") ? " " + SkillNode.roman(n.tier) : "");
    }
}
