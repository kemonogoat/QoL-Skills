package com.qolskills.gear;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Cuadro: se pone en paredes, techos y suelos. Shift + clic derecho sobre él para tamaño, imagen y filtro. Al romperlo
 * guarda la imagen y los ajustes y se vuelve a poner igual. También se lleva en la cabeza (o en el slot de cabeza de
 * Curios): la imagen sale en la cara como un cartel de 1x1.
 */
public class CanvasItem extends Item implements Equipable {
    private static final String KEY = "QolCanvas";

    public CanvasItem(Properties p) { super(p); }

    /** El objeto con la imagen y los ajustes de un cuadro. */
    static ItemStack of(Canvas c) {
        ItemStack st = new ItemStack(Gear.CANVAS.get());
        if (c.image().isEmpty()) return st;
        CompoundTag t = new CompoundTag();
        t.put(KEY, c.saved());
        st.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        return st;
    }

    /** Ajustes guardados en el objeto, o null si está en blanco. */
    public static CompoundTag saved(ItemStack st) {
        CustomData d = st.get(DataComponents.CUSTOM_DATA);
        if (d == null || !d.contains(KEY)) return null;
        CompoundTag t = d.copyTag().getCompound(KEY);
        return t.getString("Image").isEmpty() ? null : t;
    }

    @Override
    public void appendHoverText(ItemStack st, TooltipContext ctx, java.util.List<Component> tip, net.minecraft.world.item.TooltipFlag flag) {
        CompoundTag t = saved(st);
        if (t != null) tip.add(Component.translatable("qolskills.canvas.has_image", t.getInt("W"), t.getInt("H")).withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("qolskills.canvas.tip").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("qolskills.canvas.tip_head").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean isFoil(ItemStack st) { return false; }

    @Override
    public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.HEAD; }

    /** Clic derecho al aire: a la cabeza. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack st = p.getItemInHand(hand);
        if (!p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) return InteractionResultHolder.pass(st);
        if (!level.isClientSide) {
            p.setItemSlot(EquipmentSlot.HEAD, st.copyWithCount(1));   // solo uno, aunque lleves varios
            if (!p.getAbilities().instabuild) st.shrink(1);
        }
        p.playSound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1f, 1f);
        return InteractionResultHolder.sidedSuccess(st, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Direction f = ctx.getClickedFace();
        if (ctx.getLevel().isClientSide) return InteractionResult.SUCCESS;
        BlockPos front = ctx.getClickedPos().relative(f);
        Canvas c = new Canvas(Canvases.CANVAS.get(), ctx.getLevel());
        Vec3 at = Vec3.atCenterOf(front).subtract(f.getStepX() * 0.49, f.getStepY() * 0.49, f.getStepZ() * 0.49);   // un pelín delante: luz del bloque de delante
        c.setPos(at);
        c.setup(f, ctx.getHorizontalDirection());
        CompoundTag t = saved(ctx.getItemInHand());
        if (t != null) c.restore(t);
        ctx.getLevel().addFreshEntity(c);
        if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
