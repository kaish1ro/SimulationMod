package com.eternity.simulation.village;

import java.util.*;
import java.util.function.Function;
import java.util.function.Consumer;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

final class VergeSprings {
    private final Set<Long> allowed = new HashSet<>();
    private final Map<BlockPos, Boolean> candidates = new LinkedHashMap<>();
    private record WetColumn(boolean authored, double distance, int ground, int target) {}
    private final Map<BlockPos, WetColumn> wet = new HashMap<>();

    void wetColumn(int x, int z, boolean authored, double distance, int ground, int target) {
        wet.put(new BlockPos(x, ground + 1, z), new WetColumn(authored, distance, ground, target));
    }

    void apply(Function<BlockPos, BlockState> read, BiConsumer<BlockPos, BlockState> write,
               Consumer<BlockPos> schedule, HarmonicVerge field) {
        var edits = plan(read);
        edits.forEach(write);
        Set<BlockPos> boundary = new HashSet<>();
        for (var p : edits.keySet()) {
            var sample = wet.get(p);
            if (sample != null) field.sampleTerrain(p.m_123341_(), p.m_123343_(), sample.authored,
                    false, sample.distance, sample.ground, sample.target);
            for (var direction : net.minecraft.core.Direction.values()) {
                var q = p.m_121945_(direction);
                if (edits.containsKey(q)) continue;
                var state = read.apply(q);
                if (state.m_60713_(Blocks.f_49990_) && !source(state)) boundary.add(q);
            }
        }
        boundary.forEach(schedule);
    }

    private static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    private static boolean source(BlockState state) {
        return state.m_60713_(Blocks.f_49990_) && state.m_60819_().m_76170_();
    }

    // Capture only surveyed, unprotected columns. Never follow a stream into the template.
    void sample(Function<BlockPos, BlockState> read, int x, int ground, int z, int target, int fence) {
        allowed.add(key(x, z));
        int bottom = Math.max(65, Math.max(fence + 3, target + 2));
        for (int y = ground + 1; y >= bottom; y--) {
            var pos = new BlockPos(x, y, z);
            if (source(read.apply(pos))) candidates.put(pos, y <= ground);
        }
    }

    private static boolean isolated(Function<BlockPos, BlockState> read, BlockPos p) {
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
            for (int dy = -1; dy <= 1; dy++)
                if ((dx != 0 || dy != 0 || dz != 0) && source(read.apply(p.m_7918_(dx, dy, dz)))) return false;
        return true;
    }

    Map<BlockPos, BlockState> plan(Function<BlockPos, BlockState> read) {
        Map<BlockPos, BlockState> edits = new LinkedHashMap<>();
        var air = Blocks.f_50016_.m_49966_();
        for (var entry : candidates.entrySet()) {
            var start = entry.getKey();
            if (!source(read.apply(start)) || !isolated(read, start)) continue;
            edits.put(start, entry.getValue() ? Blocks.f_50069_.m_49966_() : air);
            var queue = new ArrayDeque<BlockPos>();
            queue.add(start);
            // Only flowing water at or below this outlet. Remaining flow decays normally.
            int budget = 1024;
            while (!queue.isEmpty() && budget-- > 0) {
                var p = queue.removeFirst();
                int depth = read.apply(p).m_61143_(net.minecraft.world.level.block.LiquidBlock.f_54688_) & 7;
                for (var dir : net.minecraft.core.Direction.values()) {
                    if (dir == net.minecraft.core.Direction.UP) continue;
                    var q = p.m_121945_(dir);
                    if (q.m_123342_() < Math.max(64, start.m_123342_() - 32) || edits.containsKey(q)
                            || !allowed.contains(key(q.m_123341_(), q.m_123343_()))) continue;
                    var state = read.apply(q);
                    if (!state.m_60713_(Blocks.f_49990_) || source(state)) continue;
                    if (dir != net.minecraft.core.Direction.DOWN
                            && (state.m_61143_(net.minecraft.world.level.block.LiquidBlock.f_54688_) & 7) <= depth)
                        continue;
                    edits.put(q, air);
                    queue.addLast(q);
                }
            }
        }
        return edits;
    }
}
