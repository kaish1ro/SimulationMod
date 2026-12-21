package com.eternity.simulation.village;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;

import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

final class PlotVillageTerrain {
    private static final int VERSION = 21;
    private static final int FLUSH_OVERHANG_VERSION = 21;
    private static final int GRADED_FOUNDATION_VERSION = 20;
    private static final int NATURAL_SLOPE_VERSION = 19;
    private static final int TERRAIN_CLEANUP_VERSION = 18;
    private static final int SUPPORTED_VERGE_VERSION = 17;
    private static final int CONTINUED_SEARCH_VERSION = 16;
    private static final int ADAPTIVE_VERGE_VERSION = 15;
    private static final int EXPANDED_SEARCH_VERSION = 14;
    private static final int VOLUME_PROTECTION_VERSION = 13;
    private static final int SHAPED_TERRAIN_VERSION = 12;
    private static final int EXTENDED_TEMPLATE_VERSION = 11;
    private static final int RANKED_VERSION = 9;
    private static final int DENSE_SEARCH_VERSION = 7;
    private static final int INCREMENTAL_VERSION = 6;
    private static final int WIDE_VERSION = 5;
    private static final int FALLBACK_VERSION = 4;
    private static final int SCULPTED_PLACEMENT_VERSION = 3;
    private static final int STRICT_END = 128;
    private static final int BALANCED_END = 512;
    private static final int LEGACY_FALLBACK_START = 192;
    private static final int WIDTH = 107;
    private static final int LENGTH = 128;
    private static final int HEIGHT = 74;
    private static final int TEMPLATE_MARGIN = 16;
    private static final int EXTENDED_WIDTH = WIDTH + TEMPLATE_MARGIN * 2;
    private static final int EXTENDED_LENGTH = LENGTH + TEMPLATE_MARGIN * 2;
    private static final int PATH_HEIGHT_OFFSET = 100;
    private static final int PROTECT_OUTSKIRTS = 1;
    private static final int PROTECT_FOOTPRINT = 2;
    private static final int LEGACY_COLLAR = 24;
    private static final int WIDE_COLLAR = 56;
    private static final int COLLAR = 32;
    private static final int ADAPTIVE_COLLAR = 48;
    private static final int VALIDATION_COLLAR = 8;
    private static final int VERGE_ROOF_RANGE = 12;
    private static final int VERGE_FLOOR_SEARCH = 5;
    private static final int[][] SLOPE_SAMPLES = {{-3, 0}, {3, 0}, {0, -3}, {0, 3}, {-2, -2}, {-2, 2}, {2, -2}, {2, 2}};
    private static final int PLATFORM_RAMP_RANGE = 9;
    private static final int WELL_VERGE_RANGE = 8;
    private static final int[][] BANK_AXES = {{1, 0}, {0, 1}};
    private static final int GROVE_COLLAR = 56;
    private static final int NATURAL_TRIES = 96;
    private static final int GROUP_SIZE = 48;
    private static final int SURVEY_ROUNDS = 3;
    private static final int SAMPLES_PER_ROUND = 192;
    private static final int FINALISTS_PER_ROUND = 8;
    private static final int INITIAL_FINALISTS = SURVEY_ROUNDS * FINALISTS_PER_ROUND;
    private static final int NEAR_SEARCH_RADIUS = 2000;
    private static final int FAR_SEARCH_RADIUS = 2800;
    private static final int PIPELINE_SIZE = 8;
    private static final int EXHAUSTED = 9216;
    private static final int WRITE_FLAGS = 18;
    private static final ResourceLocation TEMPLATE = new ResourceLocation("simulation", "plot_village_legacy");
    private static final TicketType<ChunkPos> CHUNK_TICKET = TicketType.m_9465_("simulation_village",
            Comparator.comparingLong(ChunkPos::m_45588_), 900);
    private static final Map<ServerLevel, Map<Long, CompletableFuture<ChunkAccess>>> PENDING_CHUNKS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel, SiteGroup> SURVEY_GROUPS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel, SiteWork> ACTIVE_SITES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final List<int[]> SITES = sites(1500, NEAR_SEARCH_RADIUS, 48, false);
    private static final List<int[]> FAR_SITES = sites(NEAR_SEARCH_RADIUS, FAR_SEARCH_RADIUS, 96, true);
    private static final List<SearchPoint> EXPANDED_SEARCH = expandedSearchOrder();
    private static final int NORMAL_SEARCH_ROUNDS =
            (EXPANDED_SEARCH.size() + SAMPLES_PER_ROUND - 1) / SAMPLES_PER_ROUND;
    private static final int GREEN_RESERVE_ROUNDS = 6;
    private static final int[][] SEARCH_SHIFTS = {{16, -16}, {-16, 16}, {0, 0}};
    private static final int[][] EDGES = readEdges("plot-village-edges.txt");
    private static final int[][] EDGE_WATER = readEdges("plot-village-water.txt");

    private PlotVillageTerrain() {}

    static void prepare(PlotVillageData data) {
        if (data.searchVersion >= VERSION || data.ready || data.placedChunks > 0) {
            return;
        }
        if (data.searchVersion >= VOLUME_PROTECTION_VERSION && data.origin != null
                && data.checkedChunks >= ChunkArea.around(data.origin, VALIDATION_COLLAR).count()) return;
        if (data.searchVersion >= CONTINUED_SEARCH_VERSION) {
            data.searchVersion = VERSION;
            data.m_77762_();
            return;
        }
        int nextSite = data.searchVersion == ADAPTIVE_VERGE_VERSION && data.searched >= EXHAUSTED
                ? INITIAL_FINALISTS : 0;
        data.searchVersion = VERSION;
        data.origin = null;
        data.searched = nextSite;
        if (nextSite == 0) data.suitable = 0;
        data.checkedChunks = 0;
        data.m_77762_();
    }

    static void search(ServerLevel level, PlotVillageData data) {
        if (data.searchVersion >= RANKED_VERSION) {
            searchRanked(level, data);
            return;
        }
        int index = data.searched++;
        int count = SITES.size();
        data.m_77762_();
        if (index >= searchLimit(data)) {
            data.searched = EXHAUSTED;
            LogUtils.getLogger().warn("No compatible plot village site within 1500–2000 blocks of the spawn");
            return;
        }

        int start = Math.floorMod(Long.hashCode(level.m_7328_()), count);
        int adjusted = index < BALANCED_END ? index : index - BALANCED_END;
        int[] offset = SITES.get((start + adjusted) % count);
        int[] shift = SEARCH_SHIFTS[Math.min(adjusted / count, SEARCH_SHIFTS.length - 1)];
        int spawnX = data.spawn.m_123341_();
        int spawnZ = data.spawn.m_123343_();
        int west = align(spawnX + offset[0] + shift[0] - WIDTH / 2);
        int north = align(spawnZ + offset[1] + shift[1] - LENGTH / 2);
        if (!withinRing(west + WIDTH / 2 - spawnX, north + LENGTH / 2 - spawnZ)) return;
        var border = level.m_6857_();
        if (!border.m_61937_(new BlockPos(west - COLLAR, 0, north - COLLAR))
                || !border.m_61937_(new BlockPos(west + WIDTH + COLLAR - 1, 0, north + LENGTH + COLLAR - 1))) {
            return;
        }

        int originY = PlotVillageSite.findOriginY(level, west, north, WIDTH, LENGTH, HEIGHT, EDGES, grade(index));
        if (originY == Integer.MIN_VALUE) {
            return;
        }
        data.origin = new BlockPos(west, originY, north);
        data.suitable++;
        data.checkedChunks = 0;
    }

    private record RankedSite(int west, int north, PlotVillageSite.Survey survey) {}
    private record SearchPoint(boolean farther, int index) {}

    private static final class SiteGroup {
        final int index;
        final List<RankedSite> ranked = new ArrayList<>();
        final java.util.Set<Long> unavailable = new java.util.HashSet<>();
        final Map<Long, Integer> validatedChunks = new HashMap<>();
        int sampled;

        SiteGroup(int index) {
            this.index = index;
        }
    }

    private static void searchRanked(ServerLevel level, PlotVillageData data) {
        if (data.searchVersion >= ADAPTIVE_VERGE_VERSION) {
            searchShortlist(level, data);
            return;
        }
        int index = data.searched;
        boolean measured = data.searchVersion >= VOLUME_PROTECTION_VERSION;
        boolean expanded = data.searchVersion >= EXPANDED_SEARCH_VERSION;
        int naturalTries = measured ? GROUP_SIZE : NATURAL_TRIES;
        if (index >= searchLimit(data)) {
            data.searched = EXHAUSTED;
            data.m_77762_();
            SURVEY_GROUPS.remove(level);
            LogUtils.getLogger().warn("No unoccupied plot village footprint within 1500–{} blocks of the spawn",
                    expanded ? FAR_SEARCH_RADIUS : NEAR_SEARCH_RADIUS);
            return;
        }
        if (index < naturalTries && data.suitable >= 3) {
            data.searched = naturalTries;
            data.m_77762_();
            return;
        }
        boolean natural = index < naturalTries;
        int adaptedIndex = Math.max(0, index - naturalTries);
        if (!measured && adaptedIndex >= GROUP_SIZE) adaptedIndex -= GROUP_SIZE;
        int groupIndex = adaptedIndex / GROUP_SIZE;
        SiteGroup group = SURVEY_GROUPS.get(level);
        if (group == null || group.index != groupIndex) {
            group = new SiteGroup(groupIndex);
            SURVEY_GROUPS.put(level, group);
        }
        int groupLength = Math.min(GROUP_SIZE, (expanded ? EXPANDED_SEARCH.size() : SITES.size()) - groupIndex * GROUP_SIZE);
        if (group.sampled < groupLength) {
            RankedSite candidate = surveyPoint(level, data.spawn, groupIndex * GROUP_SIZE + group.sampled++,
                    data.searchVersion >= SHAPED_TERRAIN_VERSION, measured, expanded, false);
            if (candidate != null) group.ranked.add(candidate);
            if (group.sampled == groupLength) group.ranked.sort(Comparator.comparingInt(site -> site.survey().score()));
            return;
        }
        int position = natural ? index % GROUP_SIZE : adaptedIndex % GROUP_SIZE;
        if (position >= group.ranked.size()) {
            data.searched += (natural ? GROUP_SIZE : groupLength) - position;
            data.m_77762_();
            return;
        }
        RankedSite candidate = group.ranked.get(position);
        data.searched++;
        data.m_77762_();
        long siteKey = new ChunkPos(candidate.west() >> 4, candidate.north() >> 4).m_45588_();
        if (group.unavailable.contains(siteKey)) return;
        int y = natural && data.searchVersion < SHAPED_TERRAIN_VERSION ? PlotVillageSite.findOriginY(level, candidate.west(), candidate.north(),
                WIDTH, LENGTH, HEIGHT, EDGES, index < GROUP_SIZE ? 0 : 2) : candidate.survey().originY();
        if (y == Integer.MIN_VALUE) return;
        data.origin = new BlockPos(candidate.west(), y, candidate.north());
        data.suitable++;
        data.checkedChunks = measured && !natural ? group.validatedChunks.getOrDefault(siteKey, 0) : 0;
        LogUtils.getLogger().info("Checking plot village site {} using {} terrain",
                data.origin, natural ? "existing" : "adapted");
    }

    private static void searchShortlist(ServerLevel level, PlotVillageData data) {
        boolean continued = data.searchVersion >= CONTINUED_SEARCH_VERSION;
        if (!continued && data.searched >= INITIAL_FINALISTS) {
            data.searched = EXHAUSTED;
            data.m_77762_();
            SURVEY_GROUPS.remove(level);
            LogUtils.getLogger().warn("No suitable plot village site among the {} finalists", INITIAL_FINALISTS);
            return;
        }
        int round = data.searched / FINALISTS_PER_ROUND;
        SiteGroup group = SURVEY_GROUPS.get(level);
        if (group == null || group.index != round) {
            group = new SiteGroup(round);
            SURVEY_GROUPS.put(level, group);
            if (round == SURVEY_ROUNDS) {
                LogUtils.getLogger().info("Continuing plot village search beyond the initial shortlist");
            }
        }
        if (group.sampled < SAMPLES_PER_ROUND) {
            int sample = group.sampled++;
            int index = round * SAMPLES_PER_ROUND + sample;
            boolean reserve = round >= NORMAL_SEARCH_ROUNDS;
            RankedSite candidate;
            if (reserve) {
                candidate = surveyReserve(level, data.spawn, round - NORMAL_SEARCH_ROUNDS, sample);
            } else {
                candidate = index < EXPANDED_SEARCH.size()
                        ? surveyPoint(level, data.spawn, index, true, true, true, true) : null;
                if (candidate != null && round >= SURVEY_ROUNDS) {
                    candidate = refineSurvey(level, candidate);
                }
            }
            if (candidate != null) group.ranked.add(candidate);
            if (group.sampled == SAMPLES_PER_ROUND) group.ranked.sort(Comparator.comparingInt(site -> site.survey().score()));
            return;
        }
        int position = data.searched % FINALISTS_PER_ROUND;
        if (position >= group.ranked.size()) {
            data.searched = (round + 1) * FINALISTS_PER_ROUND;
            data.m_77762_();
            return;
        }
        RankedSite candidate = group.ranked.get(position);
        data.searched++;
        data.suitable++;
        data.origin = new BlockPos(candidate.west(), candidate.survey().originY(), candidate.north());
        data.checkedChunks = 0;
        data.m_77762_();
        LogUtils.getLogger().info("Checking plot village site {} (round {}, candidate {})",
                data.origin, round + 1, data.suitable);
    }

