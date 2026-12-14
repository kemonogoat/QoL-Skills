package com.qolskills.revive;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Cadáver de un jugador: guarda TODOS sus ítems (inventario, armadura, mano secundaria y Curios) con el slot donde
 * estaban. No se rompe, no se quema, no lo mueve el agua y se guarda con el mundo. Solo se pierde en el vacío.
 * Cuando se queda sin ningún ítem, desaparece a los 30 segundos.
 */
public class Corpse extends Entity {
    /** Un ítem y dónde estaba: kind 0 = inventario (índice de Inventory), 1 = Curios, 2 = Curios cosmético. */
    public record Entry(int kind, String slot, int index, ItemStack stack) {}

    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(Corpse.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> NAME = SynchedEntityData.defineId(Corpse.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> SLIM = SynchedEntityData.defineId(Corpse.class, EntityDataSerializers.BOOLEAN);

    public final List<Entry> items = new ArrayList<>();
    private int emptyTicks;

    public Corpse(EntityType<? extends Corpse> type, Level level) { super(type, level); }

    public static Corpse of(ServerPlayer p) {
        Corpse c = new Corpse(Revive.CORPSE.get(), p.level());
        c.moveTo(p.getX(), Math.max(p.getY(), p.level().getMinBuildHeight()), p.getZ(), p.getYRot(), 0);
        c.entityData.set(OWNER, Optional.of(p.getUUID()));
        c.entityData.set(NAME, p.getGameProfile().getName());
        return c;
    }

    public Optional<UUID> owner() { return entityData.get(OWNER); }

    public String ownerName() { return entityData.get(NAME); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(OWNER, Optional.empty());
        b.define(NAME, "");
        b.define(SLIM, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (!isNoGravity()) setDeltaMovement(getDeltaMovement().add(0, -0.04, 0));
        Vec3 v = getDeltaMovement();
        move(MoverType.SELF, v);
        setDeltaMovement(onGround() ? Vec3.ZERO : v.multiply(0.6, 0.98, 0.6));
        if (level().isClientSide) return;
        if (items.isEmpty()) {
            if (++emptyTicks >= 600) discard();
        } else emptyTicks = 0;
    }

    // ---- no le pasa nada: ni daño, ni fuego, ni lava, ni corrientes
    @Override public boolean hurt(DamageSource src, float amount) { return false; }
    @Override public boolean isInvulnerable() { return true; }
    @Override public boolean fireImmune() { return true; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean displayFireAnimation() { return false; }
    @Override public boolean shouldBeSaved() { return !isRemoved(); }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (p instanceof ServerPlayer sp) Revive.open(sp, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public Component getName() { return Component.translatable("entity.qolskills.corpse.of", ownerName()); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) entityData.set(OWNER, Optional.of(tag.getUUID("Owner")));
        entityData.set(NAME, tag.getString("Name"));
        emptyTicks = tag.getInt("Empty");
        items.clear();
        ListTag list = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            ItemStack st = ItemStack.parseOptional(registryAccess(), e.getCompound("Item"));
            if (!st.isEmpty()) items.add(new Entry(e.getInt("Kind"), e.getString("Slot"), e.getInt("Index"), st));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        owner().ifPresent(u -> tag.putUUID("Owner", u));
        tag.putString("Name", ownerName());
        tag.putInt("Empty", emptyTicks);
        ListTag list = new ListTag();
        for (Entry en : items) {
            CompoundTag e = new CompoundTag();
            e.putInt("Kind", en.kind());
            e.putString("Slot", en.slot());
            e.putInt("Index", en.index());
            e.put("Item", en.stack().save(registryAccess()));
            list.add(e);
        }
        tag.put("Items", list);
    }
}
