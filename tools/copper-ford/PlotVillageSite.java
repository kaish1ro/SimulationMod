package com.eternity.simulation.village;

import java.util.Arrays;
import java.util.Locale;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

final class PlotVillageSite {
    record Survey(int originY, int score) {}
    private static final int SURVEY_STEP = 12;
    private static final int BIOME_MARGIN = 30;
    private static final int FOREST_GRASS = 0x79c05a;
    private static final int FOREST_FOLIAGE = 0x59ae30;

    private PlotVillageSite() {}

    static Survey survey(ServerLevel level, int west, int north, int width, int length, int height,
            int[][] edges, int[][] footprint) {
        return survey(level, west, north, width, length, height, edges, footprint, false);
    }

    static Survey survey(ServerLevel level, int west, int north, int width, int length, int height,
            int[][] edges, int[][] footprint, boolean adaptive) {
        return survey(level, west, north, width, length, height, edges, footprint, adaptive, false);
    }

    static Survey survey(ServerLevel level, int west, int north, int width, int length, int height,
            int[][] edges, int[][] footprint, boolean adaptive, boolean relaxPalette) {
        var generator = level.m_7726_().m_8481_();
        var noise = level.m_7726_().m_214994_();
        var palette = palette(level);
        int[] offsets = new int[4 * 5 + (footprint == null ? 0 : 9)];
        int[] groundHeights = new int[offsets.length];
        int count = 0;
        int water = 0;
        int incompatibleEdges = 0;
        int minimum = level.m_141937_(), maximum = level.m_151558_() - height;
        int fitLow = minimum, fitHigh = maximum;
        if (adaptive) {
            int x = west + width / 2, z = north + length / 2;
            int y = generator.m_214096_(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, noise) - 1;
            if (!relaxPalette && !compatible(generator.m_62218_().m_203407_(x >> 2, y >> 2, z >> 2, noise.m_224579_()),
                    palette, x, y, z)) return null;
        }
        for (int side = 0; side < 4; side++) {
            int size = side < 2 ? length : width;
            for (int point = 0; point < 5; point++) {
                int distance = 4 + point * (size - 9) / 4;
                if (footprint != null) distance &= ~1;
                int x = west + (side == 0 ? -5 : side == 1 ? width + 4 : distance);
                int z = north + (side == 2 ? -5 : side == 3 ? length + 4 : distance);
                if (footprint != null) {
                    if (side == 0) x = west - 2;
                    if (side == 1) x = west + width + 1;
                    if (side == 2) z = north - 2;
                    if (side == 3) z = north + length;
                }
                int surface = generator.m_214096_(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, noise) - 1;
                var biome = generator.m_62218_().m_203407_(x >> 2, surface >> 2, z >> 2, noise.m_224579_());
                if (!compatible(biome, palette, x, surface, z) && ++incompatibleEdges >= 5 && !relaxPalette) return null;
                int ground = generator.m_214096_(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, noise) - 1;
                water += Math.max(0, surface - ground);
                offsets[count] = Math.max(surface, ground) - edges[side][distance];
                int offset = (adaptive ? surface : ground) - edges[side][distance];
                groundHeights[count++] = offset;
                if (footprint != null) {
                    int tolerance = adaptive ? ADAPTIVE_JOIN_LIMIT : shapedJoinLimit(2);
                    fitLow = Math.max(fitLow, offset - tolerance);
                    fitHigh = Math.min(fitHigh, offset + tolerance);
                }
            }
        }
        int score = incompatibleEdges * 240 + water * (adaptive ? 30 : 4);
        int wetInterior = 0;
        int[] interior = new int[9];
        // A flat perimeter can hide a ridge or a ravine through the middle.
        for (int iz = 1; iz <= 3; iz++) {
            for (int ix = 1; ix <= 3; ix++) {
                int x = west + ix * width / 4, z = north + iz * length / 4;
                int surface = generator.m_214096_(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, noise) - 1;
                int ground = generator.m_214096_(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, noise) - 1;
                if (surface - ground > 3) return null;
                if (adaptive && surface > ground) {
                    if (++wetInterior > 1 || surface - ground > 2) return null;
                    score += 240;
                }
                var interiorBiome = generator.m_62218_().m_203407_(x >> 2, surface >> 2, z >> 2, noise.m_224579_());
                if (!compatible(interiorBiome, palette, x, surface, z)) {
                    if (!relaxPalette) return null;
                    score += 240;
                }
                int expected = footprint == null ? 34 : footprint[z - north][x - west];
                interior[(iz - 1) * 3 + ix - 1] = ground - expected;
                if (footprint != null) {
                    int offset = ground - expected;
                    offsets[count] = offset;
                    groundHeights[count++] = offset;
                    int tolerance = adaptive ? ADAPTIVE_INTERIOR_LIMIT : 27;
                    fitLow = Math.max(fitLow, offset - tolerance);
                    fitHigh = Math.min(fitHigh, offset + tolerance);
                }
            }
        }
        int y = adaptedHeight(offsets, footprint == null ? water : 0, generator.m_6337_(), minimum, maximum);
        if (y == Integer.MIN_VALUE) return null;
        if (footprint != null) {
            // The final check still uses generated chunks. Sampling only chooses a better starting height.
            if (fitLow <= fitHigh) y = Math.max(fitLow, Math.min(fitHigh, y));
            else score += 12 * (fitLow - fitHigh);
        }
        int largestCut = 0;
        for (int i = 0; i < count; i++) {
            int difference = Math.abs(groundHeights[i] - y);
            largestCut = Math.max(largestCut, difference);
            score += difference * 2 + Math.max(0, difference - 8) * 4;
        }
        for (int offset : interior) score += Math.max(0, Math.abs(offset - y) - 6) * 6;
        // Sample the slope beyond each wall before loading any candidate chunks.
        for (int side = 0; side < 4; side++) {
            int size = side < 2 ? length : width;
            for (int i = 1; i <= 3; i++) {
                int along = i * size / 4;
                int x = west + (side == 0 ? -24 : side == 1 ? width + 23 : along);
                int z = north + (side == 2 ? -24 : side == 3 ? length + 23 : along);
                int surface = generator.m_214096_(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, noise) - 1;
                var biome = generator.m_62218_().m_203407_(x >> 2, surface >> 2, z >> 2, noise.m_224579_());
                if (!compatible(biome, palette, x, surface, z)) score += 240;
                int relief = Math.abs(surface - y - edges[side][along]);
                score += 8 * Math.max(0, relief - 5);
            }
        }
        return new Survey(y, score + 12 * Math.max(0, largestCut - 8));
    }

