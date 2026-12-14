package com.qolskills.pets;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/** Comportamiento de mascota para animales que no lo traen (zorros, cabras, caballos...). */
final class PetGoals {
    private PetGoals() {}

    static ServerPlayer owner(Mob m) {
        UUID o = Pets.owner(m);
        if (o == null || m.getServer() == null) return null;
        ServerPlayer p = m.getServer().getPlayerList().getPlayer(o);
        return p != null && p.level() == m.level() && !p.isSpectator() ? p : null;
    }

    /** Quieta: bloquea el resto de movimientos (pasear, huir...). */
    static final class Stay extends Goal {
        private final Mob mob;

        Stay(Mob m) { mob = m; setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP)); }

        @Override public boolean canUse() { return Pets.isPet(mob) && Pets.sitting(mob); }

        @Override public void start() { mob.getNavigation().stop(); }
    }

    /** Siempre quiere volver con el dueño; si se queda lejos (o no puede llegar) se teletransporta a su lado. */
    static final class Follow extends Goal {
        private final Mob mob;
        private ServerPlayer owner;
        private int recalc;

        Follow(Mob m) { mob = m; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        private boolean free() {
            return Pets.isPet(mob) && !Pets.sitting(mob) && !mob.isLeashed() && !mob.isVehicle() && !mob.isPassenger();
        }

        @Override
        public boolean canUse() {
            if (!free()) return false;
            owner = owner(mob);
            return owner != null && mob.distanceToSqr(owner) > 6 * 6;
        }

        @Override
        public boolean canContinueToUse() {
            return free() && owner != null && owner.isAlive() && owner.level() == mob.level() && mob.distanceToSqr(owner) > 2.5 * 2.5;
        }

        @Override public void start() { recalc = 0; }

        @Override
        public void stop() {
            owner = null;
            mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            mob.getLookControl().setLookAt(owner, 10f, mob.getMaxHeadXRot());
            if (--recalc > 0) return;
            recalc = 10;
            if (mob.distanceToSqr(owner) > 14 * 14) { teleport(mob, owner); return; }
            double speed = mob instanceof net.minecraft.world.entity.animal.horse.AbstractHorse ? 1.6 : 1.25;
            boolean ok = mob.getNavigation().moveTo(owner, speed);
            try {   // animales con "cerebro" (cabras, camellos, axolotes...): se lo decimos a su memoria
                if (mob.getBrain().checkMemory(MemoryModuleType.WALK_TARGET, net.minecraft.world.entity.ai.memory.MemoryStatus.REGISTERED))
                    mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(owner, (float) speed, 2));
                ok = true;
            } catch (Throwable ignored) {}
            if (!ok && mob.distanceToSqr(owner) > 8 * 8) teleport(mob, owner);
        }
    }

    /** Como el FollowOwnerGoal de los lobos: un sitio libre y con suelo cerca del dueño. */
    static boolean teleport(Mob mob, ServerPlayer owner) {
        BlockPos base = owner.blockPosition();
        for (int i = 0; i < 12; i++) {
            int dx = mob.getRandom().nextIntBetweenInclusive(-3, 3), dz = mob.getRandom().nextIntBetweenInclusive(-3, 3);
            if (Math.abs(dx) < 2 && Math.abs(dz) < 2) continue;
            for (int dy = 1; dy >= -1; dy--) {
                BlockPos p = base.offset(dx, dy, dz);
                if (WalkNodeEvaluator.getPathTypeStatic(mob, p.mutable()) != PathType.WALKABLE) continue;
                if (!mob.level().noCollision(mob, mob.getBoundingBox().move(p.getX() + 0.5 - mob.getX(), p.getY() - mob.getY(), p.getZ() + 0.5 - mob.getZ()))) continue;
                mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, mob.getYRot(), mob.getXRot());
                mob.getNavigation().stop();
                mob.resetFallDistance();
                return true;
            }
        }
        return false;
    }
}
