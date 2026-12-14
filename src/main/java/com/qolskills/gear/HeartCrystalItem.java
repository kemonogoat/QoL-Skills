package com.qolskills.gear;

import com.qolskills.Net;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Cristal corazón: úsalo sobre otro jugador para vincularlo. Después, clic derecho manda un pulso de corazones
 * brillantes hacia donde está ese jugador (y dice a cuántos bloques). Shift + clic derecho al aire: cambia su color.
 */
public class HeartCrystalItem extends Item {
    public HeartCrystalItem(Properties p) { super(p); }

    /** Rosa cristal por defecto y la rueda de colores con Shift + clic derecho. */
    public static final int PINK = 0xFF9AC8;
    private static final int[] COLORS = {PINK, 0xFF5A6E, 0xFF9A40, 0xFFD84A, 0x8AF06A, 0x50E0C0, 0x6AD0FF, 0x6A86FF, 0xB070FF, 0xF070F0, 0xFFFFFF, 0x5A5A6A};

    public static int color(ItemStack st) {
        Integer c = st.get(Glints.HEART.get());
        return c == null ? PINK : c;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack st, Player p, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player t)) return InteractionResult.PASS;
        if (!p.level().isClientSide) {
            p.getItemInHand(hand).set(Gear.LINK.get(), new Gear.Link(t.getUUID(), t.getName().getString()));   // (en creativo st es una copia)
            p.displayClientMessage(Component.translatable("qolskills.heart.linked", t.getName()).withColor(0xFF8AC8), true);
            p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.4f);
        }
        return InteractionResult.sidedSuccess(p.level().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level lv, Player p, InteractionHand hand) {
        ItemStack st = p.getItemInHand(hand);
        if (p.isShiftKeyDown()) {   // otro color
            if (!lv.isClientSide) {
                int cur = color(st), i = 0;
                for (int k = 0; k < COLORS.length; k++) if (COLORS[k] == cur) i = k;
                int next = COLORS[(i + 1) % COLORS.length];
                if (next == PINK) st.remove(Glints.HEART.get()); else st.set(Glints.HEART.get(), next);
                lv.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 0.8f, 1.2f + (i % 4) * 0.1f);
            }
            return InteractionResultHolder.sidedSuccess(st, lv.isClientSide);
        }
        Gear.Link link = st.get(Gear.LINK.get());
        if (link == null) {
            if (!lv.isClientSide) p.displayClientMessage(Component.translatable("qolskills.heart.unlinked").withColor(0xFF8AC8), true);
            return InteractionResultHolder.fail(st);
        }
        if (lv.isClientSide) return InteractionResultHolder.success(st);
        p.getCooldowns().addCooldown(this, 40);
        ServerPlayer t = p.getServer() == null ? null : p.getServer().getPlayerList().getPlayer(link.id());
        if (t == null) {
            p.displayClientMessage(Component.translatable("qolskills.heart.offline", link.name()).withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.consume(st);
        }
        if (t.level() != lv) {
            p.displayClientMessage(Component.translatable("qolskills.heart.dimension", t.getName()).withColor(0xFF8AC8), true);
            return InteractionResultHolder.consume(st);
        }
        Vec3 d = t.getEyePosition().subtract(p.getEyePosition());
        int dist = (int) Math.round(d.length());
        Vec3 n = d.lengthSqr() < 1e-4 ? p.getLookAngle() : d.normalize();
        if (p instanceof ServerPlayer sp) PacketDistributor.sendToPlayer(sp, new Net.HeartPulse((float) n.x, (float) n.y, (float) n.z));
        p.displayClientMessage(Component.translatable("qolskills.heart.pulse", t.getName(), dist).withColor(0xFF8AC8), true);
        lv.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.2f);
        return InteractionResultHolder.consume(st);
    }

    @Override public boolean isFoil(ItemStack st) { return st.has(Gear.LINK.get()); }

    @Override
    public void appendHoverText(ItemStack st, TooltipContext ctx, List<Component> tip, TooltipFlag f) {
        Gear.Link l = st.get(Gear.LINK.get());
        tip.add(l == null ? Component.translatable("qolskills.heart.tip_unlinked").withStyle(ChatFormatting.GRAY)
                : Component.translatable("qolskills.heart.tip_linked", l.name()).withColor(0xFF8AC8));
        tip.add(Component.translatable("item.qolskills.heart_crystal.tip_color").withColor(color(st)));
    }
}
