package com.eternity.simulation.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Скейл HP боссов (тег {@code simulation:scaled_bosses}) по числу игроков,
 * реально участвовавших в конкретном бою — вместо старого глобального
 * "сколько игроков заходило за последние 3 дня" ({@code ModEvents.getBossScale}).
 *
 * <p>Правила:
 * <ul>
 *   <li>До спавна — считаем игроков, замеченных в радиусе {@link #RADIUS} от
 *       точки спавна за последние 10 реальных минут (переживает выход из игры —
 *       выйти прямо перед призывом не помогает избежать учёта).</li>
 *   <li>При спавне N фиксируется ВНУТРИ сущности босса ({@code getPersistentData()},
 *       переживает выгрузку чанка/перезапуск сервера без своего кода сохранения).</li>
 *   <li>Во время боя — раз в секунду проверяем живых игроков (не spectator) в
 *       радиусе {@link #RADIUS} от ТЕКУЩЕЙ позиции босса. N только растёт,
 *       никогда не уменьшается до смерти/деспавна.</li>
 *   <li>При росте N добавляем игрокам HP-разницу, а не сохраняем процент:
 *       {@code newCurrentHP = oldCurrentHP + (newMaxHP - oldMaxHP)} — уже
 *       нанесённый урон остаётся нанесённым, но нельзя ослабить босса соло и
 *       позвать группу на лёгкий добивающий удар.</li>
 *   <li>Урон босса НЕ масштабируется вообще — только HP.</li>
 * </ul>
 */
public final class BossPlayerScaleManager {

    private BossPlayerScaleManager() {}

    public static final double RADIUS = 128.0;
    private static final long PRE_SPAWN_WINDOW_MS = 10 * 60 * 1000L;

    private static final String NBT_TRACKED = "sim_boss_scale_tracked";
    private static final String NBT_BASE_HP = "sim_boss_scale_base_hp";
    private static final String NBT_N       = "sim_boss_scale_n";
    private static final String NBT_PLAYERS = "sim_boss_scale_players";

    private record PositionSample(ResourceKey<Level> dimension, Vec3 pos, long timeMs) {}

    /** Скользящая история позиций игроков (не spectator) за последние 10 минут. */
    private static final Map<UUID, Deque<PositionSample>> positionHistory = new ConcurrentHashMap<>();

    /** UUID → измерение для сущностей боссов, за которыми сейчас следим. */
    private static final Map<UUID, ResourceKey<Level>> trackedBosses = new ConcurrentHashMap<>();

    // ─── Вызывается из ModEvents.onServerTick ────────────────────────────────

    /** Раз в ~5 секунд — записывает позиции всех онлайн не-spectator игроков. */
    public static void samplePlayerPositions(MinecraftServer server) {
        long now = System.currentTimeMillis();
        long cutoff = now - PRE_SPAWN_WINDOW_MS;

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            positionHistory
                .computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>())
                .addLast(new PositionSample(p.level().dimension(), p.position(), now));
        }

        // Подрезаем историю всех известных игроков (в т.ч. офлайн — их запись
        // просто состарится и сама исчезнет за 10 минут, ничего специально
        // удалять при выходе из игры не нужно).
        Iterator<Map.Entry<UUID, Deque<PositionSample>>> it = positionHistory.entrySet().iterator();
        while (it.hasNext()) {
            Deque<PositionSample> deque = it.next().getValue();
            while (!deque.isEmpty() && deque.peekFirst().timeMs() < cutoff) {
                deque.pollFirst();
            }
            if (deque.isEmpty()) it.remove();
        }
    }

    private static Set<UUID> playersSeenNear(ResourceKey<Level> dimension, Vec3 center) {
        long cutoff = System.currentTimeMillis() - PRE_SPAWN_WINDOW_MS;
        double r2 = RADIUS * RADIUS;
        Set<UUID> result = new HashSet<>();
        for (Map.Entry<UUID, Deque<PositionSample>> e : positionHistory.entrySet()) {
            for (PositionSample s : e.getValue()) {
                if (s.timeMs() < cutoff || !s.dimension().equals(dimension)) continue;
                if (s.pos().distanceToSqr(center) <= r2) {
                    result.add(e.getKey());
                    break;
                }
            }
        }
        return result;
    }

    // ─── Спавн босса ──────────────────────────────────────────────────────────

    /**
     * Вызывается вместо старого {@code applyBossScale} при входе в мир мобa из
     * тега scaled_bosses. Читает базовый HP из уже применённых атрибутов (важно:
     * должно отработать ПОСЛЕ любых fixed-override хендлеров вроде
     * {@code TwilightForestScale}/{@code AlexsCavesBalanceEvents} — обычный
     * NORMAL-приоритет, те уже стоят на HIGH).
     */
    public static void onBossSpawn(Mob mob, ServerLevel level) {
        CompoundTag data = mob.getPersistentData();
        if (data.getBoolean(NBT_TRACKED)) {
            // Уже инициализирован раньше (перезагрузка чанка и т.п.) — просто
            // возобновляем слежение, ничего не пересчитываем.
            trackedBosses.put(mob.getUUID(), level.dimension());
            return;
        }

        var maxHpAttr = mob.getAttribute(Attributes.MAX_HEALTH);
        double baseHp = maxHpAttr != null ? maxHpAttr.getBaseValue() : mob.getMaxHealth();

        Set<UUID> initial = playersSeenNear(level.dimension(), mob.position());
        int n = Math.max(1, initial.size());

        data.putBoolean(NBT_TRACKED, true);
        data.putDouble(NBT_BASE_HP, baseHp);
        data.putInt(NBT_N, n);
        writePlayerSet(data, initial);

        if (maxHpAttr != null && n > 1) {
            double newHp = baseHp * Math.pow(1.5, n - 1);
            maxHpAttr.setBaseValue(newHp);
            mob.setHealth((float) newHp);
        }

        trackedBosses.put(mob.getUUID(), level.dimension());
    }

    // ─── Во время боя ─────────────────────────────────────────────────────────

    /** Раз в секунду — проверяем живых игроков рядом с каждым отслеживаемым боссом. */
    public static void tickTrackedBosses(MinecraftServer server) {
        if (trackedBosses.isEmpty()) return;

        Iterator<Map.Entry<UUID, ResourceKey<Level>>> it = trackedBosses.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ResourceKey<Level>> e = it.next();
            ServerLevel level = server.getLevel(e.getValue());
            if (level == null) { it.remove(); continue; }

            Entity entity = level.getEntity(e.getKey());
            if (!(entity instanceof Mob mob) || !mob.isAlive()) { it.remove(); continue; }

            CompoundTag data = mob.getPersistentData();
            if (!data.getBoolean(NBT_TRACKED)) { it.remove(); continue; }

            Set<UUID> known = readPlayerSet(data);
            java.util.List<ServerPlayer> nearbyNow = level.getEntitiesOfClass(
                ServerPlayer.class, mob.getBoundingBox().inflate(RADIUS), p -> !p.isSpectator());

            boolean grew = false;
            for (ServerPlayer p : nearbyNow) {
                if (known.add(p.getUUID())) grew = true;
            }
            if (!grew) continue;

            double baseHp = data.getDouble(NBT_BASE_HP);
            int oldN = data.getInt(NBT_N);
            int newN = known.size();
            if (newN <= oldN) continue; // N монотонно растёт — подстраховка

            double oldMax = baseHp * Math.pow(1.5, oldN - 1);
            double newMax = baseHp * Math.pow(1.5, newN - 1);

            var maxHpAttr = mob.getAttribute(Attributes.MAX_HEALTH);
            if (maxHpAttr != null) {
                double newCurrent = mob.getHealth() + (newMax - oldMax);
                maxHpAttr.setBaseValue(newMax);
                mob.setHealth((float) Math.min(newMax, newCurrent));
            }

            data.putInt(NBT_N, newN);
            writePlayerSet(data, known);
        }
    }

    // ─── Восстановление после рестарта сервера ────────────────────────────────

    /** Однократно на старте сервера — находим уже помеченных боссов и возобновляем слежение. */
    public static void rediscoverAfterRestart(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity e : level.getAllEntities()) {
                if (e instanceof Mob mob && mob.isAlive() && mob.getPersistentData().getBoolean(NBT_TRACKED)) {
                    trackedBosses.put(mob.getUUID(), level.dimension());
                }
            }
        }
    }

    // ─── NBT helpers ────────────────────────────────────────────────────────

    private static void writePlayerSet(CompoundTag data, Set<UUID> players) {
        long[] arr = new long[players.size() * 2];
        int i = 0;
        for (UUID u : players) {
            arr[i++] = u.getMostSignificantBits();
            arr[i++] = u.getLeastSignificantBits();
        }
        data.putLongArray(NBT_PLAYERS, arr);
    }

    private static Set<UUID> readPlayerSet(CompoundTag data) {
        long[] arr = data.getLongArray(NBT_PLAYERS);
        Set<UUID> result = new HashSet<>();
        for (int i = 0; i + 1 < arr.length; i += 2) {
            result.add(new UUID(arr[i], arr[i + 1]));
        }
        return result;
    }
}
