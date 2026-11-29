package com.eternity.simulation.village;

import com.eternity.simulation.ModEntities;
import com.eternity.simulation.SimulationMod;
import com.eternity.simulation.SimulationSavedData;
import com.eternity.simulation.entity.SpawnHelper;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SimulationMod.MODID)
public final class PlotVillageManager {
    private static final ResourceLocation TEMPLATE = new ResourceLocation("simulation", "plot_village");
    private static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME,
            new ResourceLocation("simulation", "plot_village"));
    // A permutation visits all cells once. It is independent of exploration order.
    private static final int GRID = 96;
    private static final int CELLS = GRID * GRID;

    public static BlockPos target(PlotVillageData data) {
        return data.origin.offset(53, 36, 64);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getPlayerList().getPlayers().isEmpty()) return;
        ServerLevel level = server.overworld();
        if (level.getGameTime() % 20 != 0) return;
        PlotVillageData data = PlotVillageData.get(level);
        if (data.spawn == null) {
            data.spawn = level.getSharedSpawnPos().immutable();
            data.setDirty();
        }
        if (data.searchVersion < 2) {
            if (data.origin == null) {
                data.searched = 0;
                data.suitable = 0;
                data.checkedChunks = 0;
            }
            data.searchVersion = 2;
            data.setDirty();
        }
        if (data.origin == null) {
            for (int i = 0; i < 8 && data.searched < CELLS && data.origin == null; i++) search(level, data);
            return;
        }
        if (!data.ready) {
            placeNextChunk(level, data);
            return;
        }
        boolean dragon = SimulationSavedData.get(level).isDragonDefeated();
        for (ServerPlayer player : level.players()) {
            BlockPos pos = player.blockPosition();
            if (pos.getX() >= data.origin.getX() && pos.getX() < data.origin.getX() + 107
                    && pos.getZ() >= data.origin.getZ() && pos.getZ() < data.origin.getZ() + 128
                    && Math.abs(pos.getY() - target(data).getY()) < 24 && !data.discovered) {
                data.discovered = true;
                data.setDirty();
            }
        }
        if (data.guide != null && level.getEntity(data.guide) == null) {
            data.guide = null;
            data.setDirty();
        }
        if (dragon || data.guide != null) return;
        if (data.discovered) {
            BlockPos center = target(data);
            BlockPos home = home(level, data);
            spawnGuide(level, data, home, null);
        } else if (level.getGameTime() >= data.nextEncounter && level.getGameTime() >= 12000) {
            for (ServerPlayer player : level.players()) {
                if (data.mappedPlayers.contains(player.getUUID()) || SpawnHelper.isInCombat(player)
                        || !level.canSeeSky(player.blockPosition()) || player.isSpectator()) continue;
                BlockPos pos = SpawnHelper.findSurface(player, level);
                if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()
                        || !level.getBlockState(pos.below()).isSolid()
                        || !level.getFluidState(pos.below()).isEmpty()) continue;
                spawnGuide(level, data, pos, player);
                break;
            }
        }
    }

    private static void search(ServerLevel level, PlotVillageData data) {
        int cell = (int) Math.floorMod(data.searched * 3571L + Math.floorMod(level.getSeed(), CELLS), CELLS);
        data.searched++;
        data.setDirty();
        int cx = data.spawn.getX() + (cell % GRID - GRID / 2) * 128 + 64;
        int cz = data.spawn.getZ() + (cell / GRID - GRID / 2) * 128 + 64;
        long dx = cx - (long) data.spawn.getX(), dz = cz - (long) data.spawn.getZ();
        if (dx * dx + dz * dz < 3000L * 3000 || dx * dx + dz * dz > 6000L * 6000) return;
        var generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();
        // Only the centre must be oak forest. The footprint may cross a biome boundary.
        int centerHeight = generator.getBaseHeight(cx, cz, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
        if (!generator.getBiomeSource().getNoiseBiome(cx >> 2, centerHeight >> 2, cz >> 2,
                randomState.sampler()).is(BIOMES)) return;
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        int drySamples = 0;
        int[] heights = new int[9];
        int index = 0;
        for (int x : new int[]{cx - 53, cx, cx + 53}) {
            for (int z : new int[]{cz - 64, cz, cz + 63}) {
                int height = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, randomState);
                if (!level.getWorldBorder().isWithinBounds(new BlockPos(x, height, z))) return;
                if (height - floor > 3) return;
                if (floor >= height) drySamples++;
                // The centre, including the meeting point, must be on dry ground.
                if (x == cx && z == cz && floor < height) return;
                min = Math.min(min, floor);
                max = Math.max(max, height);
                heights[index++] = height;
            }
        }
        java.util.Arrays.sort(heights);
        int baseY = heights[4] - 36;
        if (drySamples < 5 || max - min > 24 || baseY < level.getMinBuildHeight() + 1
                || baseY + 74 >= level.getMaxBuildHeight()) return;
        data.suitable++;
        RandomSource chance = RandomSource.create(level.getSeed() ^ cell * 341873128712L);
        if (data.suitable <= 3 && chance.nextFloat() >= 0.25F) return;
        data.origin = new BlockPos(cx - 53, baseY, cz - 64);
        data.setDirty();
        LogUtils.getLogger().info("Plot village selected at {}, suitable attempt {}", data.origin, data.suitable);
    }

    private static void placeNextChunk(ServerLevel level, PlotVillageData data) {
        StructureTemplate template = level.getStructureManager().get(TEMPLATE).orElse(null);
        if (template == null) {
            LogUtils.getLogger().error("Missing plot village template {}", TEMPLATE);
            return;
        }
        int minX = data.origin.getX() >> 4, minZ = data.origin.getZ() >> 4;
        int width = ((data.origin.getX() + 106) >> 4) - minX + 1;
        int depth = ((data.origin.getZ() + 127) >> 4) - minZ + 1;
        if (data.checkedChunks < width * depth) {
            int checkX = minX + data.checkedChunks % width;
            int checkZ = minZ + data.checkedChunks / width;
            if (level.getChunk(checkX, checkZ).getInhabitedTime() > 0) {
                data.origin = null;
                data.checkedChunks = 0;
            } else {
                data.checkedChunks++;
            }
            data.setDirty();
            return;
        }
        int x = minX + data.placedChunks % width;
        int z = minZ + data.placedChunks / width;
        level.getChunk(x, z);
        BoundingBox bounds = new BoundingBox(x * 16, level.getMinBuildHeight(), z * 16,
                x * 16 + 15, level.getMaxBuildHeight() - 1, z * 16 + 15);
        StructurePlaceSettings settings = new StructurePlaceSettings().setBoundingBox(bounds)
                .setIgnoreEntities(true).setKeepLiquids(false);
        if (!template.placeInWorld(level, data.origin, data.origin, settings, level.random, 2)) return;
        data.placedChunks++;
        if (data.placedChunks >= width * depth) data.ready = true;
        data.setDirty();
    }

    public static BlockPos home(ServerLevel level, PlotVillageData data) {
        BlockPos center = target(data);
        for (int radius = 0; radius <= 20; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.abs(x) != radius && Math.abs(z) != radius) continue;
                    for (int y = 34; y <= 47; y++) {
                        BlockPos ground = new BlockPos(center.getX() + x, data.origin.getY() + y, center.getZ() + z);
                        var state = level.getBlockState(ground);
                        if ((state.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
                                || state.is(net.minecraft.world.level.block.Blocks.DIRT_PATH))
                                && level.getBlockState(ground.above()).isAir()
                                && level.getBlockState(ground.above(2)).isAir()) return ground.above();
                    }
                }
            }
        }
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center);
    }

    @SubscribeEvent
    public static void onGuideLoaded(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof PlotGuideEntity guide && event.getLevel() instanceof ServerLevel level) {
            if (!guide.getUUID().equals(PlotVillageData.get(level).guide)) event.setCanceled(true);
        }
    }

    private static void spawnGuide(ServerLevel level, PlotVillageData data, BlockPos pos, ServerPlayer target) {
        PlotGuideEntity guide = ModEntities.PLOT_GUIDE.get().create(level);
        if (guide == null) return;
        guide.targetPlayer = target == null ? null : target.getUUID();
        guide.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        data.guide = guide.getUUID();
        if (!level.addFreshEntity(guide)) data.guide = null;
        data.setDirty();
    }

    public static void giveMap(ServerPlayer player) {
        ServerLevel level = player.server.overworld();
        PlotVillageData data = PlotVillageData.get(level);
        if (!data.ready) return;
        BlockPos pos = target(data);
        ItemStack map = MapItem.create(level, pos.getX(), pos.getZ(), (byte) 2, true, true);
        // Existing preview renderer samples the biome source without generating distant chunks.
        com.eternity.simulation.structures.VoidBlossomMapPreview.render(level, map);
        MapItemSavedData.addTargetDecoration(map, pos, "plot_village", MapDecoration.Type.MANSION);
        map.setHoverName(Component.literal("Карта лесной деревни"));
        if (!player.getInventory().add(map)) player.drop(map, false);
        data.mappedPlayers.add(player.getUUID());
        data.setDirty();
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("simvillage").requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    PlotVillageData data = PlotVillageData.get(ctx.getSource().getServer().overworld());
                    String status = data.origin == null
                            ? "Поиск деревни: " + data.searched + "/" + CELLS + ", подходящих площадок " + data.suitable
                            : "Деревня: " + target(data).toShortString() + " (Верхний мир), "
                                + (data.ready ? "готова" : "размещено чанков " + data.placedChunks);
                    if (data.searched >= CELLS && data.origin == null) status += ". Подходящая площадка в кольце 3000–6000 не найдена.";
                    String message = status;
                    ctx.getSource().sendSuccess(() -> Component.literal(message), false);
                    return 1;
                })
                .then(Commands.literal("locate").executes(ctx -> {
                    PlotVillageData data = PlotVillageData.get(ctx.getSource().getServer().overworld());
                    if (data.origin == null) {
                        ctx.getSource().sendFailure(Component.literal("Деревня ещё ищется. Статус: /simvillage"));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.literal("Верхний мир: " + target(data).toShortString()), false);
                    return 1;
                }))
                .then(Commands.literal("map").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    if (!PlotVillageData.get(player.server.overworld()).ready) {
                        ctx.getSource().sendFailure(Component.literal("Деревня ещё не готова."));
                        return 0;
                    }
                    giveMap(player);
                    return 1;
                })));
    }
}
