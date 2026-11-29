package com.eternity.simulation.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;

/**
 * Цель мобов разлома (волны 1-3 и overflow-волны): маршировать к дому ближайшего
 * игрока — его точке возрождения (кровать/якорь). Если у игрока дефолтный
 * worldspawn или спавн в другом измерении, {@code fixedTarget == null} и моб идёт
 * к самому ближайшему игроку вживую.
 *
 * <p>Пока цель активна, держит {@code persistentData["rift_traveling"] = true} —
 * по этому флагу {@link RiftEntity} подгружает чанки под мобом, чтобы он не
 * замёрз в невыгруженном коридоре между разломом и базой.
 *
 * <p>Уступает боёвке: если рядом (≤ {@link #MELEE_YIELD_SQ}) есть игрок, цель
 * отключается и родной AI моба может ответить — то есть перехватить марширующего
 * моба по пути можно, но сам он на игроков в стороне не отвлекается.
 */
public class RiftFollowGoal extends Goal {

    private static final double ARRIVE_DIST_SQ = 6.0 * 6.0;
    private static final double MELEE_YIELD_SQ = 8.0 * 8.0;
    private static final int    RECALC_INTERVAL = 20;

    private final Mob mob;
    private final double speed;
    @Nullable private final BlockPos fixedTarget;
    private int recalc;

    public RiftFollowGoal(Mob mob, @Nullable BlockPos fixedTarget, double speed) {
        this.mob = mob;
        this.fixedTarget = fixedTarget;
        this.speed = speed;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Nullable
    private Vec3 resolveTarget() {
        if (fixedTarget != null) return Vec3.atCenterOf(fixedTarget);
        ServerPlayer p = nearestPlayer();
        return p == null ? null : p.position();
    }

    @Nullable
    private ServerPlayer nearestPlayer() {
        if (!(mob.level() instanceof ServerLevel sl)) return null;
        ServerPlayer best = null;
        double bestSq = Double.MAX_VALUE;
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            double d = p.distanceToSqr(mob);
            if (d < bestSq) { bestSq = d; best = p; }
        }
        return best;
    }

    @Override
    public boolean canUse() {
        Vec3 t = resolveTarget();
        if (t == null) return false;
        if (mob.distanceToSqr(t) <= ARRIVE_DIST_SQ) return false;
        ServerPlayer near = nearestPlayer();
        if (near != null && near.distanceToSqr(mob) <= MELEE_YIELD_SQ) return false;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        recalc = 0;
        mob.getPersistentData().putBoolean("rift_traveling", true);
    }

    @Override
    public void stop() {
        mob.getPersistentData().putBoolean("rift_traveling", false);
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (--recalc > 0 && !mob.getNavigation().isDone()) return;
        recalc = RECALC_INTERVAL;
        Vec3 t = resolveTarget();
        if (t != null) mob.getNavigation().moveTo(t.x, t.y, t.z, speed);
    }
}