    static int terrainPenalty(ServerLevel level, int west, int north, int[][] footprint, int originY) {
        var generator = level.m_7726_().m_8481_();
        var noise = level.m_7726_().m_214994_();
        int penalty = 0;
        int wet = 0;
        for (int z = 3; z < footprint.length; z += 13) {
            for (int x = 3; x < footprint[z].length; x += 13) {
                int surface = generator.m_214096_(west + x, north + z, Heightmap.Types.WORLD_SURFACE_WG, level, noise);
                int ground = generator.m_214096_(west + x, north + z, Heightmap.Types.OCEAN_FLOOR_WG, level, noise);
                int depth = surface - ground;
                int delta = Math.abs(ground - 1 - originY - footprint[z][x]);
                if (depth > 2 || depth > 0 && ++wet > 2 || delta > ADAPTIVE_INTERIOR_LIMIT) return -1;
                penalty += 160 * Math.max(0, depth) + 4 * Math.max(0, delta - 6);
            }
        }
        return penalty;
    }

    static int adaptedHeight(int[] offsets, int water, int sea, int min, int max) {
        if (max < min) return Integer.MIN_VALUE;
        int[] sorted = offsets.clone();
        Arrays.sort(sorted);
        int y = (sorted[(sorted.length - 1) / 2] + sorted[sorted.length / 2]) / 2;
        if (water > 0) y = Math.max(y, sea + 4 - 34);
        return Math.max(min, Math.min(y, max));
    }

    static boolean surfaceWater(BlockState state, int surface, int ground) {
        return surface > ground && state.m_60819_().m_205070_(FluidTags.f_13131_);
    }

