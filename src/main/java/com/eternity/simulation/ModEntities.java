package com.eternity.simulation;

import com.eternity.simulation.entity.ObserverEntity;
import com.eternity.simulation.entity.RiftEntity;
import com.eternity.simulation.entity.MinesBlacksmithEntity;
import com.eternity.simulation.entity.SimulationNPC;
import com.eternity.simulation.entity.WandererEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, SimulationMod.MODID);

    public static final RegistryObject<EntityType<SimulationNPC>> SIMULATION_NPC =
            ENTITY_TYPES.register("simulation_npc", () ->
                    EntityType.Builder.<SimulationNPC>of(SimulationNPC::new, MobCategory.MISC)
                            .sized(0.6f, 1.95f)
                            .clientTrackingRange(10)
                            .build("simulation_npc"));

    public static final RegistryObject<EntityType<com.eternity.simulation.village.PlotGuideEntity>> PLOT_GUIDE =
            ENTITY_TYPES.register("plot_guide", () ->
                    EntityType.Builder.<com.eternity.simulation.village.PlotGuideEntity>of(
                            com.eternity.simulation.village.PlotGuideEntity::new, MobCategory.MISC)
                            .sized(0.6f, 1.95f).clientTrackingRange(16).build("plot_guide"));

    /** Наблюдатель — сквозной AI NPC сборки. */
    public static final RegistryObject<EntityType<ObserverEntity>> OBSERVER =
            ENTITY_TYPES.register("observer", () ->
                    EntityType.Builder.<ObserverEntity>of(ObserverEntity::new, MobCategory.MISC)
                            .sized(0.6f, 1.95f)
                            .clientTrackingRange(10)
                            .build("observer"));

    /** Скиталец — появляется в случайных встречах. */
    public static final RegistryObject<EntityType<WandererEntity>> WANDERER =
            ENTITY_TYPES.register("wanderer", () ->
                    EntityType.Builder.<WandererEntity>of(WandererEntity::new, MobCategory.MISC)
                            .sized(0.6f, 1.95f)
                            .clientTrackingRange(16)
                            .build("wanderer"));

    /** Кузнец из Шахт — уникальный сюжетный NPC первого слоя. */
    public static final RegistryObject<EntityType<MinesBlacksmithEntity>> MINES_BLACKSMITH =
            ENTITY_TYPES.register("mines_blacksmith", () ->
                    EntityType.Builder.<MinesBlacksmithEntity>of(MinesBlacksmithEntity::new, MobCategory.MISC)
                            .sized(0.85f, 2.1f)
                            .clientTrackingRange(16)
                            .updateInterval(3)
                            .build("mines_blacksmith"));

    /**
     * Разлом — огромная трещина в небе.
     * {@code sized(2f, 6f)} — маленький хитбокс (физика выключена),
     * рендерер рисует визуал на 50 блоков.
     * {@code clientTrackingRange(256)} — виден с очень большого расстояния.
     */
    public static final RegistryObject<EntityType<RiftEntity>> RIFT =
            ENTITY_TYPES.register("rift", () ->
                    EntityType.Builder.<RiftEntity>of(RiftEntity::new, MobCategory.MISC)
                            .sized(2f, 6f)
                            .clientTrackingRange(256)
                            .build("rift"));
}
