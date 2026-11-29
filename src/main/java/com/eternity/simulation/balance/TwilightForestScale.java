package com.eternity.simulation.balance;

/**
 * Плоский скейл HP/урона для измерения Twilight Forest (включая наш Final
 * Castle — он физически стоит в том же измерении). Независим от
 * {@link MobStage} (та шкала работает только в Overworld/Nether/End).
 *
 * <p>Обычные мобы: HP ×{@link #MOB_HP_MULT}, урон ×{@link #MOB_ATTACK_MULT}
 * (по прямому запросу — на урон скейл слабее, чем на HP).
 *
 * <p>Боссы (тег {@code simulation:scaled_bosses}): HP получает пол
 * {@link #BOSS_HP_FLOOR} плюс разницу между исходным HP босса и
 * {@link #BOSS_HP_REFERENCE} (200 — HP ванильного Ender Dragon, общий для мода
 * реперный "тир 1" босс). То есть боссы с исходным HP ≤200 (Naga/Alpha
 * Yeti/Snow Queen — все ровно 200) получают ровно пол 400, а более крупные
 * (Hydra 360) получают 400 + (360-200) = 560. Урон боссов — ×{@link #BOSS_ATTACK_MULT}
 * (та же логика "слабее на урон", без формулы с полом — только множитель).
 *
 * <p>Скейл по числу игроков ({@code ModEvents.applyBossScale},
 * {@code scaled_bosses.json}) НАКЛАДЫВАЕТСЯ поверх этого баффнутого значения,
 * не вместо него — см. {@code ModEvents.onTwilightForestScale}
 * (EventPriority.HIGH, отрабатывает до {@code onBossJoinLevel}).
 */
public final class TwilightForestScale {

    private TwilightForestScale() {}

    public static final double MOB_HP_MULT     = 2.0;
    public static final double MOB_ATTACK_MULT = 1.5;

    public static final double BOSS_HP_FLOOR     = 400.0;
    public static final double BOSS_HP_REFERENCE = 200.0; // Ender Dragon base HP
    public static final double BOSS_ATTACK_MULT  = 1.5;

    public static double bossHp(double baseHp) {
        return BOSS_HP_FLOOR + Math.max(0.0, baseHp - BOSS_HP_REFERENCE);
    }
}
