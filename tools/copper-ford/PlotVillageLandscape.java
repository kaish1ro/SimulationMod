package com.eternity.simulation.village;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MossBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

final class PlotVillageLandscape {
    static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> ORES =
            net.minecraft.tags.TagKey.m_203882_(Registries.f_256747_, new net.minecraft.resources.ResourceLocation("forge", "ores"));
    private static final int FLAGS = 18;
    private static final Direction[] FACES = Direction.values();
    private static final int VEGETATION_LIMIT = 256;
    private static final Set<Block> OAK_WOOD = Set.of(Blocks.f_49999_, Blocks.f_50011_, Blocks.f_50010_, Blocks.f_50044_);
    private static final Set<Block> BIRCH_WOOD = Set.of(Blocks.f_50001_, Blocks.f_50013_, Blocks.f_50006_, Blocks.f_50046_);
    private static final int[][] MINE = {
            {82, 108, 35}, {83, 110, 35}, {83, 115, 35}, {84, 119, 35}, {84, 124, 35}, {83, 127, 35}
    };
    private static final int[][] MINE_ENTRANCE = {
            {84, 83, 35}, {86, 83, 35}, {89, 83, 35}
    };
    private static final int[][] SOUTH = {
            {50, 106, 41}, {47, 106, 41}, {45, 107, 41}, {43, 109, 41}, {43, 115, 41},
            {44, 121, 40}, {44, 125, 40}, {44, 127, 40}
    };
    private static final int[][] GROVES = {
            {-8, 12}, {-19, 28}, {-9, 49}, {-14, 67}, {-9, 93}, {-19, 106}, {-14, 119},
            {-4, 139}, {12, 141}, {24, 134}, {31, 146}, {59, 137}, {62, 151}, {72, 144},
            {97, 137}, {103, 146}, {115, 139}, {122, 113}, {114, 101}, {120, 81},
            {115, 61}, {122, 45}, {113, 27}, {118, 11}, {112, -6}, {95, -11}, {63, -13},
            {48, -9}, {25, -11}, {8, -13}
    };

    private PlotVillageLandscape() {}

    static void finish(ServerLevel level, BlockPos origin, int width, int length) {
        finish(level, origin, width, length, false, false);
    }

    static void finish(ServerLevel level, BlockPos origin, int width, int length, boolean authoredVerge, boolean shaped) {
        if (!shaped) restoreCrowns(level, origin, width, length);
        layInside(level, origin, MINE_ENTRANCE);
        trail(level, origin, MINE, authoredVerge ? 0 : 27, 4);
        trail(level, origin, SOUTH, authoredVerge ? 0 : 25, -7);
        if (!shaped) grove(level, origin, width, length);

    }