    private static RankedSite surveyReserve(ServerLevel level, BlockPos spawn, int round, int sample) {
        int band = round < GREEN_RESERVE_ROUNDS ? round : (round - GREEN_RESERVE_ROUNDS) / 2;
        boolean relaxed = round >= GREEN_RESERVE_ROUNDS;
        double angle = 2 * Math.PI * sample / SAMPLES_PER_ROUND + round * 2.39996323;
        int step = 128 + (sample * 53 % 7) * 112;
        int radius = (relaxed ? (round % 2 == 0 ? 1500 : FAR_SEARCH_RADIUS) : FAR_SEARCH_RADIUS)
                + band * 768 + step;
        int west = align(spawn.m_123341_() + (int) Math.round(radius * Math.cos(angle)) - WIDTH / 2);
        int north = align(spawn.m_123343_() + (int) Math.round(radius * Math.sin(angle)) - LENGTH / 2);
        if (!insideSearchBorder(level, west, north, ADAPTIVE_COLLAR)) return null;
        var result = PlotVillageSite.survey(level, west, north, WIDTH, LENGTH, HEIGHT, SHAPED_EDGES, SURFACE,
                true, relaxed);
        return result == null ? null : refineSurvey(level, new RankedSite(west, north, result));
    }

    private static RankedSite refineSurvey(ServerLevel level, RankedSite site) {
        int penalty = PlotVillageSite.terrainPenalty(level, site.west(), site.north(), SURFACE, site.survey().originY());
        if (penalty < 0) return null;
        return new RankedSite(site.west(), site.north(), new PlotVillageSite.Survey(site.survey().originY(),
                site.survey().score() + penalty));
    }

    private static boolean insideSearchBorder(ServerLevel level, int west, int north, int collar) {
        var border = level.m_6857_();
        return border.m_61937_(new BlockPos(west - collar, 0, north - collar))
                && border.m_61937_(new BlockPos(west + WIDTH + collar - 1, 0, north + LENGTH + collar - 1));
    }

    private static RankedSite surveyPoint(ServerLevel level, BlockPos spawn, int index, boolean shaped,
            boolean measured, boolean expanded, boolean adaptive) {
        SearchPoint point = expanded ? EXPANDED_SEARCH.get(index) : new SearchPoint(false, index);
        List<int[]> positions = point.farther() ? FAR_SITES : SITES;
        int start = Math.floorMod(Long.hashCode(level.m_7328_()), positions.size());
        int[] offset = positions.get((start + point.index()) % positions.size());
        int west = align(spawn.m_123341_() + offset[0] - WIDTH / 2);
        int north = align(spawn.m_123343_() + offset[1] - LENGTH / 2);
        int dx = west + WIDTH / 2 - spawn.m_123341_(), dz = north + LENGTH / 2 - spawn.m_123343_();
        if (!(point.farther() ? withinFarRing(dx, dz) : withinRing(dx, dz))) return null;
        int collar = adaptive ? ADAPTIVE_COLLAR : measured ? COLLAR : GROVE_COLLAR;
        if (!insideSearchBorder(level, west, north, collar)) return null;
        var result = PlotVillageSite.survey(level, west, north, WIDTH, LENGTH, HEIGHT,
                shaped ? SHAPED_EDGES : EDGES, shaped ? SURFACE : null, adaptive);
        return result == null ? null : new RankedSite(west, north, result);
    }

    static void accelerate(ServerLevel level) {
        if (level.m_46467_() % 20 == 0) return;
        var data = PlotVillageData.get(level);
        if (data.searchVersion < RANKED_VERSION || data.spawn == null || data.ready
                || !canSearch(data)) return;
        if (data.origin != null) {
            if (level.m_46467_() % 2 == 0) place(level, data);
            return;
        }
        long deadline = System.nanoTime() + 1_300_000L;
        for (int i = 0; i < 10 && data.origin == null && canSearch(data); i++) {
            search(level, data);
            if (System.nanoTime() >= deadline) break;
        }
    }

    static boolean canSearch(PlotVillageData data) {
        if (ReplayMode.stopped(data.searchVersion)) return false;
        return data.searchVersion >= CONTINUED_SEARCH_VERSION || data.searched < EXHAUSTED;
    }

    private static boolean usesReserveTerrain(PlotVillageData data) {
        return data.searchVersion >= CONTINUED_SEARCH_VERSION
                && data.searched > (NORMAL_SEARCH_ROUNDS + GREEN_RESERVE_ROUNDS) * FINALISTS_PER_ROUND;
    }

    private static int searchLimit(PlotVillageData data) {
        if (data.searchVersion >= ADAPTIVE_VERGE_VERSION) return INITIAL_FINALISTS;
        if (data.searchVersion >= EXPANDED_SEARCH_VERSION) return GROUP_SIZE + EXPANDED_SEARCH.size();
        if (data.searchVersion >= VOLUME_PROTECTION_VERSION) return GROUP_SIZE + SITES.size();
        if (data.searchVersion >= RANKED_VERSION) return NATURAL_TRIES + GROUP_SIZE + SITES.size();
        return BALANCED_END + SITES.size() * (data.searchVersion >= DENSE_SEARCH_VERSION ? SEARCH_SHIFTS.length : 1);
    }

    private static int editCollar(PlotVillageData data) {
        return data.searchVersion >= ADAPTIVE_VERGE_VERSION ? ADAPTIVE_COLLAR : COLLAR;
    }

    static int sendStatus(CommandSourceStack source, PlotVillageData data) {
        source.m_288197_(() -> Component.m_237113_(status(data)), false);
        return 1;
    }

    static String status(PlotVillageData data) {
        if (data.searchVersion == ReplayMode.PAUSED) return "Строительство приостановлено. Оставлен исходный рельеф.";
        if (data.searchVersion == ReplayMode.REJECTED)
            return "Площадка не прошла проверку. Отойди от деревни и повтори сброс через утилиту. Подробности в latest.log.";
        if (data.ready) return "Медный Брод готов. Координаты: /simvillage locate";
        if (data.origin != null) {
            if (data.searchVersion >= VOLUME_PROTECTION_VERSION) {
                int validation = ChunkArea.around(data.origin, VALIDATION_COLLAR).count();
                int edits = ChunkArea.around(data.origin, editCollar(data)).count();
                if (data.checkedChunks < validation) {
                    return "Проверка площадки №" + data.suitable + ". Проверено чанков: " + data.checkedChunks + "/" + validation;
                }
                if (data.checkedChunks < validation + edits) {
                    return "Подготовка площадки. Обработано чанков: " + (data.checkedChunks - validation) + "/" + edits;
                }
                if (data.searchVersion >= ADAPTIVE_VERGE_VERSION && data.placedChunks >= edits) {
                    return data.searchVersion >= TERRAIN_CLEANUP_VERSION ? "Зачистка рельефа вокруг Медного Брода."
                            : "Финальная очистка растительности Медного Брода.";
                }
                return "Медный Брод строится. Обработано чанков: " + data.placedChunks + "/" + edits;
            }
            if (data.placedChunks > 0) return "Медный Брод строится. Обработано чанков: " + data.placedChunks;
            if (adapted(data)) return "Проверка площадки №" + data.suitable + " с подгонкой склона. Проверено чанков: " + data.checkedChunks;
            return "Проверка площадки №" + data.suitable + " Медного Брода. Проверено чанков: " + data.checkedChunks;
        }
        int limit = searchLimit(data);
        if (!canSearch(data)) {
            if (data.searchVersion >= ADAPTIVE_VERGE_VERSION)
                return "Поиск завершён. Ни одна из проверенных площадок не подошла. Полных проверок: " + data.suitable;
            int radius = data.searchVersion >= EXPANDED_SEARCH_VERSION ? FAR_SEARCH_RADIUS : NEAR_SEARCH_RADIUS;
            return "Поиск завершён. В радиусе 1500–" + radius + " блоков от спавна ни одна площадка не прошла все проверки."
                    + " Прошли предварительный отбор: " + data.suitable;
        }
        if (data.searchVersion >= CONTINUED_SEARCH_VERSION) {
            return "Поиск Медного Брода. Этап " + (data.searched / FINALISTS_PER_ROUND + 1)
                    + ". Полных проверок: " + data.suitable;
        }
        if (data.searchVersion >= ADAPTIVE_VERGE_VERSION) {
            return "Предварительный отбор площадок. Этап " + (data.searched / FINALISTS_PER_ROUND + 1) + "/" + SURVEY_ROUNDS
                    + ". Полных проверок: " + data.suitable + "/" + limit;
        }
        return "Поиск Медного Брода: " + data.searched + "/" + limit
                + " точек. Прошли предварительный отбор: " + data.suitable;
    }

    private static int grade(int index) {
        return index < STRICT_END ? 0 : index < BALANCED_END ? 1 : 2;
    }

    private static boolean adapted(PlotVillageData data) {
        if (data.searchVersion >= ADAPTIVE_VERGE_VERSION) return true;
        if (data.searchVersion >= VOLUME_PROTECTION_VERSION) return data.searched > GROUP_SIZE;
        return data.searchVersion >= RANKED_VERSION ? data.searched > NATURAL_TRIES
                : data.searchVersion == 8 && data.searched > 4;
    }

    static int align(int coordinate) {
        return (coordinate + 8) & -16;
    }

    static boolean withinRing(int dx, int dz) {
        long distanceSquared = (long) dx * dx + (long) dz * dz;
        return distanceSquared >= 1500L * 1500 && distanceSquared <= (long) NEAR_SEARCH_RADIUS * NEAR_SEARCH_RADIUS;
    }

    static boolean withinFarRing(int dx, int dz) {
        long distanceSquared = (long) dx * dx + (long) dz * dz;
        return distanceSquared > (long) NEAR_SEARCH_RADIUS * NEAR_SEARCH_RADIUS
                && distanceSquared <= (long) FAR_SEARCH_RADIUS * FAR_SEARCH_RADIUS;
    }

    static boolean locatable(PlotVillageData data) {
        return data.origin != null && (data.searchVersion < SCULPTED_PLACEMENT_VERSION || data.ready);
    }

    private static List<int[]> sites(int minimum, int maximum, int step, boolean farther) {
        List<int[]> sites = new ArrayList<>();
        int bound = maximum / step * step;
        for (int x = -bound; x <= bound; x += step) {
            for (int z = -bound; z <= bound; z += step) {
                if (farther ? withinFarRing(x, z) : withinRing(x, z)) {
                    sites.add(new int[] {x, z});
                }
            }
        }
        java.util.Collections.shuffle(sites, new java.util.Random(minimum * 10_000L + maximum));
        return List.copyOf(sites);
    }

    private static List<SearchPoint> expandedSearchOrder() {
        var points = new ArrayList<SearchPoint>();
        int nearby = 0, farther = 0;
        while (nearby < Math.min(2 * GROUP_SIZE, SITES.size())) points.add(new SearchPoint(false, nearby++));
        while (nearby < SITES.size() || farther < FAR_SITES.size()) {
            int farEnd = Math.min(farther + GROUP_SIZE, FAR_SITES.size());
            while (farther < farEnd) points.add(new SearchPoint(true, farther++));
            int nearEnd = Math.min(nearby + GROUP_SIZE, SITES.size());
            while (nearby < nearEnd) points.add(new SearchPoint(false, nearby++));
        }
        return List.copyOf(points);
    }

