package com.eternity.simulation.village;

import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class VergeSpringsTest {
    public static void main(String[] args) {
        net.minecraft.SharedConstants.m_183705_(net.minecraft.DetectedVersion.m_195834_());
        net.minecraft.server.Bootstrap.m_135870_();
        var water = Blocks.f_49990_.m_49966_();
        var flow = water.m_61124_(LiquidBlock.f_54688_, 1);
        var air = Blocks.f_50016_.m_49966_();
        var map = new HashMap<BlockPos, BlockState>();
        var source = new BlockPos(-316, 91, 2043);
        map.put(source, water);
        map.put(new BlockPos(-317, 91, 2043), flow);
        map.put(new BlockPos(-317, 90, 2043), flow);
        map.put(new BlockPos(-318, 90, 2043), flow); // protected column
        var springs = new VergeSprings();
        for (int x = -317; x <= -315; x++) springs.sample(p -> map.getOrDefault(p, air), x, 90, 2043, 85, 81);
        if (springs.plan(p -> map.getOrDefault(p, air)).size() != 3)
            throw new AssertionError("exposed spring and downhill stream left on the cut");
        var field = new HarmonicVerge(-330, 2030, 30, 30);
        springs.wetColumn(-316, 2043, false, 1, 90, 85);
        var ticks = new java.util.HashSet<BlockPos>();
        springs.apply(p -> map.getOrDefault(p, air), (p, state) -> {}, ticks::add, field);
        if (!ticks.contains(new BlockPos(-318, 90, 2043)) || ticks.size() != 1)
            throw new AssertionError("stranded stream at edge");
        if (field.fenceCount() != 1) throw new AssertionError("drained terrain missing from solver");
        var pond = new BlockPos(-316, 91, 2044);
        map.put(pond, water);
        if (!springs.plan(p -> map.getOrDefault(p, air)).isEmpty()) throw new AssertionError("pond");
        map.remove(pond);
        for (int y : new int[]{61, 81, 91, 150}) {
            for (var liquid : new BlockState[]{water, flow, Blocks.f_49991_.m_49966_()}) {
                var test = new VergeSprings();
                var pos = new BlockPos(0, y, 0);
                map.put(pos, liquid);
                test.sample(p -> map.getOrDefault(p, air), 0, y + 3, 0, y - 3, 81);
                if (test.plan(p -> map.getOrDefault(p, air)).size() != (liquid == water && y > 83 ? 1 : 0))
                    throw new AssertionError("buried spring, low water or lava at " + y);
                var stable = new VergeSprings();
                stable.sample(p -> map.getOrDefault(p, air), 0, y - 1, 0, y - 1, 81);
                if (!stable.plan(p -> map.getOrDefault(p, air)).isEmpty()) throw new AssertionError("stable spring");
                map.remove(pos);
            }
        }
        var merged = new VergeSprings();
        int[] levels = {0, 1, 2, 1, 0};
        for (int x = 0; x < levels.length; x++) {
            map.put(new BlockPos(x, 91, 0), water.m_61124_(LiquidBlock.f_54688_, levels[x]));
            merged.sample(p -> map.getOrDefault(p, air), x, 90, 0, x == 0 ? 85 : 90, 81);
        }
        if (merged.plan(p -> map.getOrDefault(p, air)).containsKey(new BlockPos(3, 91, 0)))
            throw new AssertionError("upstream water from second source");
        System.out.println("Verge spring checks passed");
    }
}
