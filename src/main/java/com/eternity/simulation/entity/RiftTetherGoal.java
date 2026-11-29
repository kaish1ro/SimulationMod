package com.eternity.simulation.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Цель мобов разлома (волны 4+): не отходить далеко от разлома. Активируется,
 * когда моб вышел за горизонтальный радиус {@code maxRadius} или поднялся/
 * опустился выше {@code maxHeight} по Y от якоря разлома — и тянет его обратно
 * к центру. Прежде всего для летающих существ, чтобы они не улетали и не
 * терялись, пока игрок не подошёл к разлому.
 *
 * <p>Гистерезис: активируется на границе радиуса, но отпускает только когда моб
 * вернулся заметно внутрь — чтобы не дёргаться на самой границе.
 */
public class RiftTetherGoal extends Goal {

    private final Mob mob;
    private final Vec3 anchor;
    private final double maxRadiusSq;
    private final double maxHeight;
    private final double speed;
    private int recalc;

    public RiftTetherGoal(Mob mob, BlockPos riftPos, double maxRadius, double maxHeight, double speed) {
        this.mob = mob;
        this.anchor = Vec3.atCenterOf(riftPos);
        this.maxRadiusSq = maxRadius * maxRadius;
        this.maxHeight = maxHeight;
        this.speed = speed;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    private double horizontalSq() {
        double dx = mob.getX() - anchor.x;
        double dz = mob.getZ() - anchor.z;
        return dx * dx + dz * dz;
    }

    private double verticalAbs() {
        return Math.abs(mob.getY() - anchor.y);
    }

    @Override
    public boolean canUse() {
        return horizontalSq() > maxRadiusSq || verticalAbs() > maxHeight;
    }

    @Override
    public boolean canContinueToUse() {
        // Держим, пока не вернулись комфортно внутрь (60% радиуса / высоты).
        return horizontalSq() > maxRadiusSq * 0.36 || verticalAbs() > maxHeight * 0.6;
    }

    @Override
    public void start() { recalc = 0; }

    @Override
    public void stop() { mob.getNavigation().stop(); }

    @Override
    public void tick() {
        if (--recalc > 0 && !mob.getNavigation().isDone()) return;
        recalc = 20;
        mob.getNavigation().moveTo(anchor.x, anchor.y, anchor.z, speed);
    }
}