    static void place(ServerLevel level, PlotVillageData data) {
        if (ReplayMode.stopped(data.searchVersion)) return;
        if (data.searchVersion >= VOLUME_PROTECTION_VERSION) {
            placeMeasured(level, data);
            return;
        }
        BlockPos origin = data.origin;
        int west = origin.m_123341_();
        int north = origin.m_123343_();
        boolean modern = data.searchVersion >= INCREMENTAL_VERSION;
        boolean landscape = data.searchVersion >= WIDE_VERSION;
        int collar = modern ? (adapted(data) ? GROVE_COLLAR : COLLAR) : landscape ? WIDE_COLLAR : LEGACY_COLLAR;
        int minChunkX = (west - collar) >> 4;
        int minChunkZ = (north - collar) >> 4;
        int columns = ((west + WIDTH + collar - 1) >> 4) - minChunkX + 1;
        int rows = ((north + LENGTH + collar - 1) >> 4) - minChunkZ + 1;
        int total = columns * rows;
        long deadline = System.nanoTime() + (modern ? 4_000_000L : 22_000_000L);
        if (modern) {
            placeIncrementally(level, data, minChunkX, minChunkZ, columns, total, deadline);
            return;
        }
        boolean sculpt = data.searchVersion >= FALLBACK_VERSION && data.searched > LEGACY_FALLBACK_START;

        if (data.checkedChunks < total) {
            do {
                int index = data.checkedChunks;
                LevelChunk chunk = level.m_6325_(minChunkX + index % columns, minChunkZ + index / columns);
                if (chunk.m_6319_() > 0 || overlapsStructure(level, chunk, origin)) {
                    data.origin = null;
                    data.checkedChunks = 0;
                    data.m_77762_();
                    return;
                }
                data.checkedChunks++;
            } while (data.checkedChunks < total && System.nanoTime() < deadline);
            data.m_77762_();
            return;
        }

        if (landscape) {
            if (data.placedChunks == 0) {
                StructureTemplate template = getTemplate(level);
                if (template == null) return;
                if (sculpt) {
                    for (int z = north >> 4; z <= (north + LENGTH - 1) >> 4; z++) {
                        for (int x = west >> 4; x <= (west + WIDTH - 1) >> 4; x++) {
                            prepareFoundation(level, origin, x << 4, z << 4);
                        }
                    }
                }
                var settings = new StructurePlaceSettings().m_74392_(true).m_163782_(false);
                if (!template.m_230328_(level, origin, origin, settings, level.f_46441_, 2)) {
                    LogUtils.getLogger().error("Could not place plot village template");
                    return;
                }
                data.placedChunks = 1;
                data.m_77762_();
                return;
            }
            while (data.placedChunks <= total) {
                int index = data.placedChunks - 1;
                int x = (minChunkX + index % columns) << 4;
                int z = (minChunkZ + index / columns) << 4;
                blendChunk(level, origin, x, z, sculpt, true);
                data.placedChunks++;
                data.m_77762_();
                if (System.nanoTime() >= deadline) break;
            }
            if (data.placedChunks > total) {
                PlotVillageLandscape.finish(level, origin, WIDTH, LENGTH);
                markReady(data);
            }
            return;
        }

        StructureTemplate template = getTemplate(level);
        if (template == null) return;
        do {
            int index = data.placedChunks;
            int x = (minChunkX + index % columns) << 4;
            int z = (minChunkZ + index / columns) << 4;
            level.m_6325_(x >> 4, z >> 4);
            if (x + 15 >= west && x < west + WIDTH && z + 15 >= north && z < north + LENGTH) {
                if (sculpt) {
                    prepareFoundation(level, origin, x, z);
                }
                int y = origin.m_123342_();
                BoundingBox box = new BoundingBox(x, y, z, x + 15, y + HEIGHT - 1, z + 15);
                var settings = new StructurePlaceSettings().m_74381_(box).m_74392_(true).m_163782_(false);
                template.m_230328_(level, origin, origin, settings, level.f_46441_, 2);
            }
            blendChunk(level, origin, x, z, sculpt, false);
            data.placedChunks++;
            data.m_77762_();
        } while (data.placedChunks < total && System.nanoTime() < deadline);
        if (data.placedChunks >= total) {
            markReady(data);
        }
    }

    private static StructureTemplate getTemplate(ServerLevel level) {
        StructureTemplate template = level.m_215082_().m_230407_(TEMPLATE).orElse(null);
        if (template == null) LogUtils.getLogger().error("Missing plot village template {}", TEMPLATE);
        return template;
    }

    private record ChunkArea(int minX, int minZ, int columns, int count) {
        static ChunkArea around(BlockPos origin, int collar) {
            int west = origin.m_123341_(), north = origin.m_123343_();
            int minX = (west - collar) >> 4, minZ = (north - collar) >> 4;
            int columns = ((west + WIDTH + collar - 1) >> 4) - minX + 1;
            int rows = ((north + LENGTH + collar - 1) >> 4) - minZ + 1;
            return new ChunkArea(minX, minZ, columns, columns * rows);
        }

        int x(int index) { return minX + index % columns; }
        int z(int index) { return minZ + index / columns; }
    }

    private record ColumnProtection(java.util.BitSet excluded, String rejection) {}
    private static final ColumnProtection UNPROTECTED = new ColumnProtection(new java.util.BitSet(), null);
    private enum TerrainPass { SURVEY, PLAN_PILLARS, PILLARS, FRAGMENTS, RESURVEY, PLAN_PITS, PITS, SLOTS, BANKS, RELIEF,
        BAND_SURVEY, BAND_BUILD }
    private static final TerrainPass[] TERRAIN_PASSES = TerrainPass.values();

    private static final class SiteWork {
        final BlockPos origin;
        final boolean adaptive;
        final boolean gradedFoundation;
        final int[] puddles;
        final Map<Long, ColumnProtection> protection = new HashMap<>();
        final Map<Long, List<BoundingBox>> structurePieces = new HashMap<>();
        final Map<Long, List<BlockPos>> wells = new HashMap<>();
        final Map<Long, int[]> originalGround = new HashMap<>();
        final java.util.Set<ChunkPos> tickets = new java.util.HashSet<>();
        boolean finishing;
        int cleanedChunks;
        HarmonicVerge harmonic;
        VergeSprings springs;
        int surveyedChunks;
        PlotVillageCleanup cleanup;
        int terrainPass;
        int terrainChunk;

        SiteWork(BlockPos origin, boolean adaptive, boolean gradedFoundation) {
            this.origin = origin;
            this.adaptive = adaptive;
            this.gradedFoundation = gradedFoundation;
            this.puddles = adaptive ? new int[1] : null;
        }

        ColumnProtection get(ServerLevel level, ChunkAccess chunk, int x, int z) {
            return protection.computeIfAbsent(chunk.m_7697_().m_45588_(),
                    key -> measureProtection(level, chunk, origin, x, z, adaptive, pieces(level, chunk)));
        }

        private List<BoundingBox> pieces(ServerLevel level, ChunkAccess chunk) {
            return structurePieces.computeIfAbsent(chunk.m_7697_().m_45588_(),
                    key -> structureBoxes(level, chunk));
        }

        List<BoundingBox> platforms(ServerLevel level, ChunkAccess chunk, int x, int z) {
            var boxes = new java.util.LinkedHashSet<BoundingBox>();
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                var nearby = dx == 0 && dz == 0 ? chunk : level.m_7726_().m_7131_((x >> 4) + dx, (z >> 4) + dz);
                if (nearby == null) continue;
                for (var box : pieces(level, nearby)) {
                    if (box.m_71019_(x - PLATFORM_RAMP_RANGE, z - PLATFORM_RAMP_RANGE,
                            x + 15 + PLATFORM_RAMP_RANGE, z + 15 + PLATFORM_RAMP_RANGE)) boxes.add(box);
                }
            }
            return List.copyOf(boxes);
        }

        void recordWells(ServerLevel level, ChunkAccess chunk, int chunkX, int chunkZ) {
            wells.computeIfAbsent(chunk.m_7697_().m_45588_(), key -> findWellBases(level, chunk, chunkX, chunkZ));
        }

        void recordGround(ServerLevel level, int x, int z) {
            long key = new ChunkPos(x >> 4, z >> 4).m_45588_();
            if (originalGround.containsKey(key)) return;
            int[] heights = new int[256];
            for (int dz = 0; dz < 16; dz++) for (int dx = 0; dx < 16; dx++) {
                heights[dx + dz * 16] = PlotVillageLandscape.ground(level, x + dx, z + dz);
            }
            originalGround.put(key, heights);
        }

        int originalHeight(int x, int z, int fallback) {
            int[] heights = originalGround.get(new ChunkPos(x >> 4, z >> 4).m_45588_());
            return heights == null ? fallback : heights[columnIndex(x, z)];
        }

        int slopeGround(int x, int z, int ground) {
            int[] samples = new int[SLOPE_SAMPLES.length + 1];
            samples[0] = ground;
            int count = 1;
            for (int[] offset : SLOPE_SAMPLES) {
                int xx = x + offset[0], zz = z + offset[1];
                int localX = xx - origin.m_123341_(), localZ = zz - origin.m_123343_();
                if (localX >= 0 && localX < WIDTH && localZ >= 0 && localZ < LENGTH) continue;
                int height = originalHeight(xx, zz, Integer.MIN_VALUE);
                if (height != Integer.MIN_VALUE) samples[count++] = height;
            }
            if (count < 4) return ground;
            java.util.Arrays.sort(samples, 0, count);
            return samples[count / 2];
        }