    static int findOriginY(ServerLevel level, int west, int north, int width, int length, int height,
            int[][] edges, int grade) {
        var generator = level.m_7726_().m_8481_();
        var random = level.m_7726_().m_214994_();
        var source = generator.m_62218_();
        var sampler = random.m_224579_();
        var palette = palette(level);
        int centerX = west + width / 2;
        int centerZ = north + length / 2;
        int centerY = generator.m_214096_(centerX, centerZ, Heightmap.Types.WORLD_SURFACE_WG, level, random) - 1;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int x = centerX + dx * (width / 2 + BIOME_MARGIN);
                int z = centerZ + dz * (length / 2 + BIOME_MARGIN);
                if (!compatible(source.m_203407_(x >> 2, centerY >> 2, z >> 2, sampler), palette, x, centerY, z)) {
                    return Integer.MIN_VALUE;
                }
            }
        }

        int[] differences = new int[2 * ((length - 1) / SURVEY_STEP + 1) + 2 * ((width - 1) / SURVEY_STEP + 1)];
        int count = 0;
        int damp = 0;
        for (int side = 0; side < 4; side++) {
            int size = side < 2 ? length : width;
            for (int distance = 0; distance < size; distance += SURVEY_STEP) {
                int x = west + (side == 0 ? -3 : side == 1 ? width + 2 : distance);
                int z = north + (side == 2 ? -3 : side == 3 ? length + 2 : distance);
                int surface = generator.m_214096_(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random) - 1;
                if (!compatible(source.m_203407_(x >> 2, surface >> 2, z >> 2, sampler), palette, x, surface, z)) {
                    return Integer.MIN_VALUE;
                }
                int ground = generator.m_214096_(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random) - 1;
                if (surface - ground > 2 || (surface > ground && ++damp > (grade == 0 ? 0 : grade * 2))) {
                    return Integer.MIN_VALUE;
                }
                int medianEdge = (edges[side][distance] + edges[side][Math.max(0, distance - 2)]
                        + edges[side][Math.min(size - 1, distance + 2)] + 1) / 3;
                differences[count++] = ground - medianEdge;
            }
        }
        return fittedHeight(differences, grade, level.m_141937_(), level.m_151558_() - height, centerY);
    }

    static int fittedHeight(int[] offsets, int grade, int minOrigin, int maxOrigin, int center) {
        int[] sorted = offsets.clone();
        Arrays.sort(sorted);
        int median = (sorted[(sorted.length - 1) / 2] + sorted[sorted.length / 2]) / 2;
        if (median < minOrigin || median > maxOrigin || center < median + 13 || center > median + 54) {
            return Integer.MIN_VALUE;
        }
        int cap = seamLimit(grade);
        if (median - sorted[0] > cap || sorted[sorted.length - 1] - median > cap) return Integer.MIN_VALUE;
        int inner = (2 * sorted.length) / 10;
        int typical = 5 + 3 * grade;
        return Math.max(median - sorted[inner], sorted[sorted.length - 1 - inner] - median) <= typical
                ? median : Integer.MIN_VALUE;
    }

    static int seamLimit(int grade) {
        return 10 + 5 * grade;
    }

    static String checkChunk(ServerLevel level, ChunkAccess chunk, int chunkX, int chunkZ, BlockPos origin,
            int width, int length, int[][] edges, int[][] footprint, int grade, boolean shaped) {
        return checkChunk(level, chunk, chunkX, chunkZ, origin, width, length, edges, footprint, grade, shaped, null);
    }

    static final int ADAPTIVE_JOIN_LIMIT = 25;
    static final int MAX_FOUNDATION_RISE = 16;
    private static final int ADAPTIVE_INTERIOR_LIMIT = 34;
    private static final int PUDDLE_SAMPLE_LIMIT = 16;

    static String checkChunk(ServerLevel level, ChunkAccess chunk, int chunkX, int chunkZ, BlockPos origin,
            int width, int length, int[][] edges, int[][] footprint, int grade, boolean shaped, int[] puddles) {
        return checkChunk(level, chunk, chunkX, chunkZ, origin, width, length, edges, footprint, grade, shaped, puddles,
                false, false);
    }

    static String checkChunk(ServerLevel level, ChunkAccess chunk, int chunkX, int chunkZ, BlockPos origin,
            int width, int length, int[][] edges, int[][] footprint, int grade, boolean shaped, int[] puddles,
            boolean reserveTerrain, boolean gradedFoundation) {
        boolean adaptive = puddles != null;
        var palette = palette(level);
        var pos = new BlockPos.MutableBlockPos();
        for (int localZ = 0; localZ < 16; localZ += 2) {
            for (int localX = 0; localX < 16; localX += 2) {
                int x = chunkX + localX;
                int z = chunkZ + localZ;
                int dx = x - origin.m_123341_();
                int dz = z - origin.m_123343_();
                int edgeX = Math.max(0, Math.min(width - 1, dx));
                int edgeZ = Math.max(0, Math.min(length - 1, dz));
                int exteriorSquared = (dx - edgeX) * (dx - edgeX) + (dz - edgeZ) * (dz - edgeZ);
                if (exteriorSquared > (shaped ? 16 : BIOME_MARGIN * BIOME_MARGIN)) continue;
                int surface = chunk.m_5885_(Heightmap.Types.WORLD_SURFACE, localX, localZ);
                int ground = chunk.m_5885_(Heightmap.Types.OCEAN_FLOOR, localX, localZ);
                while (ground > level.m_141937_()) {
                    BlockState state = chunk.m_8055_(pos.m_122178_(x, ground, z));
                    if (PlotVillageLandscape.isGround(state)) break;
                    ground--;
                }
                boolean inside = exteriorSquared == 0;
                if (!reserveTerrain && (!shaped || inside)
                        && !compatible(chunk.m_203495_(x >> 2, (ground + 1) >> 2, z >> 2), palette, x, ground, z)) {
                    return "biome color";
                }
                int lowEdge = Math.min(Math.min(dx, width - 1 - dx), Math.min(dz, length - 1 - dz));
                int topY = origin.m_123342_();
                if (ground <= level.m_141937_()) return "missing ground";
                int interiorLimit = adaptive ? ADAPTIVE_INTERIOR_LIMIT : shaped && grade != 0 ? 27 : 19;
                if (inside && Math.abs(ground - topY - footprint[dz][dx]) > interiorLimit) return "interior relief";
                // Vegetation can hide water from WORLD_SURFACE.
                BlockState above = chunk.m_8055_(pos.m_122178_(x, ground + 1, z));
                BlockState top = chunk.m_8055_(pos.m_122178_(x, surface, z));
                boolean fluid = openFluid(above) || openFluid(top);
                if ((inside && lowEdge <= 2) || (!inside && (!adaptive || !fluid))) {
                    int edge = shaped ? footprint[edgeZ][edgeX] : edgeAt(edges, width, length, dx, dz, edgeX, edgeZ);
                    int joinLimit = adaptive ? ADAPTIVE_JOIN_LIMIT : shaped ? shapedJoinLimit(grade) : joinLimit(grade);
                    int difference = topY + edge - ground;
                    if (Math.abs(difference) > joinLimit || gradedFoundation && difference > MAX_FOUNDATION_RISE)
                        return "edge height difference";
                }
                if (fluid && (inside || exteriorSquared <= 225)) {
                    if (!adaptive) return "water or fluid near footprint";
                    boolean water = surfaceWater(above, surface, ground) || surfaceWater(top, surface, ground);
                    if (!inside) {
                        if (!water || exteriorSquared <= 4 && Math.abs(topY + footprint[edgeZ][edgeX] - surface) > 5)
                            return "steep shore at footprint";
                    } else {
                        if (!water || lowEdge <= 2 || surface - ground > 2
                                || topY + footprint[dz][dx] <= surface || ++puddles[0] > PUDDLE_SAMPLE_LIMIT) {
                            return "water in village footprint";
                        }
                    }
                }
                BlockState soil = chunk.m_8055_(pos.m_122178_(x, ground, z));
                if (!reserveTerrain && (inside || !shaped && exteriorSquared <= 144)
                        && (incompatibleSoil(soil) || top.m_60713_(Blocks.f_50125_))) return "surface material";
            }
        }
        return null;
    }

    static int joinLimit(int grade) {
        return grade == 0 ? 7 : 11;
    }

    static int shapedJoinLimit(int grade) {
        return grade == 0 ? 9 : 16;
    }

    static boolean openFluid(BlockState state) {
        return !state.m_60819_().m_76178_() && !PlotVillageLandscape.treePart(state);
    }

    static boolean compatibleSurface(ServerLevel level, BlockPos pos, int[][] palette) {
        return compatible(level.m_204166_(pos), palette, pos.m_123341_(), pos.m_123342_(), pos.m_123343_());
    }

    private static boolean incompatibleSoil(BlockState soil) {
        return PlotVillageLandscape.sandyGround(soil)
                || soil.m_60713_(Blocks.f_50127_) || soil.m_60713_(Blocks.f_50195_)
                || soil.m_60713_(Blocks.f_50352_) || soil.m_60713_(Blocks.f_50288_);
    }

    static int edgeAt(int[][] edges, int width, int length, int dx, int dz, int edgeX, int edgeZ) {
        int west = dx, east = width - 1 - dx;
        int north = dz, south = length - 1 - dz;
        int closest = Math.min(Math.min(west, east), Math.min(north, south));
        if (closest == west) return edges[0][edgeZ];
        if (closest == east) return edges[1][edgeZ];
        if (closest == north) return edges[2][edgeX];
        return edges[3][edgeX];
    }

    static int[][] palette(ServerLevel level) {
        var registry = level.m_9598_().m_175515_(Registries.f_256952_);
        return java.util.stream.Stream.of(Biomes.f_48205_, Biomes.f_48202_, Biomes.f_48149_)
                .map(registry::m_203636_)
                .flatMap(java.util.Optional::stream)
                .map(Holder::m_203334_)
                .map(biome -> new int[] {biome.m_47464_(0, 0), biome.m_47542_()})
                .toArray(int[][]::new);
    }

    private static boolean compatible(Holder<Biome> holder, int[][] palette, int x, int y, int z) {
        if (holder.m_203656_(BiomeTags.f_207603_) || holder.m_203656_(BiomeTags.f_207604_)
                || holder.m_203656_(BiomeTags.f_207605_) || holder.m_203656_(BiomeTags.f_207607_)
                || holder.m_203656_(BiomeTags.f_215816_)) return false;
        String path = holder.m_203543_().map(key -> key.m_135782_().toString()).orElse("");
        Biome biome = holder.m_203334_();
        return allowsPalette(path, biome.m_47464_(x, z), biome.m_47542_(), palette)
                && biome.m_264600_(new BlockPos(x, y, z)) != Biome.Precipitation.SNOW;
    }

    static boolean allowsPalette(String biomeId, int grass, int foliage, int[][] palette) {
        String key = biomeId.toLowerCase(Locale.ROOT);
        if (matchingBiomesOPlentyPalette(key, grass, foliage)) return true;
        String id = key.substring(key.indexOf(':') + 1);
        if (id.contains("desert") || id.contains("dune") || id.contains("badlands") || id.contains("savanna")
                || id.contains("wasteland") || id.contains("mesa") || id.contains("swamp") || id.contains("mangrove")
                || id.contains("snow") || id.contains("frozen") || id.contains("jungle") || id.contains("oasis")
                || id.contains("ashen") || id.contains("salt_flat") || id.contains("scrubland")
                || id.contains("dryland") || id.contains("cherry") || id.contains("lavender")
                || id.contains("mushroom")) return false;
        if (id.equals("meadow") || id.equals("taiga") || id.equals("birch_forest")
                || id.equals("old_growth_birch_forest") || id.equals("flower_forest")) return true;
        if (!green(grass) || !green(foliage)) return false;
        if (near(grass, FOREST_GRASS, 42) && near(foliage, FOREST_FOLIAGE, 45)) return true;
        for (int[] reference : palette) {
            if (near(grass, reference[0], 42) && near(foliage, reference[1], 45)) return true;
        }
        return false;
    }

    private static boolean matchingBiomesOPlentyPalette(String key, int grass, int foliage) {
        return switch (key) {
            case "biomesoplenty:scrubland" -> near(grass, 0xACBB50, 20) && near(foliage, 0x98A924, 20);
            case "biomesoplenty:shrubland" -> near(grass, 0xA3B76F, 20) && near(foliage, 0x8BA44A, 20);
            case "biomesoplenty:grassland" -> near(grass, 0x88C57F, 20) && near(foliage, 0x6AB66F, 20);
            case "biomesoplenty:field", "biomesoplenty:forested_field" ->
                    near(grass, 0x63B26D, 20) && near(foliage, 0x63B26D, 20);
            default -> false;
        };
    }

    private static boolean green(int rgb) {
        int red = (rgb >> 16) & 255;
        int green = (rgb >> 8) & 255;
        int blue = rgb & 255;
        return green >= red + 16 && green >= blue + 27;
    }

    private static boolean near(int rgb, int reference, int limit) {
        int r = ((rgb >> 16) & 255) - ((reference >> 16) & 255);
        int g = ((rgb >> 8) & 255) - ((reference >> 8) & 255);
        int b = (rgb & 255) - (reference & 255);
        return r * r + g * g + b * b <= limit * limit;
    }
}