    private static void trail(ServerLevel level, BlockPos origin, int[][] nodes, int extension, int drift) {
        layInside(level, origin, nodes);
        int[] gate = nodes[nodes.length - 1];
        int y = origin.m_123342_() + gate[2];
        for (int step = 1; step <= extension; step++) {
            int x = origin.m_123341_() + gate[0] + (int) Math.round(drift * Math.sin(step * 0.065));
            int z = origin.m_123343_() + gate[1] + step;
            int ground = ground(level, x, z);
            int surface = level.m_6924_(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            if (surface > ground && level.m_8055_(new BlockPos(x, surface, z)).m_60713_(Blocks.f_49990_)) {
                ground = surface + 1;
            }
            y += Integer.compare(ground, y);
            int half = step > extension - 5 ? 0 : 1;
            for (int dx = -half; dx <= half; dx++) {
                surfacePath(level, new BlockPos(x + dx, y, z), false, true);
            }
        }
    }

    private static void layInside(ServerLevel level, BlockPos origin, int[][] nodes) {
        for (int i = 1; i < nodes.length; i++) {
            int[] from = nodes[i - 1];
            int[] to = nodes[i];
            int steps = Math.max(Math.abs(to[0] - from[0]), Math.abs(to[1] - from[1]));
            for (int step = 0; step <= steps; step++) {
                double fraction = (double) step / steps;
                int x = interpolate(from[0], to[0], fraction);
                int z = interpolate(from[1], to[1], fraction);
                int y = interpolate(from[2], to[2], fraction);
                if (from[1] == to[1]) {
                    for (int dz = 0; dz <= 1; dz++) surfacePath(level, origin.m_7918_(x, y, z + dz), false, false);
                } else {
                    for (int dx = -1; dx <= 1; dx++) {
                        surfacePath(level, origin.m_7918_(x + dx, y, z), z == 127, false);
                    }
                }
            }
        }

    }

    private static int interpolate(int from, int to, double fraction) {
        return (int) Math.round(from + (to - from) * fraction);
    }

    private static void surfacePath(ServerLevel level, BlockPos surface, boolean gate, boolean outside) {
        int x = surface.m_123341_();
        int y = surface.m_123342_();
        int z = surface.m_123343_();
        int ground = ground(level, x, z);
        if (outside && (protectedColumn(level, x, z, ground)
                || !level.m_8055_(new BlockPos(x, ground + 1, z)).m_60819_().m_76178_())) return;
        if (outside) {
            for (int height = Math.min(ground + 1, y); height <= y + 3; height++) {
                if (treePart(level.m_8055_(new BlockPos(x, height, z)))) return;
            }
        }
        if (outside) {
            for (int height = Math.max(ground + 1, level.m_141937_()); height < y; height++) {
                set(level, new BlockPos(x, height, z), Blocks.f_50493_.m_49966_());
            }
        } else if (!gate && !canLayPath(level.m_8055_(surface))) {
            return;
        }
        BlockState path = Blocks.f_152481_.m_49966_();
        if (((x * 17 + z * 31) & 15) == 4) path = Blocks.f_50546_.m_49966_();
        set(level, surface, path);
        int clearTo = gate ? y + 6 : outside ? Math.max(y + 3, ground) : y + 2;
        for (int height = y + 1; height <= clearTo; height++) {
            BlockPos pos = new BlockPos(x, height, z);
            BlockState state = level.m_8055_(pos);
            if (gate || outside || treePart(state) || state.m_247087_() || canLayPath(state)) {
                if (!state.m_60795_()) set(level, pos, Blocks.f_50016_.m_49966_());
            }
        }
    }

    private static boolean canLayPath(BlockState state) {
        return state.m_60795_() || state.m_60713_(Blocks.f_50440_) || state.m_60713_(Blocks.f_50493_)
                || state.m_60713_(Blocks.f_50546_) || state.m_60713_(Blocks.f_152481_) || treePart(state);
    }

    static int ground(LevelReader level, int x, int z) {
        int y = level.m_6924_(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        var pos = new BlockPos.MutableBlockPos(x, y, z);
        while (y > level.m_141937_()) {
            BlockState state = level.m_8055_(pos.m_122178_(x, y, z));
            if (isGround(state)) break;
            y--;
        }
        return y;
    }

    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> SANDSTONE =
            net.minecraft.tags.TagKey.m_203882_(Registries.f_256747_, new net.minecraft.resources.ResourceLocation("forge", "sandstone"));

    static boolean sandyGround(BlockState state) {
        return state.m_204336_(BlockTags.f_13029_) || state.m_204336_(SANDSTONE)
                || state.m_60734_() instanceof net.minecraft.world.level.block.SandBlock
                || net.minecraft.core.registries.BuiltInRegistries.f_256975_.m_7981_(state.m_60734_()).toString().equals("biomesoplenty:orange_sandstone");
    }

    static boolean protectedColumn(ServerLevel level, int x, int z, int ground) {
        return protectedColumn(level, x, z, ground, false);
    }

    static boolean protectedColumn(ServerLevel level, int x, int z, int ground, boolean snowTerrain) {
        var pos = new BlockPos.MutableBlockPos();
        BlockState surface = level.m_8055_(pos.m_122178_(x, ground, z));
        if (snowTerrain && snowpack(surface)) return false;
        return !(sandyGround(surface) || surface.m_204336_(ORES) || surface.m_204336_(BlockTags.f_13061_)
                || surface.m_204336_(BlockTags.f_144274_) || surface.m_60713_(Blocks.f_50440_) || surface.m_60713_(Blocks.f_50493_)
                || surface.m_60713_(Blocks.f_50546_) || surface.m_60713_(Blocks.f_50069_)
                || surface.m_60713_(Blocks.f_49992_) || surface.m_60713_(Blocks.f_49993_)
                || surface.m_60713_(Blocks.f_49994_));
    }

    static boolean snowLayer(BlockState state) {
        return state.m_60734_() instanceof net.minecraft.world.level.block.SnowLayerBlock;
    }

    static boolean snowpack(BlockState state) {
        return state.m_60713_(Blocks.f_50127_);
    }

    static void cleanPlants(ServerLevel level, int x, int z, int low, int high) {
        var pos = new BlockPos.MutableBlockPos();
        for (int y = Math.max(low, level.m_141937_()); y <= Math.min(high, level.m_151558_() - 1); y++) {
            BlockState state = level.m_8055_(pos.m_122178_(x, y, z));
            if ((plant(state) || snowLayer(state))
                    && (!state.m_60710_(level, pos) || level.m_8055_(pos.m_7495_()).m_60795_())) {
                set(level, pos, Blocks.f_50016_.m_49966_());
            }
        }
    }

    static void cleanVegetationChunk(ServerLevel level, ChunkAccess chunk, int x, int z, BlockPos origin,
            int width, int length, BitSet protectedColumns) {
        var supported = new HashSet<BlockPos>();
        var pos = new BlockPos.MutableBlockPos();
        int minimum = level.m_141937_();
        int nearSurfaceY = origin.m_123342_() + 22;
        for (int dz = 0; dz < 16; dz++) for (int dx = 0; dx < 16; dx++) {
            if (protectedColumns.get(dx + 16 * dz)) continue;
            int localX = x + dx - origin.m_123341_();
            int localZ = z + dz - origin.m_123343_();
            boolean outside = localX < 0 || localX >= width || localZ < 0 || localZ >= length;
            int top = chunk.m_5885_(Heightmap.Types.WORLD_SURFACE, dx, dz);
            int terrain = chunk.m_5885_(Heightmap.Types.OCEAN_FLOOR, dx, dz);
            int low = Math.max(minimum, Math.min(nearSurfaceY, terrain - 3));
            // Work upwards so a moss carpet is checked after the leaves beneath it.
            for (int y = low; y <= top; y++) {
                pos.m_122178_(x + dx, y, z + dz);
                BlockState state = chunk.m_8055_(pos);
                if (snowLayer(state) && !state.m_60710_(level, pos)
                        || unsupportedVegetation(level, pos, state, supported, outside)) {
                    set(level, pos, state.m_60819_().m_76188_());
                }
            }
        }
    }

    static boolean unsupportedVegetation(LevelReader level, BlockPos pos, BlockState state, Set<BlockPos> supported,
            boolean outside) {
        if (state.m_60795_()) return false;
        if (outside && (state.m_60713_(Blocks.f_50050_) || state.m_60713_(Blocks.f_50052_))
                && !state.m_61143_(LeavesBlock.f_54419_)) {
            Set<Block> wood = state.m_60713_(Blocks.f_50050_) ? OAK_WOOD : BIRCH_WOOD;
            return !hasMatchingTrunk(level, pos.m_7949_(), state.m_60734_(), wood);
        }
        if (connectedVegetation(state)) return !hasVegetationAnchor(level, pos.m_7949_(), supported);
        if (state.m_60713_(Blocks.f_152543_)) return level.m_8055_(pos.m_7495_()).m_60795_();
        return plant(state) && !state.m_60710_(level, pos);
    }

    private static boolean hasMatchingTrunk(LevelReader level, BlockPos start, Block leaf, Set<Block> wood) {
        var seen = new HashSet<BlockPos>();
        var pending = new ArrayDeque<BlockPos>();
        seen.add(start);
        pending.add(start);
        // Vanilla leaves stay alive up to six face-adjacent steps from a log.
        for (int distance = 1; distance <= 6 && !pending.isEmpty(); distance++) {
            int count = pending.size();
            while (count-- > 0) {
                BlockPos pos = pending.remove();
                for (Direction face : FACES) {
                    BlockPos next = pos.m_121945_(face);
                    if (seen.contains(next)) continue;
                    if (!vegetationNeighborLoaded(level, pos, next)) return true;
                    Block block = level.m_8055_(next).m_60734_();
                    if (wood.contains(block)) return true;
                    if (block == leaf && seen.add(next)) pending.add(next);
                }
            }
        }
        return false;
    }

    private static boolean connectedVegetation(BlockState state) {
        return leaf(state) || state.m_60734_() instanceof MossBlock;
    }

    private static boolean hasVegetationAnchor(LevelReader level, BlockPos start, Set<BlockPos> supported) {
        if (supported.contains(start)) return true;
        var seen = new HashSet<BlockPos>();
        var pending = new ArrayDeque<BlockPos>();
        seen.add(start);
        pending.add(start);
        while (!pending.isEmpty()) {
            BlockPos pos = pending.remove();
            for (Direction face : FACES) {
                BlockPos next = pos.m_121945_(face);
                if (seen.contains(next)) continue;
                // A crown reaching into an unloaded chunk may belong to a tree outside the work area.
                if (!vegetationNeighborLoaded(level, pos, next)) {
                    supported.addAll(seen);
                    return true;
                }
                BlockState adjacent = level.m_8055_(next);
                if (adjacent.m_60795_()) continue;
                boolean connected = connectedVegetation(adjacent);
                if (supported.contains(next) || (!connected && (adjacent.m_60783_(level, next, face.m_122424_())
                        || log(adjacent)))) {
                    supported.addAll(seen);
                    return true;
                }
                if (connected) {
                    seen.add(next);
                    pending.add(next);
                    if (seen.size() >= VEGETATION_LIMIT) {
                        supported.addAll(seen);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean vegetationNeighborLoaded(LevelReader level, BlockPos pos, BlockPos next) {
        int chunkX = next.m_123341_() >> 4, chunkZ = next.m_123343_() >> 4;
        return (chunkX == pos.m_123341_() >> 4 && chunkZ == pos.m_123343_() >> 4)
                || level.m_7232_(chunkX, chunkZ);
    }

    static boolean plant(BlockState state) {
        return state.m_60734_() instanceof net.minecraft.world.level.block.BushBlock
                || state.m_60734_() instanceof net.minecraftforge.common.IPlantable;
    }

    static boolean isGround(BlockState state) {
        return !state.m_60795_() && !state.m_247087_() && !plant(state) && !snowLayer(state)
                && !(state.m_60734_() instanceof net.minecraft.world.level.block.PumpkinBlock)
                && !(state.m_60734_() instanceof net.minecraft.world.level.block.LiquidBlock) && !treePart(state);
    }

    static boolean treePart(BlockState state) {
        return log(state) || leaf(state);
    }

    private static boolean log(BlockState state) {
        if (state.m_204336_(BlockTags.f_13106_)) return true;
        var id = net.minecraft.core.registries.BuiltInRegistries.f_256975_.m_7981_(state.m_60734_());
        return id.m_135827_().equals("quark") && id.m_135815_().startsWith("hollow_") && id.m_135815_().endsWith("_log");
    }

    private static boolean leaf(BlockState state) {
        return state.m_60734_() instanceof LeavesBlock || state.m_204336_(BlockTags.f_13035_);
    }

    static void removeTree(ServerLevel level, BlockPos contact) {
        // Follow the contacted crown to the closest trunk, including branches on the other side of a chunk.
        var frontier = new java.util.HashSet<BlockPos>();
        var seen = new java.util.HashSet<BlockPos>();
        frontier.add(contact);
        BlockPos trunk = null;
        for (int depth = 0; depth <= 12 && trunk == null && !frontier.isEmpty(); depth++) {
            var next = new java.util.HashSet<BlockPos>();
            for (var p : frontier) {
                if (!seen.add(p)) continue;
                var state = level.m_8055_(p);
                if (log(state)) { trunk = p; break; }
                if (leaf(state)) for (var dir : net.minecraft.core.Direction.values()) next.add(p.m_121945_(dir));
            }
            frontier = next;
        }
        if (trunk == null) {
            if (leaf(level.m_8055_(contact))) set(level, contact, Blocks.f_50016_.m_49966_());
            return;
        }
        var wood = level.m_8055_(trunk).m_60734_();
        var logs = new java.util.HashSet<BlockPos>();
        var queue = new java.util.ArrayDeque<BlockPos>();
        logs.add(trunk);
        queue.add(trunk);
        while (!queue.isEmpty()) {
            var p = queue.remove();
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) {
                var q = p.m_7918_(dx, dy, dz);
                if (Math.abs(q.m_123341_()-trunk.m_123341_()) > 18 || Math.abs(q.m_123343_()-trunk.m_123343_()) > 18) continue;
                if (!logs.contains(q) && level.m_8055_(q).m_60713_(wood)) { logs.add(q); queue.add(q); }
            }
        }
        // Only remove wood connected to foliage. This excludes isolated timber posts.
        var foliage = new HashSet<BlockPos>();
        var nearbyLeaves = new HashSet<BlockPos>();
        frontier = logs;
        for (int depth = 0; depth < 16 && !frontier.isEmpty(); depth++) {
            var next = new HashSet<BlockPos>();
            for (var p : frontier) for (var dir : FACES) {
                var q = p.m_121945_(dir);
                if (leaf(level.m_8055_(q)) && nearbyLeaves.add(q)) {
                    next.add(q);
                    if (depth < 10) foliage.add(q);
                }
            }
            frontier = next;
        }
        if (foliage.isEmpty()) {
            // Fallen logs and bare trunks are cleared during the pre-placement survey too.
            if (!isGround(level.m_8055_(trunk.m_7495_())) && logs.stream().noneMatch(p -> isGround(level.m_8055_(p.m_7495_())))) return;
        }
        // A neighbouring trunk may support this crown through leaves beyond the removal area.
        var kept = new HashSet<BlockPos>();
        for (var p : nearbyLeaves) for (var dir : FACES) {
            var q = p.m_121945_(dir);
            if (!logs.contains(q) && log(level.m_8055_(q))) {
                kept.add(p);
                queue.add(p);
                break;
            }
        }
        for (int depth = 0; depth < 6; depth++) {
            int size = queue.size();
            while (size-- > 0) {
                var p = queue.remove();
                foliage.remove(p);
                for (var dir : FACES) {
                    var q = p.m_121945_(dir);
                    if (nearbyLeaves.contains(q) && kept.add(q)) queue.add(q);
                }
            }
        }
        var air = Blocks.f_50016_.m_49966_();
        for (var p : logs) set(level, p, air);
        for (var p : foliage) set(level, p, air);
    }

    private static void restoreCrowns(ServerLevel level, BlockPos origin, int width, int length) {
        for (int z = 0; z < length; z++) {
            crown(level, origin, 0, z, -1, 0);
            crown(level, origin, width - 1, z, 1, 0);
        }
        for (int x = 0; x < width; x++) {
            crown(level, origin, x, 0, 0, -1);
            crown(level, origin, x, length - 1, 0, 1);
        }
    }

    private static void crown(ServerLevel level, BlockPos origin, int x, int z, int dx, int dz) {
        int top = level.m_6924_(Heightmap.Types.WORLD_SURFACE, origin.m_123341_() + x, origin.m_123343_() + z);
        for (int y = 24; y < Math.min(74, top - origin.m_123342_()); y++) {
            BlockState leaf = level.m_8055_(origin.m_7918_(x, y, z));
            if (leaf.m_204336_(BlockTags.f_13106_)) {
                BlockState inner = level.m_8055_(origin.m_7918_(x - dx, y, z - dz));
                if (inner.m_60734_() instanceof LeavesBlock) leaf = inner;
            }
            if (!(leaf.m_60734_() instanceof LeavesBlock)) continue;
            for (int outward = 1; outward <= 3; outward++) {
                BlockState inward = level.m_8055_(origin.m_7918_(x - dx * outward, y, z - dz * outward));
                if (outward > 1 && !treePart(inward)) break;
                if (outward == 3 && ((x * 19 + z * 7 + y) & 3) == 0) continue;
                BlockPos destination = origin.m_7918_(x + dx * outward, y, z + dz * outward);
                if (level.m_8055_(destination).m_60795_()) {
                    set(level, destination, leaf.m_61124_(LeavesBlock.f_54419_, true));
                }
            }
        }
    }

    private static void grove(ServerLevel level, BlockPos origin, int width, int length) {
        var random = RandomSource.m_216335_(level.m_7328_() ^ origin.m_121878_());
        var generator = level.m_7726_().m_8481_();
        var features = level.m_9598_().m_175515_(Registries.f_256911_);
        for (int i = 0; i < GROVES.length; i++) {
            int[] site = GROVES[i];
            int x = origin.m_123341_() + site[0];
            int z = origin.m_123343_() + site[1];
            var feature = features.m_246971_(i % 6 == 0 ? TreeFeatures.f_195125_
                    : i % 4 == 0 ? TreeFeatures.f_195127_ : TreeFeatures.f_195123_).m_203334_();
            for (int attempt = 0; attempt < 4; attempt++) {
                int xx = x + (attempt == 0 ? 0 : random.m_188503_(7) - 3);
                int zz = z + (attempt == 0 ? 0 : random.m_188503_(7) - 3);
                int localX = xx - origin.m_123341_(), localZ = zz - origin.m_123343_();
                if (localX >= -7 && localX < width + 7 && localZ >= -7 && localZ < length + 7) continue;
                int y = ground(level, xx, zz);
                var base = new BlockPos(xx, y, zz);
                if (level.m_8055_(base).m_60713_(Blocks.f_50440_)
                        && feature.m_224953_(level, generator, random, base.m_7494_())) break;
            }
        }
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.m_7731_(pos, state, FLAGS);
    }
}