        List<BlockPos> nearbyWells(ServerLevel level, ChunkAccess chunk, int x, int z) {
            var nearby = new ArrayList<BlockPos>();
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                var position = new ChunkPos((x >> 4) + dx, (z >> 4) + dz);
                var known = wells.get(position.m_45588_());
                if (known == null) {
                    var source = dx == 0 && dz == 0 ? chunk : level.m_7726_().m_7131_(position.f_45578_, position.f_45579_);
                    if (source == null) continue;
                    recordWells(level, source, x + dx * 16, z + dz * 16);
                    known = wells.get(position.m_45588_());
                }
                nearby.addAll(known);
            }
            return nearby;
        }

        private List<BlockPos> findWellBases(ServerLevel level, ChunkAccess chunk, int chunkX, int chunkZ) {
            var found = new ArrayList<BlockPos>();
            var pos = new BlockPos.MutableBlockPos();
            int west = origin.m_123341_(), north = origin.m_123343_();
            for (int dz = 0; dz < 16; dz++) for (int dx = 0; dx < 16; dx++) {
                int x = chunkX + dx, z = chunkZ + dz;
                if (x >= west && x < west + WIDTH && z >= north && z < north + LENGTH) continue;
                int top = chunk.m_5885_(Heightmap.Types.OCEAN_FLOOR, dx, dz);
                for (int y = top - 1; y >= Math.max(level.m_141937_(), top - 9); y--) {
                    if (chunk.m_8055_(pos.m_122178_(x, y + 1, z)).m_60713_(Blocks.f_49990_)
                            && chunk.m_8055_(pos.m_122178_(x, y, z)).m_60734_() instanceof BrushableBlock) {
                        found.add(new BlockPos(x, y + 2, z));
                        break;
                    }
                }
            }
            return List.copyOf(found);
        }

        void releaseTickets(ServerLevel level) {
            for (var position : tickets) level.m_7726_().m_8438_(CHUNK_TICKET, position, 0, position);
        }
    }

    private static void placeMeasured(ServerLevel level, PlotVillageData data) {
        BlockPos origin = data.origin;
        boolean adaptive = data.searchVersion >= ADAPTIVE_VERGE_VERSION;
        boolean gradedVerge = data.searchVersion >= CONTINUED_SEARCH_VERSION;
        boolean supportedVerge = data.searchVersion >= SUPPORTED_VERGE_VERSION;
        boolean naturalSlope = data.searchVersion >= NATURAL_SLOPE_VERSION;
        ChunkArea site = ChunkArea.around(origin, VALIDATION_COLLAR);
        SiteWork work = ACTIVE_SITES.get(level);
        if (work == null || !work.origin.equals(origin)) {
            work = new SiteWork(origin, adaptive, data.searchVersion >= GRADED_FOUNDATION_VERSION);
            ACTIVE_SITES.put(level, work);
            if (adaptive && data.checkedChunks < site.count()) data.checkedChunks = 0;
            if (naturalSlope && data.checkedChunks <= site.count() && data.placedChunks == 0
                    && !Boolean.getBoolean("simulation.copperFord.classicVerge")) {
                int padding = ADAPTIVE_COLLAR + 2;
                work.springs = new VergeSprings();
                work.harmonic = new HarmonicVerge(origin.m_123341_() - padding, origin.m_123343_() - padding,
                        WIDTH + 2 * padding, LENGTH + 2 * padding);
            }
        }
        ChunkArea edits = ChunkArea.around(origin, editCollar(data));
        boolean checking = data.checkedChunks < site.count();
        boolean clearing = !checking && data.checkedChunks < site.count() + edits.count();
        // The extra read-only pass never advances the saved clearing cursor.
        // Reloading during capture simply recaptures the whole height field.
        boolean survey = !checking && work.harmonic != null && work.surveyedChunks < edits.count();
        if (clearing && !survey && work.springs != null) {
            work.springs.apply(level::m_8055_, (pos, state) -> level.m_7731_(pos, state, WRITE_FLAGS),
                    pos -> level.m_186469_(pos, level.m_8055_(pos).m_60819_().m_76152_(), 1), work.harmonic);
            work.springs = null;
        }
        if (!checking && !survey && work.harmonic != null && !work.harmonic.ready()) return;
        ChunkArea area = checking ? site : edits;
        int start = survey ? work.surveyedChunks : checking ? data.checkedChunks
                : clearing ? data.checkedChunks - site.count() : data.placedChunks;
        int end = Math.min(area.count(), start + (adaptive && checking ? 4 : PIPELINE_SIZE));
        int grade = adapted(data) ? 2 : 0;
        long deadline = System.nanoTime() + 4_000_000L;
        for (int index = start; index < end; index++) {
            int cx = area.x(index), cz = area.z(index), x = cx << 4, z = cz << 4;
            boolean next = index == (survey ? work.surveyedChunks : checking ? data.checkedChunks
                    : clearing ? data.checkedChunks - site.count() : data.placedChunks);
            if (!mayEditChunk(origin, x, z, checking ? 6 : adaptive ? ADAPTIVE_COLLAR : 29)) {
                if (next && survey) work.surveyedChunks++;
                else if (next) advance(data, checking || clearing);
                continue;
            }
            if (adaptive) work.tickets.add(new ChunkPos(cx, cz));
            ChunkAccess chunk = requestChunk(level, cx, cz);
            if (chunk == null || !next) continue;
            if (checking) {
                String rejection = PlotVillageSite.checkChunk(level, chunk, x, z, origin,
                        WIDTH, LENGTH, SHAPED_EDGES, SURFACE, grade, true, work.puddles, usesReserveTerrain(data),
                        work.gradedFoundation);
                if (rejection == null) rejection = work.get(level, chunk, x, z).rejection();
                if (rejection != null) {
                    rejectMeasured(level, data, cx, cz, grade, rejection);
                    return;
                }
            } else {
                ColumnProtection protection = work.get(level, chunk, x, z);
                var wells = gradedVerge ? work.nearbyWells(level, chunk, x, z) : List.<BlockPos>of();
                var platforms = adaptive && (!clearing || work.harmonic != null)
                        ? work.platforms(level, chunk, x, z) : List.<BoundingBox>of();
                if (clearing) {
                    if (naturalSlope) work.recordGround(level, x, z);
                    blendCompact(level, origin, x, z, true, true, true, true, null, null, protection.excluded(),
                            adaptive, platforms, gradedVerge, supportedVerge, wells, naturalSlope ? work : null, survey);
                } else {
                    var skippedApron = new java.util.BitSet();
                    int[] offsets = new int[256];
                    blendCompact(level, origin, x, z, true, false, true, true, skippedApron, offsets, protection.excluded(),
                            adaptive, platforms, gradedVerge, supportedVerge, wells, naturalSlope ? work : null, false);
                    if (!placeTile(level, origin, x, z, true, true, true, skippedApron, offsets, adaptive)) return;
                }
            }
            if (survey) work.surveyedChunks++;
            else advance(data, checking || clearing);
            if (System.nanoTime() >= deadline) break;
        }
        if (data.placedChunks == edits.count()) {
            if (!work.finishing) {
                PlotVillageLandscape.finish(level, origin, WIDTH, LENGTH, true, true);
                work.finishing = true;
            }
            if (data.searchVersion >= TERRAIN_CLEANUP_VERSION && !cleanPlacedTerrain(level, work, edits, naturalSlope,
                    data.searchVersion >= FLUSH_OVERHANG_VERSION)) return;
            if (adaptive && !cleanPlacedVegetation(level, work, edits)) return;
            if (work.harmonic != null) {
                LogUtils.getLogger().info("Copper Ford natural verge: {} fence anchors, {} total anchors, {} adjusted targets",
                        work.harmonic.fenceCount(), work.harmonic.anchorCount(), work.harmonic.relaxedColumns());
            }
            markReady(data);
            PENDING_CHUNKS.remove(level);
            SURVEY_GROUPS.remove(level);
            finishSiteWork(level);
        }
    }

    private static boolean cleanPlacedTerrain(ServerLevel level, SiteWork work, ChunkArea area, boolean naturalSlope,
            boolean flushOverhangs) {
        if (work.terrainPass == TERRAIN_PASSES.length) return true;
        // A resumed build can have no cached harmonic survey. The band makes
        // its own survey and can safely complete in that case.
        boolean bandEnabled = VergeBand.enabled(naturalSlope, Boolean.getBoolean("simulation.copperFord.classicVerge"));
        if (work.cleanup == null) {
            work.cleanup = new PlotVillageCleanup(area.minX() << 4, area.minZ() << 4, area.columns() << 4,
                    (area.count() / area.columns()) << 4, work.origin.m_123342_() + 16);
        }
        long deadline = System.nanoTime() + 3_000_000L;
        int end = Math.min(area.count(), work.terrainChunk + PIPELINE_SIZE);
        while (work.terrainChunk < end) {
            int cx = area.x(work.terrainChunk), cz = area.z(work.terrainChunk), x = cx << 4, z = cz << 4;
            ChunkAccess chunk = requestChunk(level, cx, cz);
            work.tickets.add(new ChunkPos(cx, cz));
            if (chunk == null) return false;
            switch (TERRAIN_PASSES[work.terrainPass]) {
                case SURVEY -> work.cleanup.capture(level, x, z, terrainColumns(level, work, chunk, x, z));
                case PLAN_PILLARS -> {
                    work.cleanup.planPillars(x, z);
                    if (flushOverhangs) work.cleanup.planOverhangs(level, x, z, (xx, zz) -> overhangEdgeHeight(work.origin, xx, zz));
                }
                case PILLARS -> work.cleanup.trimPillars(level, x, z, (xx, zz) -> cleanupEdgeHeight(work.origin, xx, zz),
                        naturalSlope ? (xx, zz) -> work.originalHeight(xx, zz, Integer.MIN_VALUE) : null);
                case FRAGMENTS -> work.cleanup.removeFragments(level, x, z);
                case RESURVEY -> work.cleanup.capture(level, x, z, null);
                case PLAN_PITS -> work.cleanup.planPits(level, x, z);
                case PITS -> work.cleanup.fill(level, x, z, (xx, zz) -> cleanupRoadHeight(work.origin, xx, zz));
                case SLOTS -> {
                    // Close narrow gaps before smoothing can erode the two rims.
                    if (naturalSlope && work.harmonic != null) {
                        if (work.terrainChunk == 0) work.cleanup.markChanges(
                                (xx, zz) -> work.originalHeight(xx, zz, Integer.MIN_VALUE),
                                (xx, zz) -> reliefColumn(work.origin, xx, zz, 14));
                        for (int zz = z; zz < z + 16; zz++) for (int xx = x; xx < x + 16; xx++)
                            work.cleanup.sealSlot(level, xx, zz);
                    }
                }
                case BANKS -> {
                    if (naturalSlope && work.harmonic != null) work.cleanup.capture(level, x, z, null);
                }
                case RELIEF -> {
                    if (naturalSlope && work.harmonic != null) {
                        if (work.terrainChunk == 0) work.cleanup.planRelief(
                                (xx, zz) -> work.originalHeight(xx, zz, Integer.MIN_VALUE),
                                (xx, zz) -> reliefColumn(work.origin, xx, zz, 18));
                        work.cleanup.applyRelief(level, x, z);
                    }
                }
                case BAND_SURVEY -> {
                    if (bandEnabled) {
                        var candidates = terrainColumns(level, work, chunk, x, z);
                        for (int i=candidates.nextSetBit(0); i>=0; i=candidates.nextSetBit(i+1)) {
                            int xx=x+i%16, zz=z+i/16;
                            if (!reliefColumn(work.origin, xx, zz, VergeBand.OUTER)) candidates.clear(i);
                        }
                        work.cleanup.surveyBand(level, x, z, candidates,
                                (xx, zz) -> vergeDistance(work.origin, xx, zz));
                    }
                }
                case BAND_BUILD -> {
                    if (bandEnabled && chunk.m_6319_()==0)
                        work.cleanup.finishBand(level, x, z, work.pieces(level, chunk));
                }
            }
            work.terrainChunk++;
            if (System.nanoTime() >= deadline) break;
        }
        if (work.terrainChunk == area.count()) {
            work.terrainPass++;
            work.terrainChunk = 0;
        }
        return work.terrainPass == TERRAIN_PASSES.length;
    }

    private static java.util.BitSet terrainColumns(ServerLevel level, SiteWork work, ChunkAccess chunk, int x, int z) {
        var result = new java.util.BitSet(256);
        var protectedColumns = work.get(level, chunk, x, z).excluded();
        var wells = work.nearbyWells(level, chunk, x, z);
        int west = work.origin.m_123341_(), north = work.origin.m_123343_();
        if (chunk.m_6319_() > 0) return result;
        for (int dz = 0; dz < 16; dz++) for (int dx = 0; dx < 16; dx++) {
            int i = dx + dz * 16;
            if (protectedColumns.get(i)) continue;
            int xx = x + dx, zz = z + dz;
            int localX = xx - west, localZ = zz - north;
            int outsideX = Math.max(0, Math.max(-localX, localX - WIDTH + 1));
            int outsideZ = Math.max(0, Math.max(-localZ, localZ - LENGTH + 1));
            double distance = Math.hypot(outsideX, outsideZ);
            if (distance == 0 || distance >= transitionReach(xx, zz, localZ >= LENGTH, true)) continue;
            if (wells.stream().anyMatch(well -> Math.abs(well.m_123341_() - xx) <= 5
                    && Math.abs(well.m_123343_() - zz) <= 5)) continue;
            result.set(i);
        }
        return result;
    }

    private static double vergeDistance(BlockPos origin, int x, int z) {
        int dx = x - origin.m_123341_(), dz = z - origin.m_123343_();
        return Math.hypot(Math.max(0, Math.max(-dx, dx - WIDTH + 1)),
                Math.max(0, Math.max(-dz, dz - LENGTH + 1)));
    }

    private static boolean reliefColumn(BlockPos origin, int x, int z, int radius) {
        int dx = x - origin.m_123341_(), dz = z - origin.m_123343_();
        double d = vergeDistance(origin, x, z);
        if (d <= 1.5 || d > radius) return false;
        int profile = apronProfile(dx, dz);
        return profile < 0 || profile < PATH_HEIGHT_OFFSET && !roadShoulder(dx, dz, profile);
    }

    private static int cleanupRoadHeight(BlockPos origin, int x, int z) {
        int profile = apronProfile(x - origin.m_123341_(), z - origin.m_123343_());
        return profile >= PATH_HEIGHT_OFFSET ? origin.m_123342_() + profile - PATH_HEIGHT_OFFSET : -1000;
    }

    private static int overhangEdgeHeight(BlockPos origin, int x, int z) {
        int dx = x - origin.m_123341_(), dz = z - origin.m_123343_();
        int profile = apronProfile(dx, dz);
        if (profile >= PATH_HEIGHT_OFFSET || profile >= 0 && roadShoulder(dx, dz, profile)) return Integer.MIN_VALUE;
        return cleanupEdgeHeight(origin, x, z);
    }

    private static int cleanupEdgeHeight(BlockPos origin, int x, int z) {
        int dx = x - origin.m_123341_(), dz = z - origin.m_123343_();
        int ex = Math.max(0, Math.min(WIDTH - 1, dx)), ez = Math.max(0, Math.min(LENGTH - 1, dz));
        if (Math.hypot(dx - ex, dz - ez) > VERGE_ROOF_RANGE) return Integer.MIN_VALUE;
        return origin.m_123342_() + PlotVillageSite.edgeAt(SHAPED_EDGES, WIDTH, LENGTH, dx, dz, ex, ez);
    }

    private static boolean cleanPlacedVegetation(ServerLevel level, SiteWork work, ChunkArea area) {
        if (work.cleanedChunks == 0 && work.cleanup != null) work.cleanup.beginFinalCheck();
        long deadline = System.nanoTime() + 3_000_000L;
        int end = Math.min(area.count(), work.cleanedChunks + PIPELINE_SIZE);
        while (work.cleanedChunks < end) {
            int cx = area.x(work.cleanedChunks), cz = area.z(work.cleanedChunks);
            int x = cx << 4, z = cz << 4;
            if (mayEditChunk(work.origin, x, z, ADAPTIVE_COLLAR)) {
                ChunkAccess chunk = requestChunk(level, cx, cz);
                work.tickets.add(new ChunkPos(cx, cz));
                if (chunk == null) return false;
                var protection = work.get(level, chunk, x, z);
                if (work.harmonic != null && work.cleanup != null && mayEditChunk(work.origin, x, z, 24)) {
                    for (int zz = z; zz < z + 16; zz++) for (int xx = x; xx < x + 16; xx++)
                        if (reliefColumn(work.origin, xx, zz, 24)) work.cleanup.recheckSurface(level, xx, zz);
                }
                PlotVillageLandscape.cleanVegetationChunk(level, chunk, x, z, work.origin, WIDTH, LENGTH, protection.excluded());
                if (work.harmonic != null && work.cleanup != null && mayEditChunk(work.origin, x, z, 24)) {
                    for (int zz = z; zz < z + 16; zz++) for (int xx = x; xx < x + 16; xx++) {
                        if (!reliefColumn(work.origin, xx, zz, 24)) continue;
                        int y = level.m_6924_(Heightmap.Types.WORLD_SURFACE, xx, zz) - 1;
                        var p = new BlockPos(xx, y, zz);
                        var state = level.m_8055_(p);
                        // A mineshaft bounding box may include the sky. Keep its blocks
                        // protected, removing only a snow layer directly over air.
                        if (VergeRelief.removeLooseSnow(PlotVillageLandscape.snowLayer(state), chunk.m_6319_() > 0,
                                level.m_8055_(p.m_7495_()).m_60795_(), vergeDistance(work.origin, xx, zz))) {
                            level.m_7731_(p, Blocks.f_50016_.m_49966_(), WRITE_FLAGS);
                        }
                        if (VergeRelief.nestY(y, PlotVillageLandscape.snowLayer(state)) != y) {
                            p = p.m_7495_();
                            state = level.m_8055_(p);
                        }
                        if (state.m_60734_() instanceof net.minecraft.world.level.block.BeehiveBlock
                                && net.minecraft.core.registries.BuiltInRegistries.f_256975_.m_7981_(
                                        state.m_60734_()).toString().equals("minecraft:bee_nest")) {
                            work.cleanup.lowerNest(level, p);
                        }
                        work.cleanup.finishPinhole(level, xx, zz);
                    }
                }
            }
            work.cleanedChunks++;
            if (System.nanoTime() >= deadline) break;
        }
        return work.cleanedChunks == area.count();
    }

    private static void advance(PlotVillageData data, boolean checking) {
        if (checking) data.checkedChunks++;
        else data.placedChunks++;
        data.m_77762_();
    }

    private static void finishSiteWork(ServerLevel level) {
        var work = ACTIVE_SITES.remove(level);
        if (work != null) work.releaseTickets(level);
    }

    private static void rejectMeasured(ServerLevel level, PlotVillageData data, int cx, int cz, int grade, String rejection) {
        LogUtils.getLogger().info("Plot village site {} rejected at chunk {}, {}: {}", data.origin, cx, cz, rejection);
        var group = SURVEY_GROUPS.get(level);
        if (group != null && data.searchVersion < ADAPTIVE_VERGE_VERSION) {
            long key = new ChunkPos(data.origin).m_45588_();
            if (grade == 0 && (rejection.equals("edge height difference") || rejection.equals("interior relief"))) {
                group.validatedChunks.put(key, data.checkedChunks);
            } else {
                group.unavailable.add(key);
            }
        }
        // Never silently switch sites during a comparison on the same seed.
        if (data.searchVersion == ReplayMode.REBUILD) data.searchVersion = ReplayMode.REJECTED;
        else data.origin = null;
        data.checkedChunks = 0;
        finishSiteWork(level);
        PENDING_CHUNKS.remove(level);
        data.m_77762_();
    }

    private static boolean mayEditChunk(BlockPos origin, int x, int z, int reach) {
        int west = origin.m_123341_(), north = origin.m_123343_();
        int dx = Math.max(0, Math.max(west - x - 15, x - (west + WIDTH - 1)));
        int dz = Math.max(0, Math.max(north - z - 15, z - (north + LENGTH - 1)));
        return dx * dx + dz * dz <= reach * reach;
    }

    private static void placeIncrementally(ServerLevel level, PlotVillageData data, int minX, int minZ,
            int columns, int total, long deadline) {
        BlockPos origin = data.origin;
        boolean checking = data.checkedChunks < total;
        boolean adapt = adapted(data);
        boolean extended = data.searchVersion >= EXTENDED_TEMPLATE_VERSION;
        boolean shaped = data.searchVersion >= SHAPED_TERRAIN_VERSION;
        // Finish site validation before touching trees. Persist the clearing cursor across reloads.
        if (!checking && data.placedChunks == 0 && data.checkedChunks < 2 * total) {
            int cursor = data.checkedChunks - total;
            do {
                int cx = minX + cursor % columns;
                int cz = minZ + cursor / columns;
                ChunkAccess chunk = requestChunk(level, cx, cz);
                if (chunk == null) break;
                int protectedArea = shaped ? protection(level, chunk, origin, cx << 4, cz << 4) : 0;
                if (protectedArea == 0) {
                    blendCompact(level, origin, cx << 4, cz << 4, adapt, true, extended, shaped, null, null);
                } else if (protectedArea == PROTECT_OUTSKIRTS && containsFootprint(origin, cx << 4, cz << 4)) {
                    clearFootprintTrees(level, origin, cx << 4, cz << 4);
                }
                data.checkedChunks++;
                data.m_77762_();
            } while (++cursor < total && System.nanoTime() < deadline);
            return;
        }
        int current = checking ? data.checkedChunks : data.placedChunks;
        int end = Math.min(current + PIPELINE_SIZE, total);
        int terrainGrade = data.searchVersion >= RANKED_VERSION ? (data.searched <= GROUP_SIZE ? 0 : 2) : grade(Math.max(0, data.searched - 1));
        for (int index = current; index < end; index++) {
            int cx = minX + index % columns;
            int cz = minZ + index / columns;
            ChunkAccess chunk = requestChunk(level, cx, cz);
            if (chunk == null || (checking ? data.checkedChunks : data.placedChunks) != index) continue;
            int protectedArea = shaped ? protection(level, chunk, origin, cx << 4, cz << 4) : 0;
            if (checking) {
                String protection = shaped ? protectedArea == PROTECT_FOOTPRINT ? "protected footprint" : null
                        : chunk.m_6319_() > 0 ? "inhabited chunk"
                        : overlapsStructure(level, chunk, origin) ? "structure overlap" : null;
                String rejection = protection != null ? protection
                        : PlotVillageSite.checkChunk(level, chunk, cx << 4, cz << 4, origin,
                                WIDTH, LENGTH, EDGES, shaped ? SURFACE : FOOTPRINT, terrainGrade, shaped);
                if (rejection != null) {
                    LogUtils.getLogger().info("Plot village site {} rejected at chunk {}, {}: {}",
                            origin, cx, cz, rejection);
                    var group = SURVEY_GROUPS.get(level);
                    if (group != null && (!shaped || !rejection.equals("edge height difference"))) {
                        group.unavailable.add(new ChunkPos(origin).m_45588_());
                    }
                    data.origin = null;
                    data.checkedChunks = 0;
                    PENDING_CHUNKS.remove(level);
                    data.m_77762_();
                    return;
                }
                data.checkedChunks++;
            } else if (protectedArea == PROTECT_OUTSKIRTS && !containsFootprint(origin, cx << 4, cz << 4)) {
                data.placedChunks++;
            } else {
                int x = cx << 4;
                int z = cz << 4;
                int margin = extended ? TEMPLATE_MARGIN : 0;
                int tileX = x - origin.m_123341_() + margin;
                int tileZ = z - origin.m_123343_() + margin;
                var skippedApron = new java.util.BitSet();
                int[] apronOffsets = shaped ? new int[256] : null;
                if (protectedArea == PROTECT_OUTSKIRTS) {
                    for (int dz = 0; dz < 16; dz++) for (int dx = 0; dx < 16; dx++) {
                        if (apronProfile(tileX + dx - margin, tileZ + dz - margin) >= 0) {
                            skippedApron.set(columnIndex(x + dx, z + dz));
                        }
                    }
                } else if (extended) {
                    blendCompact(level, origin, x, z, adapt, false, true, shaped, skippedApron, apronOffsets);
                }
                if (!placeTile(level, origin, x, z, extended, adapt, shaped, skippedApron, apronOffsets, false)) return;
                if (!extended) blendCompact(level, origin, x, z, adapt, false, false, false, null, null);
                data.placedChunks++;
            }
            data.m_77762_();
            if (System.nanoTime() >= deadline) break;
        }
        if (data.placedChunks == total) {
            PlotVillageLandscape.finish(level, origin, WIDTH, LENGTH, extended, shaped);
            markReady(data);
            PENDING_CHUNKS.remove(level);
            SURVEY_GROUPS.remove(level);
        }
    }

    private static boolean placeTile(ServerLevel level, BlockPos origin, int x, int z, boolean extended,
            boolean adapt, boolean shaped, java.util.BitSet skipped, int[] offsets, boolean grassVerge) {
        int margin = extended ? TEMPLATE_MARGIN : 0;
        int tileX = x - origin.m_123341_() + margin, tileZ = z - origin.m_123343_() + margin;
        if (tileX < 0 || tileX >= WIDTH + 2 * margin || tileZ < 0 || tileZ >= LENGTH + 2 * margin
                || extended && !hasExtendedTile(tileX, tileZ)) return true;
        BlockPos base = new BlockPos(x, origin.m_123342_(), z);
        String tiles = extended ? "plot_village_extended_tiles/" : "plot_village_tiles/";
        var key = new ResourceLocation("simulation", tiles + (tileX >> 4) + "_" + (tileZ >> 4));
        StructureTemplate tile = level.m_215082_().m_230407_(key).orElse(null);
        if (tile == null) {
            LogUtils.getLogger().error("Missing plot village tile {}", key);
            return false;
        }
        // The expanded capture already has resolved connections. A neighbour
        // update here may break signs, ladders or vines supported by the next
        // tile. Keep their captured shapes during placement across chunk seams.
        var settings = new StructurePlaceSettings().m_74381_(new BoundingBox(
                x, base.m_123342_(), z, x + 15, base.m_123342_() + HEIGHT - 1, z + 15))
                .m_74392_(!extended).m_163782_(false).m_74402_(extended);
        if (shaped || !skipped.isEmpty()) settings.m_74383_(new PlaceApronColumns(skipped, offsets, grassVerge ? origin : null));
        if (adapt || extended) prepareFoundation(level, origin, x, z, extended);
        if (!tile.m_230328_(level, base, base, settings, level.f_46441_, extended ? WRITE_FLAGS : 2)) {
            LogUtils.getLogger().error("Could not place plot village tile {}", key);
            return false;
        }
        if (!extended) finishTemplateTerrain(level, origin, tileX, tileZ);
        return true;
    }

    private static final class PlaceApronColumns extends StructureProcessor {
        private final java.util.BitSet skipped;
        private final int[] verticalOffsets;
        private final BlockPos grassVergeOrigin;

        private PlaceApronColumns(java.util.BitSet skipped, int[] verticalOffsets, BlockPos grassVergeOrigin) {
            this.skipped = skipped;
            this.verticalOffsets = verticalOffsets;
            this.grassVergeOrigin = grassVergeOrigin;
        }

        @Override
        public StructureTemplate.StructureBlockInfo m_7382_(net.minecraft.world.level.LevelReader level,
                BlockPos origin, BlockPos pivot, StructureTemplate.StructureBlockInfo input,
                StructureTemplate.StructureBlockInfo placed, StructurePlaceSettings settings) {
            BlockPos pos = placed.f_74675_();
            int column = columnIndex(pos.m_123341_(), pos.m_123343_());
            if (skipped.get(column)) return null;
            int shift = verticalOffsets == null ? 0 : verticalOffsets[column];
            BlockState state = apronGrass(grassVergeOrigin, pos, placed.f_74676_());
            if (shift == 0 && state == placed.f_74676_()) return placed;
            return new StructureTemplate.StructureBlockInfo(pos.m_7918_(0, shift, 0), state, placed.f_74677_());
        }

        @Override
        protected StructureProcessorType<?> m_6953_() {
            return StructureProcessorType.f_74461_;
        }
    }

    private static BlockState apronGrass(BlockPos origin, BlockPos pos, BlockState state) {
        if (origin == null || !state.m_60713_(Blocks.f_50546_)) return state;
        int profile = apronProfile(pos.m_123341_() - origin.m_123341_(), pos.m_123343_() - origin.m_123343_());
        return profile >= 0 && profile < PATH_HEIGHT_OFFSET && pos.m_123342_() == origin.m_123342_() + profile
                ? Blocks.f_50440_.m_49966_() : state;
    }

    private static int columnIndex(int x, int z) {
        return (x & 15) + 16 * (z & 15);
    }

    private static ChunkAccess requestChunk(ServerLevel level, int x, int z) {
        var cache = level.m_7726_();
        var position = new ChunkPos(x, z);
        cache.m_8387_(CHUNK_TICKET, position, 0, position);
        var queue = PENDING_CHUNKS.computeIfAbsent(level, unused -> new HashMap<>());
        long key = position.m_45588_();
        ChunkAccess resident = cache.m_7131_(x, z);
        if (resident != null) {
            queue.remove(key);
            return resident;
        }
        // Forge's public future method waits when called on the server thread.
        var pending = queue.computeIfAbsent(key, unused -> CompletableFuture
                .supplyAsync(() -> cache.m_8431_(x, z, ChunkStatus.f_62326_, true))
                .thenCompose(result -> result)
                .handle((result, failure) -> {
                    if (failure != null) {
                        LogUtils.getLogger().debug("Could not request plot village chunk {}", position, failure);
                        return null;
                    }
                    return result.left().orElse(null);
                }));
        if (!pending.isDone()) return null;
        queue.remove(key);
        ChunkAccess chunk = pending.getNow(null);
        return chunk instanceof ImposterProtoChunk wrapper ? wrapper.m_62768_() : chunk;
    }

    private static void finishTemplateTerrain(ServerLevel level, BlockPos origin, int tileX, int tileZ) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int z = tileZ; z < Math.min(tileZ + 16, LENGTH); z++) {
            for (int x = tileX; x < Math.min(tileX + 16, WIDTH); x++) {
                int xx = origin.m_123341_() + x, zz = origin.m_123343_() + z;
                if (x == WIDTH - 1 && EDGE_WATER[1][z] >= 0) {
                    int bank = origin.m_123342_() + EDGE_WATER[1][z];
                    for (int y = origin.m_123342_(); y <= bank; y++) {
                        pos.m_122178_(xx, y, zz);
                        if (level.m_8055_(pos).m_60713_(Blocks.f_49990_))
                            level.m_7731_(pos, (y == bank ? Blocks.f_50440_ : Blocks.f_50493_).m_49966_(), WRITE_FLAGS);
                    }
                }
                if (x < 1 || x >= 23 || z < 40 || z > 123) continue;
                // Keep the exposed mine portal and its approach open.
                double portal = Math.min(1, Math.max(0, (Math.hypot((x - 11) * .85, (z - 77) * .66) - 8) / 7));
                int ground = PlotVillageLandscape.ground(level, xx, zz);
                double t = x / 23.0;
                double shoulder = Math.sin(Math.PI * t) * (4 + 1.4 * Math.sin(z * .12));
                double rim = EDGES[0][z] * (1 - t) + (42 + 2 * Math.sin(z * .09)) * t + shoulder;
                double fade = Math.min(1, Math.min((z - 40) / 9.0, (123 - z) / 9.0));
                int target = ground + (int)Math.round(Math.max(0, origin.m_123342_() + rim - ground) * portal * fade);
                target = Math.min(target, origin.m_123342_() + MINE_CLEARANCE[z - 40][x]);
                if (target <= ground || PlotVillageLandscape.protectedColumn(level, xx, zz, ground)) continue;
                boolean clear = true;
                for (int y = ground + 1; y <= target; y++) {
                    var state = level.m_8055_(pos.m_122178_(xx, y, zz));
                    if (!state.m_60795_() && !state.m_247087_() && !PlotVillageLandscape.plant(state)) { clear = false; break; }
                }
                if (!clear) continue;
                for (int y = ground + 1; y <= target; y++)
                    level.m_7731_(pos.m_122178_(xx, y, zz), (y == target ? Blocks.f_50440_
                            : y >= target - 3 ? Blocks.f_50493_ : Blocks.f_50069_).m_49966_(), WRITE_FLAGS);
            }
        }
    }

    private static void blendCompact(ServerLevel level, BlockPos origin, int chunkX, int chunkZ,
            boolean adapt, boolean clearTrees, boolean extended, boolean shaped,
            java.util.BitSet skippedApron, int[] verticalOffsets) {
        blendCompact(level, origin, chunkX, chunkZ, adapt, clearTrees, extended, shaped, skippedApron, verticalOffsets,
                UNPROTECTED.excluded(), false, List.of(), false, false, List.of(), null, false);
    }

    private static void blendCompact(ServerLevel level, BlockPos origin, int chunkX, int chunkZ,
            boolean adapt, boolean clearTrees, boolean extended, boolean shaped,
            java.util.BitSet skippedApron, int[] verticalOffsets, java.util.BitSet protectedColumns, boolean adaptive,
            List<BoundingBox> platforms, boolean gradedVerge, boolean supportedVerge, List<BlockPos> wells,
            SiteWork mountain, boolean survey) {
        int west = origin.m_123341_();
        int north = origin.m_123343_();
        int[][] palette = shaped && !gradedVerge ? PlotVillageSite.palette(level) : null;
        for (int z = chunkZ; z < chunkZ + 16; z++) {
            for (int x = chunkX; x < chunkX + 16; x++) {
                int localX = x - west;
                int localZ = z - north;
                int edgeX = Math.max(0, Math.min(WIDTH - 1, localX));
                int edgeZ = Math.max(0, Math.min(LENGTH - 1, localZ));
                double distance = Math.hypot(localX - edgeX, localZ - edgeZ);
                int column = columnIndex(x, z);
                if (protectedColumns.get(column)) {
                    if (!clearTrees && extended && apronProfile(localX, localZ) >= 0) skippedApron.set(column);
                    continue;
                }
                if (distance == 0) {
                    if (clearTrees && !survey) clearTreeColumn(level, x, z, level.m_6924_(Heightmap.Types.WORLD_SURFACE, x, z) - 1);
                    continue;
                }
                double reach = transitionReach(x, z, localZ >= LENGTH, adaptive);
                if (distance >= reach) continue;
                int authored = extended ? apronProfile(localX, localZ) : -1;
                boolean path = authored >= PATH_HEIGHT_OFFSET;
                if (path) authored -= PATH_HEIGHT_OFFSET;
                int ground = shaped || clearTrees ? PlotVillageLandscape.ground(level, x, z) : 0;
                boolean nearFence = adaptive && distance <= VERGE_ROOF_RANGE;
                int biomeY = nearFence ? Math.max(origin.m_123342_() + SURFACE[edgeZ][edgeX], ground) : ground;
                if (shaped && !gradedVerge && !PlotVillageSite.compatibleSurface(level, new BlockPos(x, biomeY, z), palette)) {
                    if (!clearTrees && authored >= 0) skippedApron.set(column);
                    continue;
                }

                int[][] edges = shaped ? SHAPED_EDGES : EDGES;
                double smoothEdge = smoothEdge(edges, localX, localZ, edgeX, edgeZ, distance);
                if (!shaped && distance <= 3) {
                    int water = PlotVillageSite.edgeAt(EDGE_WATER, WIDTH, LENGTH, localX, localZ, edgeX, edgeZ);
                    int leftWater = PlotVillageSite.edgeAt(EDGE_WATER, WIDTH, LENGTH, localX, localZ,
                            Math.max(0, edgeX - 1), Math.max(0, edgeZ - 1));
                    int rightWater = PlotVillageSite.edgeAt(EDGE_WATER, WIDTH, LENGTH, localX, localZ,
                            Math.min(WIDTH - 1, edgeX + 1), Math.min(LENGTH - 1, edgeZ + 1));
                    int bank = 1 + Math.max(water, Math.max(leftWater, rightWater));
                    smoothEdge = Math.max(smoothEdge, bank);
                }
                double fraction = (distance - 1) / (reach - 1);
                double weight = 1 - fraction * fraction * (3 - 2 * fraction);
                double irregular = Math.sin(Math.PI * fraction) *
                        (.8 * Math.sin(x * .221 + z * .136) + .6 * Math.sin(z * .2 - x * .093))
                        * (adapt ? 2.0 : 1.0);
                int edgeY = (int) Math.round(origin.m_123342_() + smoothEdge);
                if (shaped) {
                    edgeY = shapedTarget(origin, localX, localZ, ground, distance, reach, authored, path, smoothEdge, adaptive);
                    weight = 1;
                    irregular = 0;
                } else if (authored >= 0) {
                    edgeY = origin.m_123342_() + authored;
                    weight = 1;
                    irregular = 0;
                }
                boolean fixedRoad = path || authored >= 0 && roadShoulder(localX, localZ, authored);
                boolean harmonicColumn = mountain != null && mountain.harmonic != null && !nearVergeWell(wells, x, z);
                int platform = Integer.MIN_VALUE;
                if (adaptive && !fixedRoad) {
                    platform = platformRamp(platforms, x, z, ground, Integer.MIN_VALUE);
                    int fenceHeight = (int) Math.round(origin.m_123342_() + smoothEdge);
                    if (mountain != null && mountain.gradedFoundation && fenceHeight > ground) {
                        edgeY = Math.max(Math.min(edgeY, raisedVergeHeight(ground, fenceHeight, distance)),
                                Math.min(platform, ground + 6));
                    } else {
                        edgeY = Math.max(edgeY, platform);
                        if (mountain != null) {
                            if ((!clearTrees || harmonicColumn && !survey) && ground - fenceHeight >= 10) {
                                edgeY = mountainHeight(ground, mountain.slopeGround(x, z, ground), fenceHeight, fraction);
                            }
                            edgeY = Math.min(edgeY, ground + 6);
                        }
                    }
                }
                boolean ramp = platform >= Math.min(ground, edgeY);
                if (harmonicColumn && !fixedRoad && !ramp) {
                    if (survey) {
                        edgeY = HarmonicVerge.outerGrade(ground, edgeY, distance, reach);
                    } else if (mountain.originalHeight(x, z, Integer.MIN_VALUE) == ground) {
                        edgeY = mountain.harmonic.resolvedHeight(x, z, ground, edgeY, distance, reach, clearTrees);
                    }
                }
                int beforeWell = edgeY;
                if (!fixedRoad && !wells.isEmpty()) edgeY = wellVergeHeight(wells, x, z, edgeY);
                boolean atWell = edgeY < beforeWell;
                int shelfBase = Integer.MIN_VALUE;
                // A fixed road used to skip the entire cut over an air gap, leaving
                // the old hill suspended beside the trimmed approach.
                if (nearFence && harmonicColumn && supportedVerge && ground - edgeY <= cutLimit(adaptive)
                        && VergeRelief.nearRoute(distance, fixedRoad, atWell, ramp, ground, edgeY,
                                d -> apronProfile(localX + d, localZ) >= PATH_HEIGHT_OFFSET)) {
                    shelfBase = PlotVillageCleanup.shelfBase(level, x, z, ground, edgeY);
                }
                if (shelfBase == Integer.MIN_VALUE && (nearFence && edgeY < ground || supportedVerge && edgeY > ground)) {
                    int safeHeight = supportedVerge ? supportedVergeHeight(level, x, z, ground, edgeY)
                            : gradedVerge ? trimShallowShelf(level, x, z, ground, edgeY)
                            : keepCaveRoof(level, x, z, ground, edgeY);
                    if (fixedRoad && safeHeight != edgeY) {
                        if (!clearTrees) skippedApron.set(column);
                        continue;
                    }
                    edgeY = safeHeight;
                }
                if (clearTrees) {
                    int adjusted = blendedHeight(ground, edgeY, weight, irregular);
                    if (shaped && PlotVillageLandscape.protectedColumn(level, x, z, ground, mountain != null)) continue;
                    if (survey && harmonicColumn && !fixedRoad && !ramp && distance <= 24) {
                        mountain.springs.sample(level::m_8055_, x, ground, z, adjusted,
                                (int) Math.round(origin.m_123342_() + smoothEdge));
                    }
                    if (shaped && PlotVillageSite.openFluid(level.m_8055_(new BlockPos(x, ground + 1, z)))) {
                        if (survey && harmonicColumn && !fixedRoad && !ramp && distance <= 24)
                            mountain.springs.wetColumn(x, z, authored >= 0, distance, ground, adjusted);
                        continue;
                    }
                    if (survey) {
                        if (harmonicColumn) mountain.harmonic.sampleTerrain(x, z, authored >= 0, fixedRoad || ramp,
                                distance, ground, adjusted);
                        continue;
                    }
                    if (distance <= 4 || adjusted != ground) {
                        int top = level.m_6924_(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                        clearTreeColumn(level, x, z, distance <= 4 ? top : Math.min(top, Math.max(ground, adjusted) + 1));
                    }
                } else {
                    if (!supportedVerge && nearFence && !fixedRoad && !atWell
                            && capDryOpening(level, x, z, ground, edgeY)) {
                        if (authored >= 0) skippedApron.set(column);
                        continue;
                    }
                    if (authored >= 0 && (!canPlaceApron(level, x, z, edgeY, adaptive, mountain != null)
                            || path && !canPlacePathShoulders(level, origin, localX, localZ, edgeY, adaptive))) {
                        skippedApron.set(column);
                        if (!supportedVerge || fixedRoad) continue;
                    }
                    blendColumn(level, x, z, edgeY, weight, irregular, true, true, shaped, adaptive, supportedVerge,
                            mountain != null, shelfBase);
                    if (authored >= 0 && !skippedApron.get(column)) {
                        if (PlotVillageLandscape.ground(level, x, z) != edgeY) skippedApron.set(column);
                        else if (shaped) verticalOffsets[column] = edgeY - origin.m_123342_() - authored;
                    }
                }
            }
        }
    }

    static int mountainHeight(int ground, int neighborhood, int fence, double fraction) {
        double t = Math.max(0, Math.min(1, fraction));
        double ramp = t * t * (3 - 2 * t);
        double localVariation = Math.max(-6, Math.min(6, neighborhood - ground));
        double grade = fence + (ground - fence) * ramp + localVariation * Math.sin(Math.PI * t) * ramp * .65;
        return Math.max(ground - supportedVergeCutLimit(), Math.min(ground, (int) Math.round(grade)));
    }

    static int raisedVergeHeight(int ground, int fence, double distance) {
        int rise = Math.max(0, Math.min(PlotVillageSite.MAX_FOUNDATION_RISE, fence - ground));
        double reach = Math.max(9, rise + 5);
        return vergeHeight(ground, ground + rise, distance, reach, false);
    }

    private static boolean nearVergeWell(List<BlockPos> wells, int x, int z) {
        for (BlockPos well : wells) {
            if (Math.max(Math.abs(x - well.m_123341_()), Math.abs(z - well.m_123343_())) <= WELL_VERGE_RANGE) return true;
        }
        return false;
    }

    static int wellVergeHeight(List<BlockPos> wells, int x, int z, int target) {
        for (BlockPos well : wells) {
            int distance = Math.max(Math.abs(x - well.m_123341_()), Math.abs(z - well.m_123343_()));
            if (distance > WELL_VERGE_RANGE) continue;
            int steps = Math.max(0, distance - 3);
            target = Math.min(target, well.m_123342_() + steps * (steps + 1) / 3);
        }
        return target;
    }

    private static double smoothEdge(int[][] edges, int x, int z, int edgeX, int edgeZ, double distance) {
        int edge = PlotVillageSite.edgeAt(edges, WIDTH, LENGTH, x, z, edgeX, edgeZ);
        int before = PlotVillageSite.edgeAt(edges, WIDTH, LENGTH, x, z, Math.max(0, edgeX - 3), Math.max(0, edgeZ - 3));
        int after = PlotVillageSite.edgeAt(edges, WIDTH, LENGTH, x, z,
                Math.min(WIDTH - 1, edgeX + 3), Math.min(LENGTH - 1, edgeZ + 3));
        return edge + (before + after - 2 * edge) * Math.min(.25, (distance - 1) / 24.0);
    }

    private static int shapedTarget(BlockPos origin, int x, int z, int ground, double distance, double reach,
            int authored, boolean path, double edge, boolean adaptive) {
        boolean fixed = path || authored >= 0 && roadShoulder(x, z, authored);
        double edgeHeight = adaptive && !fixed ? edge
                : authored >= 0 ? authored : edge + (34 - edge) * Math.min(1, (distance - 1) / 13);
        int target = vergeHeight(ground, origin.m_123342_() + (int) Math.round(edgeHeight), distance, reach, fixed);
        return fixed ? target : Math.max(ground - cutLimit(adaptive), target);
    }

    static int platformRamp(List<BoundingBox> platforms, int x, int z, int ground, int target) {
        for (var box : platforms) {
            int dx = Math.max(0, Math.max(box.m_162395_() - x, x - box.m_162399_()));
            int dz = Math.max(0, Math.max(box.m_162398_() - z, z - box.m_162401_()));
            int gap = (int) Math.ceil(Math.hypot(dx, dz));
            int base = box.m_162396_();
            if (gap > PLATFORM_RAMP_RANGE || base > ground + 8) continue;
            int ramp = base - Math.max(0, gap - 2);
            target = Math.max(target, ramp);
        }
        return target;
    }

    static int keepCaveRoof(BlockGetter level, int x, int z, int ground, int target) {
        var pos = new BlockPos.MutableBlockPos();
        int bottom = Math.max(level.m_141937_(), target - 2);
        for (int y = ground - 1; y >= bottom; y--) {
            if (level.m_8055_(pos.m_122178_(x, y, z)).m_60795_()) return Math.min(ground, y + 3);
        }
        return target;
    }

    static int trimShallowShelf(BlockGetter level, int x, int z, int ground, int target) {
        int saved = keepCaveRoof(level, x, z, ground, target);
        if (saved == target) return target;
        var pos = new BlockPos.MutableBlockPos();
        int voidDepth = 0;
        for (int y = ground - 1; y > target; y--) {
            if (level.m_8055_(pos.m_122178_(x, y, z)).m_60795_() && ++voidDepth > 3) return saved;
        }
        return hasVergeFoundation(level, pos, x, z, target) ? target : saved;
    }

    static int supportedVergeHeight(BlockGetter level, int x, int z, int ground, int target) {
        if (target == ground) return ground;
        var pos = new BlockPos.MutableBlockPos();
        if (target > ground) {
            return hasVergeFoundation(level, pos, x, z, ground) ? target : ground;
        }
        // A cave above the finished surface can be trimmed. The ground below it stays in place.
        int retainedRoof = trimShallowShelf(level, x, z, ground, target);
        if (retainedRoof == target) return target;
        if (hasVergeFoundation(level, pos, x, z, target)) return target;
        if (ground - target < 8 && retainedRoof - target < 5) return retainedRoof;
        int lowest = ground - supportedVergeCutLimit();
        for (int step = 1; step <= VERGE_FLOOR_SEARCH; step++) {
            int higher = target + step, lower = target - step;
            if (higher < retainedRoof && hasVergeFoundation(level, pos, x, z, higher)) return higher;
            if (lower >= lowest && hasVergeFoundation(level, pos, x, z, lower)) return lower;
        }
        return retainedRoof;
    }

    private static int supportedVergeCutLimit() {
        return PlotVillageSite.ADAPTIVE_JOIN_LIMIT + VERGE_FLOOR_SEARCH;
    }

    private static boolean hasVergeFoundation(BlockGetter level, BlockPos.MutableBlockPos pos, int x, int z, int y) {
        if (y - 4 < level.m_141937_() || !PlotVillageLandscape.isGround(level.m_8055_(pos.m_122178_(x, y, z)))) {
            return false;
        }
        int shallowGaps = 0;
        for (int depth = 1; depth <= 4; depth++) {
            var state = level.m_8055_(pos.m_122178_(x, y - depth, z));
            if (!PlotVillageLandscape.isGround(state)
                    && (depth > 2 || !state.m_60795_() || ++shallowGaps > 1)) return false;
        }
        return true;
    }

    private static boolean capDryOpening(ServerLevel level, int x, int z, int ground, int target) {
        if (!canCapDryOpening(level, x, z, ground, target)) return false;
        var pos = new BlockPos.MutableBlockPos();
        level.m_7731_(pos.m_122178_(x, target - 2, z), Blocks.f_50069_.m_49966_(), WRITE_FLAGS);
        level.m_7731_(pos.m_122178_(x, target - 1, z), Blocks.f_50493_.m_49966_(), WRITE_FLAGS);
        level.m_7731_(pos.m_122178_(x, target, z), Blocks.f_50440_.m_49966_(), WRITE_FLAGS);
        return true;
    }

    static boolean canCapDryOpening(LevelReader level, int x, int z, int ground, int target) {
        if (target - ground < 4 || target >= level.m_151558_() - 1) return false;
        var pos = new BlockPos.MutableBlockPos();
        int top = level.m_6924_(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        if (top >= target || PlotVillageSite.openFluid(level.m_8055_(pos.m_122178_(x, top, z)))) return false;
        for (int y = target - 2; y <= target + 1; y++) {
            if (!level.m_8055_(pos.m_122178_(x, y, z)).m_60795_()) return false;
        }
        for (var axis : BANK_AXES) {
            if (dryBank(level, x, z, target, axis[0], axis[1])
                    && dryBank(level, x, z, target, -axis[0], -axis[1])) {
                return true;
            }
        }
        return false;
    }

    private static boolean dryBank(LevelReader level, int x, int z, int target, int dx, int dz) {
        for (int step = 1; step <= 7; step++) {
            int xx = x + step * dx, zz = z + step * dz;
            if (!level.m_7232_(xx >> 4, zz >> 4)) return false;
            int height = PlotVillageLandscape.ground(level, xx, zz);
            if (height >= target - 2
                    && PlotVillageLandscape.isGround(level.m_8055_(new BlockPos(xx, target - 2, zz)))
                    && PlotVillageLandscape.isGround(level.m_8055_(new BlockPos(xx, height - 3, zz)))
                    && !PlotVillageSite.openFluid(level.m_8055_(new BlockPos(xx, height + 1, zz)))) {
                return true;
            }
        }
        return false;
    }

    private static int cutLimit(boolean adaptive) {
        return adaptive ? PlotVillageSite.ADAPTIVE_JOIN_LIMIT : PlotVillageSite.shapedJoinLimit(2);
    }

    static int vergeHeight(int ground, int authored, double distance, double reach, boolean fixed) {
        if (fixed) return authored;
        double t = Math.max(0, Math.min(1, (distance - 1) / (reach - 1)));
        return blendedHeight(ground, authored, 1 - t * t * (3 - 2 * t), 0);
    }

    private static boolean roadShoulder(int x, int z, int y) {
        return apronProfile(x - 1, z) == y + PATH_HEIGHT_OFFSET || apronProfile(x + 1, z) == y + PATH_HEIGHT_OFFSET;
    }

    private static int apronProfile(int x, int z) {
        int ax = x + TEMPLATE_MARGIN, az = z + TEMPLATE_MARGIN;
        return ax >= 0 && ax < EXTENDED_WIDTH && az >= 0 && az < EXTENDED_LENGTH ? APRON[az][ax] : -1;
    }

    private static boolean canPlacePathShoulders(ServerLevel level, BlockPos origin, int x, int z, int pathY, boolean adaptive) {
        int worldZ = origin.m_123343_() + z;
        for (int direction : new int[] {-1, 1}) {
            int verge = x + direction;
            while (apronProfile(verge, z) >= PATH_HEIGHT_OFFSET) verge += direction;
            int worldX = origin.m_123341_() + verge;
            if (PlotVillageLandscape.ground(level, worldX, worldZ) >= pathY) continue;
            if (origin.m_123342_() + apronProfile(verge, z) != pathY
                    || !canPlaceApron(level, worldX, worldZ, pathY, adaptive)) return false;
        }
        return true;
    }

    private static boolean hasExtendedTile(int tileX, int tileZ) {
        int x = tileX - TEMPLATE_MARGIN, z = tileZ - TEMPLATE_MARGIN;
        if (x + 16 > 0 && x < WIDTH && z + 16 > 0 && z < LENGTH) return true;
        for (int zz = tileZ; zz < Math.min(tileZ + 16, EXTENDED_LENGTH); zz++)
            for (int xx = tileX; xx < Math.min(tileX + 16, EXTENDED_WIDTH); xx++)
                if (APRON[zz][xx] >= 0) return true;
        return false;
    }

    private static boolean canPlaceApron(ServerLevel level, int x, int z, int target, boolean adaptive) {
        return canPlaceApron(level, x, z, target, adaptive, false);
    }

    private static boolean canPlaceApron(ServerLevel level, int x, int z, int target, boolean adaptive, boolean snowTerrain) {
        int ground = PlotVillageLandscape.ground(level, x, z);
        if (Math.abs(ground - target) > cutLimit(adaptive)
                || PlotVillageLandscape.protectedColumn(level, x, z, ground, snowTerrain)) return false;
        var pos = new BlockPos.MutableBlockPos();
        for (int y = Math.min(ground + 1, target); y <= Math.max(ground + 1, target + 1); y++) {
            var state = level.m_8055_(pos.m_122178_(x, y, z));
            if (PlotVillageLandscape.treePart(state) || !state.m_60819_().m_76178_()) return false;
        }
        return true;
    }

    private static void clearTreeColumn(ServerLevel level, int x, int z, int limit) {
        int ground = PlotVillageLandscape.ground(level, x, z);
        for (int y = ground + 1; y <= limit; y++) {
            var pos = new BlockPos(x, y, z);
            if (PlotVillageLandscape.treePart(level.m_8055_(pos))) PlotVillageLandscape.removeTree(level, pos);
        }
    }

    private static void clearFootprintTrees(ServerLevel level, BlockPos origin, int chunkX, int chunkZ) {
        int west = origin.m_123341_(), north = origin.m_123343_();
        for (int z = Math.max(north, chunkZ); z < Math.min(north + LENGTH, chunkZ + 16); z++)
            for (int x = Math.max(west, chunkX); x < Math.min(west + WIDTH, chunkX + 16); x++)
                clearTreeColumn(level, x, z, level.m_6924_(Heightmap.Types.WORLD_SURFACE, x, z) - 1);
    }

    static boolean containsFootprint(BlockPos origin, int x, int z) {
        int west = origin.m_123341_(), north = origin.m_123343_();
        return x + 15 >= west && x < west + WIDTH && z + 15 >= north && z < north + LENGTH;
    }

    static double compactReach(int x, int z, boolean mineSide) {
        return (mineSide ? 26 : 23) + 2 * Math.sin(x * .083 + z * .108) + Math.sin(z * .17 - x * .09);
    }

    static double transitionReach(int x, int z, boolean mineSide, boolean adaptive) {
        return compactReach(x, z, mineSide) + (adaptive ? 16 : 0);
    }

    private static void markReady(PlotVillageData data) {
        if (data.searchVersion == ReplayMode.REBUILD) data.searchVersion = VERSION;
        data.ready = true;
        data.m_77762_();
        LogUtils.getLogger().info("Plot village generated at {}", data.origin);
    }
    private static boolean overlapsStructure(ServerLevel level, ChunkAccess chunk, BlockPos origin) {
        var starts = level.m_215010_().m_220477_(chunk.m_7697_(), structure -> true);
        for (var start : starts) {
            if (start.m_73601_().m_162400_() >= origin.m_123342_()) return true;
        }
        return false;
    }

    private static int protection(ServerLevel level, ChunkAccess chunk, BlockPos origin, int x, int z) {
        int west = origin.m_123341_(), north = origin.m_123343_(), y = origin.m_123342_();
        var core = new BoundingBox(west, y - 2, north, west + WIDTH - 1, y + HEIGHT, north + LENGTH - 1);
        var patch = new BoundingBox(x, y - 2, z, x + 15, y + HEIGHT, z + 15);
        int nearby = 0;
        if (chunk.m_6319_() > 0) {
            if (patch.m_71049_(core)) return PROTECT_FOOTPRINT;
            nearby = PROTECT_OUTSKIRTS;
        }
        for (var start : level.m_215010_().m_220477_(chunk.m_7697_(), structure -> true)) {
            for (var piece : start.m_73602_()) {
                int conflict = pieceProtection(piece.m_73547_(), patch, core);
                if (conflict == PROTECT_FOOTPRINT) return conflict;
                nearby = Math.max(nearby, conflict);
            }
        }
        return nearby;
    }

    static int pieceProtection(BoundingBox piece, BoundingBox patch, BoundingBox core) {
        if (!piece.m_71049_(patch)) return 0;
        return piece.m_71049_(core) ? PROTECT_FOOTPRINT : PROTECT_OUTSKIRTS;
    }

    private static List<BoundingBox> structureBoxes(ServerLevel level, ChunkAccess chunk) {
        if (chunk.m_62769_().isEmpty() && chunk.m_6633_().isEmpty()) return List.of();
        var pieces = new ArrayList<BoundingBox>();
        var starts = new java.util.HashSet<>(chunk.m_6633_().values());
        if (!chunk.m_62769_().isEmpty()) {
            starts.addAll(level.m_215010_().m_220477_(chunk.m_7697_(), structure -> true));
        }
        for (var start : starts) {
            if (!start.m_73603_()) continue;
            for (var piece : start.m_73602_()) pieces.add(piece.m_73547_());
        }
        return pieces;
    }

    private static ColumnProtection measureProtection(ServerLevel level, ChunkAccess chunk, BlockPos origin, int x, int z,
            boolean adaptive, List<BoundingBox> allPieces) {
        boolean occupied = chunk.m_6319_() > 0;
        if (occupied && containsFootprint(origin, x, z)) {
            return new ColumnProtection(new java.util.BitSet(), "inhabited footprint");
        }
        var pieces = allPieces.stream().filter(box -> box.m_71019_(x - 2, z - 2, x + 17, z + 17)).toList();
        if (!occupied && pieces.isEmpty()) return UNPROTECTED;

        var excluded = new java.util.BitSet();
        int west = origin.m_123341_(), north = origin.m_123343_(), baseY = origin.m_123342_();
        for (int zz = z; zz < z + 16; zz++) for (int xx = x; xx < x + 16; xx++) {
            int dx = xx - west, dz = zz - north;
            int ex = Math.max(0, Math.min(WIDTH - 1, dx)), ez = Math.max(0, Math.min(LENGTH - 1, dz));
            double distance = Math.hypot(dx - ex, dz - ez);
            if (!occupied && !hasPieceInColumn(pieces, xx, zz)) continue;
            int ground = PlotVillageLandscape.ground(level, xx, zz);
            int top = level.m_6924_(Heightmap.Types.WORLD_SURFACE, xx, zz) - 1;
            if (distance == 0) {
                int floor = baseY + Math.min(FLOORS[dz][dx], LOWEST[dz][dx]);
                if (protectsVolume(pieces, xx, zz, Math.min(floor, ground + 1), Math.max(baseY + HEIGHT - 1, top))) {
                    return new ColumnProtection(excluded, "structure in village footprint");
                }
                continue;
            }
            double reach = transitionReach(xx, zz, dz >= LENGTH, adaptive);
            if (distance >= reach) continue;
            int authored = apronProfile(dx, dz);
            boolean path = authored >= PATH_HEIGHT_OFFSET;
            if (path) authored -= PATH_HEIGHT_OFFSET;
            int target = shapedTarget(origin, dx, dz, ground, distance, reach, authored, path,
                    smoothEdge(SHAPED_EDGES, dx, dz, ex, ez, distance), adaptive);
            int lowestEdit = Math.min(ground, target - (authored >= 0 ? 2 : 1));
            int highestEdit = Math.max(top, Math.max(target + 1, adaptive ? ground + 8 : ground));
            if (!occupied && !protectsVolume(pieces, xx, zz, lowestEdit, highestEdit)) continue;
            if (distance <= 6 && Math.abs(ground - target) > 4) {
                return new ColumnProtection(excluded, "protected verge would leave a cliff");
            }
            excluded.set(columnIndex(xx, zz));
        }
        return new ColumnProtection(excluded, null);
    }

    private static boolean nearColumn(BoundingBox box, int x, int z) {
        return x + 2 >= box.m_162395_() && x - 2 <= box.m_162399_()
                && z + 2 >= box.m_162398_() && z - 2 <= box.m_162401_();
    }

    private static boolean hasPieceInColumn(List<BoundingBox> pieces, int x, int z) {
        for (var piece : pieces) if (nearColumn(piece, x, z)) return true;
        return false;
    }

    private static boolean protectsVolume(List<BoundingBox> pieces, int x, int z, int low, int high) {
        for (var piece : pieces) if (volumeIntersects(piece, x, z, low, high)) return true;
        return false;
    }

    static boolean volumeIntersects(BoundingBox piece, int x, int z, int low, int high) {
        return nearColumn(piece, x, z) && low - 2 <= piece.m_162400_() && high + 2 >= piece.m_162396_();
    }

    private static void prepareFoundation(ServerLevel level, BlockPos origin, int chunkX, int chunkZ) {
        prepareFoundation(level, origin, chunkX, chunkZ, false);
    }

    private static void prepareFoundation(ServerLevel level, BlockPos origin, int chunkX, int chunkZ, boolean extended) {
        int west = origin.m_123341_();
        int north = origin.m_123343_();
        int bottom = origin.m_123342_();
        int ceiling = bottom + HEIGHT;
        var pos = new BlockPos.MutableBlockPos();
        BlockState stone = Blocks.f_50069_.m_49966_();
        BlockState air = Blocks.f_50016_.m_49966_();
        for (int z = Math.max(north, chunkZ); z < Math.min(north + LENGTH, chunkZ + 16); z++) {
            for (int x = Math.max(west, chunkX); x < Math.min(west + WIDTH, chunkX + 16); x++) {
                int top = level.m_6924_(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                int ground = PlotVillageLandscape.ground(level, x, z);
                int floor = bottom + (extended ? FLOORS[z - north][x - west] : 0);
                for (int y = Math.max(ground + 1, level.m_141937_()); y < floor; y++) {
                    level.m_7731_(pos.m_122178_(x, y, z), stone, WRITE_FLAGS);
                }
                for (int y = top; y >= ceiling; y--) {
                    level.m_7731_(pos.m_122178_(x, y, z), air, WRITE_FLAGS);
                }
            }
        }
    }

    private static void blendChunk(ServerLevel level, BlockPos origin, int chunkX, int chunkZ,
            boolean sculpt, boolean landscape) {
        int west = origin.m_123341_();
        int north = origin.m_123343_();
        for (int z = chunkZ; z < chunkZ + 16; z++) {
            for (int x = chunkX; x < chunkX + 16; x++) {
                int localX = x - west;
                int localZ = z - north;
                int edgeX = Math.max(0, Math.min(WIDTH - 1, localX));
                int edgeZ = Math.max(0, Math.min(LENGTH - 1, localZ));
                double distance = Math.hypot(localX - edgeX, localZ - edgeZ);
                double reach = landscape ? slopeReach(x, z, localZ >= LENGTH) : LEGACY_COLLAR;
                if (distance == 0 || distance >= reach) {
                    continue;
                }
                int edge = localX < 0 ? EDGES[0][edgeZ] : localX >= WIDTH ? EDGES[1][edgeZ]
                        : localZ < 0 ? EDGES[2][edgeX] : EDGES[3][edgeX];
                double fraction = (distance - 1) / (reach - 1);
                double weight = 1 - fraction * fraction * (3 - 2 * fraction);
                double irregular = landscape ? Math.sin(Math.PI * fraction) * (
                        2.7 * Math.sin(x * .139 + z * .094) + 1.7 * Math.sin(x * .057 - z * .181)
                        + 0.9 * Math.sin(x * .41 + z * .29)) : 0;
                blendColumn(level, x, z, origin.m_123342_() + edge, weight, irregular, sculpt, landscape, false, false, false, false, Integer.MIN_VALUE);
            }
        }
    }

    static double slopeReach(int x, int z, boolean mineSide) {
        return (mineSide ? 47 : 39) + 5 * Math.sin(x * .088 + z * .074) + 3 * Math.sin(z * .161 - x * .11);
    }

    private static int blendedHeight(int ground, int edge, double weight, double irregular) {
        return (int) Math.round(ground + (edge - ground) * weight + irregular);
    }

    private static void blendColumn(ServerLevel level, int x, int z, int edge, double weight, double irregular,
            boolean sculpt, boolean landscape, boolean shaped, boolean adaptive, boolean supportedVerge,
            boolean snowTerrain, int shelfBase) {
        int topSolid = level.m_6924_(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        int ground = landscape ? PlotVillageLandscape.ground(level, x, z) : Math.min(topSolid,
                level.m_7726_().m_8481_().m_214096_(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                        level, level.m_7726_().m_214994_()));
        if (landscape && PlotVillageLandscape.protectedColumn(level, x, z, ground, snowTerrain)) return;
        int adjusted = blendedHeight(ground, edge, weight, irregular);
        if (landscape) {
            if (ground <= level.m_141937_()) return;
            int cut = supportedVerge ? supportedVergeCutLimit() : shaped ? cutLimit(adaptive) : 12;
            adjusted = Math.max(ground - cut, adjusted);
        }
        if ((ground == adjusted) || adjusted <= level.m_141937_() || adjusted >= level.m_151558_()) {
            return;
        }

        var pos = new BlockPos.MutableBlockPos();
        int worldTop = level.m_6924_(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        var air = Blocks.f_50016_.m_49966_();
        var aboveGround = level.m_8055_(pos.m_122178_(x, worldTop, z));
        boolean submerged = PlotVillageSite.surfaceWater(aboveGround, worldTop, topSolid);
        if (landscape && (submerged || PlotVillageSite.openFluid(level.m_8055_(pos.m_122178_(x, ground + 1, z))))) return;
        if (snowTerrain && !PlotVillageCleanup.intactBank(level, x, z, ground, adjusted)) return;
        if (landscape) {
            for (int y = adjusted - 1; y <= ground; y++) {
                if (PlotVillageSite.openFluid(level.m_8055_(pos.m_122178_(x, y, z)))) return;
            }
        }
        if (worldTop > topSolid && !aboveGround.m_60819_().m_76178_()
                && adjusted < worldTop && !(sculpt && submerged)) {
            return;
        }
        BlockState top = level.m_8055_(pos.m_122178_(x, ground, z));
        BlockState stone = Blocks.f_50069_.m_49966_();
        BlockState dirt = Blocks.f_50493_.m_49966_();
        BlockState surface = Blocks.f_50440_.m_49966_();
        if (PlotVillageLandscape.sandyGround(top)) {
            surface = top;
            stone = (top.m_60713_(Blocks.f_49993_) ? Blocks.f_50394_ : Blocks.f_50062_).m_49966_();
            dirt = stone;
        } else if (top.m_204336_(net.minecraft.tags.BlockTags.f_13061_) && !top.m_204336_(PlotVillageLandscape.ORES)
                || top.m_204336_(net.minecraft.tags.BlockTags.f_144274_) || top.m_60713_(Blocks.f_49994_)) {
            surface = top;
        }
        if (landscape) {
            for (int y = ground + 1; y <= adjusted + 1; y++) {
                if (PlotVillageLandscape.treePart(level.m_8055_(pos.m_122178_(x, y, z)))) return;
            }
        }
        BlockState trunk = level.m_8055_(pos.m_122178_(x, ground + 1, z));
        boolean keepSnow = snowTerrain && (PlotVillageLandscape.snowLayer(trunk) || PlotVillageLandscape.snowpack(top))
                && (Math.abs(adjusted - ground) <= 10 || level.m_204166_(pos.m_122178_(x, adjusted, z)).m_203334_()
                        .m_264600_(pos) == net.minecraft.world.level.biome.Biome.Precipitation.SNOW);
        if (keepSnow && PlotVillageLandscape.snowpack(top)) surface = top;
        for (int y = Math.max(ground, worldTop); y > adjusted; y--) {
            if (landscape && y > ground) {
                BlockState existing = level.m_8055_(pos.m_122178_(x, y, z));
                if (PlotVillageLandscape.treePart(existing) || PlotVillageLandscape.isGround(existing)) continue;
            }
            pos.m_122178_(x, y, z);
            if (submerged && y <= level.m_7726_().m_8481_().m_6337_()
                    && level.m_8055_(pos).m_60713_(Blocks.f_49990_)) continue;
            level.m_7731_(pos, air, WRITE_FLAGS);
        }
        if (shelfBase != Integer.MIN_VALUE) {
            for (int y = shelfBase + 1; y < adjusted; y++) {
                pos.m_122178_(x, y, z);
                if (PlotVillageCleanup.shelfGap(level.m_8055_(pos)))
                    level.m_7731_(pos, adjusted - y <= 3 ? dirt : stone, WRITE_FLAGS);
            }
        }
        for (int y = ground + 1; y < adjusted; y++) {
            level.m_7731_(pos.m_122178_(x, y, z), adjusted - y <= 3 ? dirt : stone, WRITE_FLAGS);
        }
        if (landscape && adjusted < ground && level.m_8055_(pos.m_122178_(x, adjusted - 1, z)).m_60795_()) {
            // A new top layer over a cavity should not expose a sand or gravel column.
            if (surface.m_60734_() instanceof net.minecraft.world.level.block.FallingBlock) surface = stone;
        }
        level.m_7731_(pos.m_122178_(x, adjusted, z), surface, WRITE_FLAGS);
        if (keepSnow && PlotVillageLandscape.snowLayer(trunk)) {
            pos.m_122178_(x, adjusted + 1, z);
            if (level.m_8055_(pos).m_60795_() && trunk.m_60710_(level, pos)) level.m_7731_(pos, trunk, WRITE_FLAGS);
        }

        if (trunk.m_60734_() instanceof net.minecraft.world.level.block.BushBlock
                && !(trunk.m_60734_() instanceof net.minecraft.world.level.block.DoublePlantBlock)) {
            pos.m_122178_(x, adjusted + 1, z);
            if (level.m_8055_(pos).m_60795_() && trunk.m_60710_(level, pos))
                level.m_7731_(pos, trunk, WRITE_FLAGS);
        }
        PlotVillageLandscape.cleanPlants(level, x, z, Math.min(ground, adjusted), worldTop + 2);
    }

    private static final int[][] FOOTPRINT = readGrid("plot-village-footprint.txt", new int[LENGTH][WIDTH]);
    private static final int[][] SURFACE = readGrid("plot-village-surface.txt", new int[LENGTH][WIDTH]);
    private static final int[][] SHAPED_EDGES = shapedEdges();
    private static final int[][] APRON = readGrid("plot-village-apron.txt", new int[EXTENDED_LENGTH][EXTENDED_WIDTH]);
    private static final int[][] FLOORS = readGrid("plot-village-floors.txt", new int[LENGTH][WIDTH]);
    private static final int[][] LOWEST = readGrid("plot-village-lowest.txt", new int[LENGTH][WIDTH]);
    private static final int[][] MINE_CLEARANCE = readGrid("plot-village-mine.txt", new int[84][23]);

    private static int[][] shapedEdges() {
        int[] west = new int[LENGTH], east = new int[LENGTH];
        for (int z = 0; z < LENGTH; z++) {
            west[z] = SURFACE[z][0];
            east[z] = SURFACE[z][WIDTH - 1];
        }
        return new int[][] {west, east, SURFACE[0], SURFACE[LENGTH - 1]};
    }

    private static int[][] readEdges(String file) {
        return readGrid(file, new int[][] {new int[LENGTH], new int[LENGTH], new int[WIDTH], new int[WIDTH]});
    }

    private static int[][] readGrid(String file, int[][] edges) {

        try (var input = PlotVillageTerrain.class.getResourceAsStream(file)) {
            if (input == null) {
                throw new IllegalStateException("Plot village edge profile is missing");
            }
            try (var values = new Scanner(input)) {
                for (int[] edge : edges) {
                    for (int i = 0; i < edge.length; i++) {
                        edge[i] = values.nextInt();
                    }
                }
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load plot village edge profile", exception);
        }
        return edges;
    }
}
