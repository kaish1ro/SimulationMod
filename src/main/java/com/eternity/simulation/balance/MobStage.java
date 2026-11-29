package com.eternity.simulation.balance;

import com.eternity.simulation.SimulationSavedData;
import com.eternity.simulation.quests.SimulationQuestState;
import net.minecraft.server.MinecraftServer;

/**
 * Мировые "этапы" прогрессии (0..6, дальше DivineRPG — этапы под него добавим
 * позже) — множитель к HP/урону обычных (не боссовых) мобов в Overworld/Nether/
 * End, растущий по мере прохождения дополнительных измерений. Независимая шкала
 * от {@link WorldTier} (тот пока используется только для капов брони Legendary Monsters).
 *
 * <p>Итоговая формула HP (см. {@code ModEvents.onMobSpawnForScaling}):
 * {@code finalHP = baseHP * stageMultiplier + dailyBonus}, где dailyBonus —
 * +1 HP за каждые 10 дней после убийства дракона, максимум +20 HP. Он
 * прибавляется поверх этапного множителя, а не перемножается с ним.
 *
 * <ol start="0">
 *   <li>Обычный мир.</li>
 *   <li>Убит Ender Dragon.</li>
 *   <li>Пройден Twilight Forest — квест {@code castle_escape} (выход из Final
 *       Castle), тот же триггер, что выдаёт переименованный
 *       {@code twilightforest:progression_end}, см. {@code ModEvents.awardProgressionEnd}.</li>
 *   <li>Пройдены Undergarden и Iceika.</li>
 *   <li>Пройден Blue Skies.</li>
 *   <li>Пройден Aether.</li>
 *   <li>Пройдена часть с Deep and Darker и шахтами.</li>
 * </ol>
 *
 * <p><b>Этапы 3-6 пока не подключены</b> — триггеров прохождения Undergarden/
 * Iceika/Blue Skies/Aether/Deep&amp;Darker в проекте ещё нет, {@link #compute}
 * физически не может вернуть больше {@link #MAX_WIRED_STAGE}. Множители для них
 * уже занесены в таблицу заранее, чтобы не трогать её повторно, когда триггеры
 * появятся — просто поднять MAX_WIRED_STAGE и дописать проверку в compute().
 */
public final class MobStage {

    private MobStage() {}

    private static final double[] MULTIPLIERS = {
        1.00, // 0 — обычный мир
        1.15, // 1 — убит дракон
        1.30, // 2 — пройден Twilight Forest
        1.45, // 3 — пройдены Undergarden и Iceika
        1.65, // 4 — пройден Blue Skies
        1.85, // 5 — пройден Aether
        2.10, // 6 — пройдена часть с Deep and Darker и шахтами
    };

    /** Максимальный этап, до которого реально дотягивается {@link #compute} — см. класс-док. */
    public static final int MAX_WIRED_STAGE = 2;

    /** @return текущий этап (0..{@link #MAX_WIRED_STAGE}) — вычисляется от флагов прогресса, ничего не хранит отдельно. */
    public static int compute(MinecraftServer server) {
        var overworld = server.overworld();
        SimulationSavedData data = SimulationSavedData.get(overworld);
        if (!data.isDragonDefeated()) return 0;
        if (SimulationQuestState.get(overworld).isCompleted("castle_escape")) return 2;
        return 1;
    }

    public static double multiplier(int stage) {
        int clamped = Math.max(0, Math.min(MULTIPLIERS.length - 1, stage));
        return MULTIPLIERS[clamped];
    }
}
