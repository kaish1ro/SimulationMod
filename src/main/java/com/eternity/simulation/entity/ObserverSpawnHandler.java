package com.eternity.simulation.entity;

import com.eternity.simulation.ModEntities;
import com.eternity.simulation.SimulationSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraftforge.event.level.ChunkEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Map;

/**
 * Спавн Наблюдателей — по одному странному жителю на КАЖДУЮ деревню Обычного
 * мира (ванильную и любой её биомный аналог из Repurposed Structures — обе
 * группы структур лежат в теге {@code #minecraft:village}).
 *
 * <p>Ловим момент генерации/загрузки чанка, который является ЧАНКОМ-НАЧАЛОМ
 * структуры деревни ({@link StructureStart#getChunkPos()} — этот чанк
 * встречается ровно один раз на деревню, {@code ChunkAccess.getAllStarts()}
 * содержит структуру только в её собственном стартовом чанке, а не в каждом
 * чанке, который она затрагивает). Уже занятые деревни помечаем в
 * {@link SimulationSavedData}, чтобы не заспавнить второго жителя при
 * перезагрузке чанка.
 */
public class ObserverSpawnHandler {

    private static final Logger LOGGER = LogManager.getLogger();

    /** Пул имён для жителей-Наблюдателей — выбирается случайно на каждую деревню.
     *  Только мужские: реплики fallback-сценария написаны в мужском роде
     *  («задумался», «проверял»), с женским именем выглядело бы криво. */
    private static final String[] NAME_POOL = {
        "Питер", "Джейкоб", "Артур", "Уолтер", "Оливер", "Генри", "Томас", "Сэмюэл"
    };

    /** Вызывается вручную из {@code ModEvents} (тот единственный класс, подписанный на шину). */
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (level.dimension() != Level.OVERWORLD) return;

        ChunkAccess chunk = event.getChunk();
        ChunkPos chunkPos = chunk.getPos();

        for (Map.Entry<Structure, StructureStart> e : chunk.getAllStarts().entrySet()) {
            StructureStart start = e.getValue();
            if (start == null || !start.isValid()) continue;
            if (!start.getChunkPos().equals(chunkPos)) continue; // не собственный старт этой структуры

            var structureHolder = level.registryAccess()
                    .registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                    .wrapAsHolder(e.getKey());
            if (!structureHolder.is(StructureTags.VILLAGE)) continue;

            long key = chunkPos.toLong();
            SimulationSavedData data = SimulationSavedData.get(level);
            if (data.isVillageChunkClaimed(key)) continue;
            data.claimVillageChunk(key);

            spawnObserver(level, start.getBoundingBox());
        }
    }

    private static void spawnObserver(ServerLevel level, BoundingBox box) {
        int x = box.getCenter().getX();
        int z = box.getCenter().getZ();
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        BlockPos spawnPos = new BlockPos(x, y, z);

        ObserverEntity observer = ModEntities.OBSERVER.get().create(level);
        if (observer == null) {
            LOGGER.error("[Simulation] Failed to create ObserverEntity");
            return;
        }

        String name = NAME_POOL[level.random.nextInt(NAME_POOL.length)];
        observer.setCustomName(Component.literal(name).withStyle(ChatFormatting.DARK_GRAY));

        observer.moveTo(spawnPos.getX() + 0.5, y, spawnPos.getZ() + 0.5, 0f, 0f);
        level.addFreshEntity(observer);

        LOGGER.info("[Simulation] Observer '{}' spawned in village at {}", name, spawnPos);
    }
}
