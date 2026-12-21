package com.eternity.simulation.village;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntBinaryOperator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

final class PlotVillageCleanup {
    private static final int EMPTY = Integer.MIN_VALUE;
    private static final int FLAGS = 18;
    private static final int MAX_FRAGMENT_BLOCKS = 192;
    private static final int MAX_PILLAR_COLUMNS = 18;
    private static final int MAX_GAP_WIDTH = 6;
    private static final int[][] RIM = {{-3, 0}, {3, 0}, {0, -3}, {0, 3}, {-3, -3}, {-3, 3}, {3, -3}, {3, 3}};
    private static final int[][] SIDES = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
    private static final Direction[] FACES = Direction.values();
    private static final Block COBBLE = BuiltInRegistries.f_256975_.m_7745_(new ResourceLocation("minecraft", "cobblestone"));
    private static final Block MOSSY_COBBLE = BuiltInRegistries.f_256975_.m_7745_(new ResourceLocation("minecraft", "mossy_cobblestone"));

    private final int minX, minZ, width, length;
    private final int minimumSurface;
    private final int[] heights, cuts, fills, spans;
    private final int[] shelfFloors;
    private int[] relief;
    private final BitSet bandEditable = new BitSet();
    private double[] distances;
    private int[] band, limits;
    private final BitSet changed = new BitSet();
    private final BitSet eligible;
    private final BitSet checkedPillars;
    private final BitSet exposedShelves;
    private final BitSet openedShelves;
    private final Set<BlockPos> checkedFragments = new HashSet<>();

    PlotVillageCleanup(int minX, int minZ, int width, int length, int minimumSurface) {
        this.minX = minX;
        this.minZ = minZ;
        this.width = width;
        this.length = length;
        this.minimumSurface = minimumSurface;
        int size = width * length;
        heights = new int[size];
        cuts = new int[size];
        fills = new int[size];
        spans = new int[size];
        shelfFloors = new int[size];
        eligible = new BitSet(size);
        checkedPillars = new BitSet(size);
        exposedShelves = new BitSet(size);
        openedShelves = new BitSet(size);
        Arrays.fill(heights, EMPTY);
        Arrays.fill(cuts, EMPTY);
        Arrays.fill(fills, EMPTY);
        Arrays.fill(shelfFloors, EMPTY);
    }

    void capture(ServerLevel level, int chunkX, int chunkZ, BitSet editable) {
        var pos = new BlockPos.MutableBlockPos();
        for (int dz = 0; dz < 16; dz++) for (int dx = 0; dx < 16; dx++) {
            int x = chunkX + dx, z = chunkZ + dz;
            int i = index(x, z);
            int y = PlotVillageLandscape.ground(level, x, z);
            int bottom = Math.max(level.m_141937_(), y - 16);
            while (y >= bottom && !terrain(level.m_8055_(pos.m_122178_(x, y, z)))) y--;
            heights[i] = y >= bottom ? y : EMPTY;
            if (editable != null && editable.get(dx + dz * 16)) eligible.set(i);
        }
    }

    void planPillars(int chunkX, int chunkZ) {
        for (int z = chunkZ; z < chunkZ + 16; z++) for (int x = chunkX; x < chunkX + 16; x++) {
            int i = index(x, z);
            if (!eligible.get(i) || checkedPillars.get(i)) continue;
            int base = rimHeight(x, z);
            if (base == EMPTY || heights[i] - base < 5) continue;
            planPillar(x, z, base);
        }
    }

    private void planPillar(int x, int z, int base) {
        var cluster = new ArrayList<Integer>();
        var visited = new HashSet<Integer>();
        int first = index(x, z);
        cluster.add(first);
        visited.add(first);
        int rim = base;
        for (int head = 0; head < cluster.size(); head++) {
            int current = cluster.get(head);
            int xx = minX + current % width, zz = minZ + current / width;
            for (var side : SIDES) {
                int nx = xx + side[0], nz = zz + side[1];
                int neighbor = index(nx, nz);
                if (neighbor < 0 || heights[neighbor] == EMPTY) return;
                int h = heights[neighbor];
                if (h < base + 3) {
                    rim = Math.max(rim, h);
                    continue;
                }
                if (!visited.add(neighbor)) continue;
                if (!eligible.get(neighbor) || Math.abs(nx - x) > 4 || Math.abs(nz - z) > 4
                        || cluster.size() == MAX_PILLAR_COLUMNS) return;
                cluster.add(neighbor);
            }
        }
        if (heights[first] - rim < 4) return;
        for (int i : cluster) {
            cuts[i] = rim;
            checkedPillars.set(i);
        }
    }

    private int rimHeight(int x, int z) {
        int[] sample = new int[RIM.length];
        for (int i = 0; i < RIM.length; i++) {
            sample[i] = height(x + RIM[i][0], z + RIM[i][1]);
            if (sample[i] == EMPTY) return EMPTY;
        }
        Arrays.sort(sample);
        return sample[4];
    }

    void planOverhangs(BlockGetter level, int chunkX, int chunkZ, IntBinaryOperator edgeHeight) {
        var pos = new BlockPos.MutableBlockPos();
        for (int z = chunkZ; z < chunkZ + 16; z++) for (int x = chunkX; x < chunkX + 16; x++) {
            int i = index(x, z);
            if (!eligible.get(i)) continue;
            int high = heights[i], edge = edgeHeight.applyAsInt(x, z);
            if (edge == EMPTY || high == EMPTY || high - edge < 4) continue;
            int y = high;
            while (high - y < 9 && terrain(level.m_8055_(pos.m_122178_(x, y, z)))) y--;
            if (high == y || high - y == 9) continue;
            int base = y + 1;
            while (base - y <= 20 && dryGap(level.m_8055_(pos.m_122178_(x, y, z)))) y--;
            if (base - y < 3 || base - y > 21 || Math.abs(y - edge) > 10 || !isBank(level, x, z, y)) continue;
            shelfFloors[i] = y;
            if (hasLowerBank(x, z, y, base)) exposedShelves.set(i);
        }
    }

    private static boolean dryGap(BlockState state) {
        return state.m_60819_().m_76178_()
                && (state.m_60795_() || PlotVillageLandscape.plant(state) || PlotVillageLandscape.snowLayer(state));
    }

    private boolean hasLowerBank(int x, int z, int floor, int base) {
        int upper = Math.min(floor + 8, base - 2);
        for (int dz = -4; dz <= 4; dz++) for (int dx = -4 + Math.abs(dz); dx <= 4 - Math.abs(dz); dx++) {
            int neighbor = height(x + dx, z + dz);
            if (neighbor >= floor - 4 && neighbor <= upper) return true;
        }
        return false;
    }

    // Follow at most two adjoining roof columns from a confirmed opening.
    private boolean exposedShelf(int i, int steps) {
        if (exposedShelves.get(i)) return true;
        if (steps == 0) return false;
        int x = minX + i % width, z = minZ + i / width;
        for (var side : SIDES) {
            int neighbor = index(x + side[0], z + side[1]);
            if (neighbor >= 0 && shelfFloors[neighbor] != EMPTY
                    && Math.abs(heights[i] - heights[neighbor]) <= 3
                    && Math.abs(shelfFloors[i] - shelfFloors[neighbor]) <= 3
                    && exposedShelf(neighbor, steps - 1)) return true;
        }
        return false;
    }

    void trimPillars(ServerLevel level, int chunkX, int chunkZ, IntBinaryOperator edgeHeight, IntBinaryOperator originalHeight) {
        for (int z = chunkZ; z < chunkZ + 16; z++) for (int x = chunkX; x < chunkX + 16; x++) {
            int i = index(x, z);
            if (shelfFloors[i] != EMPTY && exposedShelf(i, 2)) {
                if (trimPillar(level, x, z, shelfFloors[i])) openedShelves.set(i);
                continue;
            }
            if (cuts[i] != EMPTY) trimPillar(level, x, z, cuts[i]);
            if (eligible.get(i)) pruneOverhang(level, x, z, edgeHeight.applyAsInt(x, z), originalHeight);
        }
    }

    private void pruneOverhang(ServerLevel level, int x, int z, int expected, IntBinaryOperator originalHeight) {
        int high = PlotVillageLandscape.ground(level, x, z);
        if (expected == EMPTY || high - expected < 4) return;
        var pos = new BlockPos.MutableBlockPos();
        int maxGap = originalHeight == null ? 10 : 16;
        int y = high;
        while (high - y < 5 && terrain(level.m_8055_(pos.m_122178_(x, y, z)))) y--;
        int base = y + 1;
        if (high == y || high - y == 5) return;
        while (base - y <= maxGap && level.m_8055_(pos.m_122178_(x, y, z)).m_60795_()) y--;
        int gap = base - y - 1;
        int edgeDifference = Math.abs(y - expected);
        boolean extended = gap > 10 || edgeDifference > 4;
        if (gap < 2 || gap > maxGap || edgeDifference > 8 || extended && originalHeight == null
                || !isBank(level, x, z, y)) return;
        for (var side : SIDES) for (int step = 1; step <= 3; step++) {
            int nx = x + step * side[0], nz = z + step * side[1];
            int nearby = height(nx, nz);
            if (nearby == EMPTY || nearby > base - 2) continue;
            // Only take a deeper roof edge where grading left it sticking out above a former neighbor.
            if (extended && (Math.abs(nearby - y) > 4 || originalHeight.applyAsInt(nx, nz) < base)) continue;
            trimPillar(level, x, z, y);
            return;
        }
    }

    void removeFragments(ServerLevel level, int chunkX, int chunkZ) {
        for (int z = chunkZ; z < chunkZ + 16; z++) for (int x = chunkX; x < chunkX + 16; x++) {
            if (eligible.get(index(x, z))) removeColumnFragments(level, x, z);
        }
    }

    private static boolean trimPillar(ServerLevel level, int x, int z, int target) {
        int high = PlotVillageLandscape.ground(level, x, z);
        if (high <= target) return false;
        var p = new BlockPos.MutableBlockPos();
        for (int y = high + 1; y > target; y--) {
            var state = level.m_8055_(p.m_122178_(x, y, z));
            if (!state.m_60819_().m_76178_()
                    || !(state.m_60795_() || terrain(state) || PlotVillageLandscape.plant(state)
                            || PlotVillageLandscape.snowLayer(state)
                            || PlotVillageLandscape.treePart(state))) return false;
        }
        if (!terrain(level.m_8055_(p.m_122178_(x, target, z)))) return false;
        for (int y = high + 1; y > target; y--) {
            p.m_122178_(x, y, z);
            var state = level.m_8055_(p);
            if (terrain(state) || PlotVillageLandscape.plant(state) || PlotVillageLandscape.snowLayer(state)) {
                level.m_7731_(p, Blocks.f_50016_.m_49966_(), FLAGS);
            }
        }
        if (level.m_8055_(p.m_122178_(x, target, z)).m_60713_(Blocks.f_50493_)) {
            level.m_7731_(p, Blocks.f_50440_.m_49966_(), FLAGS);
        }
        return true;
    }

    private void removeColumnFragments(ServerLevel level, int x, int z) {
        int high = PlotVillageLandscape.ground(level, x, z);
        for (int y = high; y >= Math.max(minimumSurface, high - 24); y--) {
            var p = new BlockPos(x, y, z);
            if (checkedFragments.contains(p) || !terrain(level.m_8055_(p))) continue;
            var below = level.m_8055_(p.m_7495_());
            if (!below.m_60795_() && !(below.m_60734_() instanceof LiquidBlock)) continue;
            var fragment = new ArrayList<BlockPos>();
            boolean supported = connectedTerrain(level, p, fragment);
            checkedFragments.addAll(fragment);
            if (supported) continue;
            for (BlockPos block : fragment) level.m_7731_(block, Blocks.f_50016_.m_49966_(), FLAGS);
        }
    }

    private boolean connectedTerrain(ServerLevel level, BlockPos first, List<BlockPos> fragment) {
        var seen = new HashSet<BlockPos>();
        fragment.add(first);
        seen.add(first);
        for (int head = 0; head < fragment.size(); head++) {
            var p = fragment.get(head);
            for (Direction side : FACES) {
                var next = p.m_121945_(side);
                if (!seen.add(next)) continue;
                int i = index(next.m_123341_(), next.m_123343_());
                if (i < 0 || heights[i] == EMPTY) return true;
                var state = level.m_8055_(next);
                if (!terrain(state)) {
                    if (PlotVillageLandscape.isGround(state)) return true;
                    continue;
                }
                if (!eligible.get(i) || next.m_123342_() < minimumSurface || checkedFragments.contains(next)
                        || fragment.size() >= MAX_FRAGMENT_BLOCKS) return true;
                fragment.add(next);
            }
        }
        return false;
    }

    void planPits(ServerLevel level, int chunkX, int chunkZ) {
        for (int z = chunkZ; z < chunkZ + 16; z++) for (int x = chunkX; x < chunkX + 16; x++) {
            if (height(x, z) < minimumSurface - 24) continue;
            planSpan(level, x, z, 1, 0);
            planSpan(level, x, z, 0, 1);
        }
    }

    private void planSpan(ServerLevel level, int x, int z, int dx, int dz) {
        int start = height(x, z);
        if (height(x + dx, z + dz) > start - 2 || !isBank(level, x, z, start)) return;
        for (int distance = 2; distance <= MAX_GAP_WIDTH + 1; distance++) {
            int xx = x + dx * distance, zz = z + dz * distance;
            int end = height(xx, zz);
            if (end == EMPTY) return;
            if (end < start - 4) continue;
            if (Math.abs(end - start) > 4 || !isBank(level, xx, zz, end)) return;
            if (!validSpan(level, x, z, dx, dz, start, end, distance)) continue;
            for (int step = 1; step < distance; step++) {
                int i = index(x + dx * step, z + dz * step);
                int target = interpolate(start, end, step, distance);
                if (fills[i] == EMPTY || distance < spans[i] || distance == spans[i] && target < fills[i]) {
                    fills[i] = target;
                    spans[i] = distance;
                }
            }
            return;
        }
    }

    private boolean validSpan(ServerLevel level, int x, int z, int dx, int dz, int start, int end, int distance) {
        var pos = new BlockPos.MutableBlockPos();
        for (int step = 1; step < distance; step++) {
            int xx = x + dx * step, zz = z + dz * step, i = index(xx, zz);
            if (i < 0 || !eligible.get(i) || openedShelves.get(i)) return false;
            int target = interpolate(start, end, step, distance);
            if (heights[i] > target - 2 || heights[i] < target - (distance <= 3 ? 32 : 26)) return false;
            for (int y = heights[i] + 1; y <= target + 2; y++) {
                var state = level.m_8055_(pos.m_122178_(xx, y, zz));
                if (!state.m_60819_().m_76178_() || !(state.m_60795_() || PlotVillageLandscape.plant(state))) return false;
            }
            var bottom = level.m_8055_(pos.m_122178_(xx, target - 2, zz));
            if (!bottom.m_60795_() && !terrain(bottom)) return false;
        }
        return true;
    }

    private static boolean isBank(BlockGetter level, int x, int z, int y) {
        var p = new BlockPos.MutableBlockPos();
        for (int depth = 0; depth <= 3; depth++) {
            if (!terrain(level.m_8055_(p.m_122178_(x, y - depth, z)))) return false;
        }
        return !PlotVillageSite.openFluid(level.m_8055_(p.m_122178_(x, y + 1, z)));
    }

    void fill(ServerLevel level, int chunkX, int chunkZ, IntBinaryOperator roadHeight) {
        var p = new BlockPos.MutableBlockPos();
        for (int z = chunkZ; z < chunkZ + 16; z++) for (int x = chunkX; x < chunkX + 16; x++) {
            int y = fills[index(x, z)];
            if (y == EMPTY) continue;
            level.m_7731_(p.m_122178_(x, y - 2, z), Blocks.f_50069_.m_49966_(), FLAGS);
            level.m_7731_(p.m_122178_(x, y - 1, z), Blocks.f_50493_.m_49966_(), FLAGS);
            Block surface = Math.abs(roadHeight.applyAsInt(x, z) - y) <= 1 ? Blocks.f_152481_ : Blocks.f_50440_;
            level.m_7731_(p.m_122178_(x, y, z), surface.m_49966_(), FLAGS);
            heights[index(x, z)] = y;
        }
    }

    void markChanges(IntBinaryOperator original, java.util.function.BiPredicate<Integer, Integer> allowed) {
        // Restrict the last pass to the immediate vicinity of actual earthworks.
        changed.clear();
        for (int i = eligible.nextSetBit(0); i >= 0; i = eligible.nextSetBit(i + 1)) {
            int x = minX + i % width, z = minZ + i / width;
            int old = original.applyAsInt(x, z);
            if (old == EMPTY || heights[i] == EMPTY || old == heights[i]) continue;
            for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                int j = index(x + dx, z + dz);
                if (j >= 0 && eligible.get(j)) changed.set(j);
            }
        }
        for (int i = changed.nextSetBit(0); i >= 0; i = changed.nextSetBit(i + 1)) {
            if (!allowed.test(minX + i % width, minZ + i / width)) changed.clear(i);
        }
    }

    void planRelief(IntBinaryOperator original, java.util.function.BiPredicate<Integer, Integer> allowed) {
        markChanges(original, allowed);
        relief = VergeRelief.plan(heights, width, changed::get);
    }

    void applyRelief(ServerLevel level, int chunkX, int chunkZ) {
        if (relief == null) return;
        for (int z = chunkZ; z < chunkZ + 16; z++) for (int x = chunkX; x < chunkX + 16; x++) {
            int i = index(x, z);
            if (relief[i] != heights[i]) repair(level, x, z, heights[i], relief[i]);
        }
    }

    // Every cell must be editable and dry before the first write, even if
    // the span crosses a chunk boundary. Only surveyed banks can anchor it.
    private VergeRelief.Span span(ServerLevel level, int x, int z, int dx, int dz) {
        var span = VergeRelief.span(d -> height(x + d * dx, z + d * dz), (d, target) -> {
            int xx = x + d * dx, zz = z + d * dz, i = index(xx, zz);
            return i >= 0 && changed.get(i) && target >= minimumSurface
                    && canRepair(level, xx, zz, heights[i], target, true);
        }, d -> fills[index(x + d * dx, z + d * dz)] != EMPTY);
        if (span == null || !slotBank(level, x + span.left() * dx, z + span.left() * dz, span.a())
                || !slotBank(level, x + span.right() * dx, z + span.right() * dz, span.b())) return null;
        return span;
    }

    private boolean slotBank(ServerLevel level, int x, int z, int y) {
        // A verified span from the PITS pass is three blocks thick.
        if (fills[index(x, z)] != y) return isBank(level, x, z, y);
        var p = new BlockPos.MutableBlockPos();
        for (int depth = 0; depth < 3; depth++)
            if (!terrain(level.m_8055_(p.m_122178_(x, y - depth, z)))) return false;
        return !PlotVillageSite.openFluid(level.m_8055_(p.m_122178_(x, y + 1, z)));
    }

    void sealSlot(ServerLevel level, int x, int z) {
        int i = index(x, z);
        if (i < 0 || !changed.get(i) || heights[i] == EMPTY) return;
        var across = span(level, x, z, 1, 0);
        var along = span(level, x, z, 0, 1);
        if (across == null && along == null) return;
        boolean horizontal = along == null || across != null && across.target(0) <= along.target(0);
        var slot = horizontal ? across : along;
        for (int d = slot.left() + 1; d < slot.right(); d++) {
            int xx = horizontal ? x + d : x, zz = horizontal ? z : z + d;
            writeRepair(level, xx, zz, height(xx, zz), slot.target(d));
            changed.clear(index(xx, zz));
        }
    }

    // Take a fresh survey after all relief edits. Do not treat roofs of buildings
    // or tree canopies as hills. Road grades constrain the plan but stay fixed.
    void surveyBand(ServerLevel level, int chunkX, int chunkZ, BitSet candidates,
            java.util.function.ToDoubleBiFunction<Integer, Integer> distance) {
        if (distances == null) {
            distances = new double[heights.length];
            limits = new int[heights.length];
        }
        var pos = new BlockPos.MutableBlockPos();
        for (int z=chunkZ; z<chunkZ+16; z++) for (int x=chunkX; x<chunkX+16; x++) {
            int i=index(x,z);
            heights[i]=EMPTY;
            double d=distances[i]=distance.applyAsDouble(x,z);
            if (d==0 || d>VergeBand.OUTER+4) continue;
            int y=PlotVillageLandscape.ground(level,x,z);
            var top=level.m_8055_(pos.m_122178_(x,y,z));
            if (!terrain(top) && !VergeRelief.naturalFloor(
                    BuiltInRegistries.f_256975_.m_7981_(top.m_60734_()).toString())) continue;
            if (!level.m_8055_(pos.m_122178_(x,y+1,z)).m_60819_().m_76178_()) {
                // Use the waterline, not the bed of a deep pool, to grade the shore.
                int line=y+1;
                while (line<y+64 && !level.m_8055_(pos.m_122178_(x,line+1,z)).m_60819_().m_76178_()) line++;
                heights[i]=line;
                continue;
            }
            heights[i]=y;
            if (d<VergeBand.OUTER && candidates.get(x-chunkX+16*(z-chunkZ))
                    && !top.m_60713_(COBBLE) && !top.m_60713_(MOSSY_COBBLE)
                    && !top.m_60713_(Blocks.f_152481_)) {
                bandEditable.set(i);
                limits[i]=y+64;
                int highest=level.m_6924_(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,x,z)-1;
                for (int h=y+1; h<=Math.min(highest,y+65); h++) {
                    if (!dryGap(level.m_8055_(pos.m_122178_(x,h,z))) || level.m_7702_(pos)!=null) {
                        limits[i]=Math.max(y,h-2);
                        break;
                    }
                }
            }
        }
    }

    void finishBand(ServerLevel level, int chunkX, int chunkZ,
            java.util.List<net.minecraft.world.level.levelgen.structure.BoundingBox> pieces) {
        if (distances == null) return;
        if (band == null) band=VergeBand.plan(heights,width,distances,bandEditable::get,limits);
        var p=new BlockPos.MutableBlockPos();
        for (int z=chunkZ; z<chunkZ+16; z++) for (int x=chunkX; x<chunkX+16; x++) {
            int i=index(x,z);
            if (!bandEditable.get(i)) continue;
            int y=heights[i], target=band[i];
            if (target-y>64 || y-target>20) continue;
            int floor=target-(int)Math.round(VergeBand.DEPTH*VergeBand.weight(distances[i]));
            floor=Math.min(floor,Math.min(y,target-1));
            for (var piece : pieces) {
                if (PlotVillageTerrain.volumeIntersects(piece,x,z,floor,Math.max(y,target)+1))
                    floor=Math.max(floor,piece.m_162400_()+3);
            }
            if (floor>Math.min(y,target)) continue;
            // Fill subsurface air only down to the first liquid or non-geological
            // block. No replacement of ores, cave structures or block entities.
            if (target>y && clearShaft(level,x,z,y,target,p)) {
                writeRepair(level,x,z,y,target,VergeBand.fillStart(y,target));
            } else if (target<y && canRepair(level,x,z,y,target,true)) {
                writeRepair(level,x,z,y,target);
            } else if (y!=target) {
                target=y;
                floor=Math.max(floor,y-VergeBand.DEPTH);
            }
            for (int h=target-1; h>=floor; h--) {
                var b=level.m_8055_(p.m_122178_(x,h,z));
                if (!b.m_60819_().m_76178_() || b.m_60713_(COBBLE) || b.m_60713_(MOSSY_COBBLE)
                        || b.m_60713_(Blocks.f_152481_)) break;
                if (b.m_60795_()) {
                    level.m_7731_(p,(h<target-2 ? Blocks.f_50069_ : Blocks.f_50493_).m_49966_(),FLAGS);
                } else if (!terrain(b)) {
                    String id=BuiltInRegistries.f_256975_.m_7981_(b.m_60734_()).toString();
                    if (!VergeRelief.naturalFloor(id) && !VergeBand.buriedNatural(id)) break;
                    if (PlotVillageLandscape.plant(b)) level.m_7731_(p,Blocks.f_50493_.m_49966_(),FLAGS);
                }
            }
        }
    }

    private static boolean clearShaft(ServerLevel level, int x, int z, int y, int target, BlockPos.MutableBlockPos p) {
        for (int h=y+1; h<=target+1; h++) {
            if (!dryGap(level.m_8055_(p.m_122178_(x,h,z))) || level.m_7702_(p)!=null) return false;
        }
        return true;
    }

    void beginFinalCheck() {
        // A cut may have removed the only support of a previously connected fragment.
        checkedFragments.clear();
    }

    void recheckSurface(ServerLevel level, int x, int z) {
        int i = index(x, z);
        if (i < 0 || !eligible.get(i)) return;
        int y = PlotVillageLandscape.ground(level, x, z);
        if (y < minimumSurface) return;
        var pos = new BlockPos.MutableBlockPos();
        for (int h = y; h >= Math.max(minimumSurface, y - 6); h--) {
            var state = level.m_8055_(pos.m_122178_(x, h, z));
            if (state.m_60795_() || state.m_60734_() instanceof LiquidBlock) {
                removeColumnFragments(level, x, z);
                return;
            }
            if (!terrain(state)) return;
        }
    }

    // A natural bee nest left by a removed tree can pin the entire column to
    // its old height. Transfer its occupants before removing the old support.
    void lowerNest(ServerLevel level, BlockPos nest) {
        int x = nest.m_123341_(), z = nest.m_123343_(), y = nest.m_123342_();
        int i = index(x, z);
        if (i < 0 || !eligible.get(i)
                || !(level.m_7702_(nest) instanceof net.minecraft.world.level.block.entity.BeehiveBlockEntity hive))
            return;
        int target = VergeRelief.nestGround(y, PlotVillageLandscape.ground(level, x - 1, z),
                PlotVillageLandscape.ground(level, x + 1, z), PlotVillageLandscape.ground(level, x, z - 1),
                PlotVillageLandscape.ground(level, x, z + 1));
        if (target == y - 1 || !intactBank(level, x, z, y, target)) return;
        var p = new BlockPos.MutableBlockPos();
        for (int h = y - 1; h >= target - 1; h--) {
            var s = level.m_8055_(p.m_122178_(x, h, z));
            if (!terrain(s) || s.m_60713_(COBBLE) || s.m_60713_(MOSSY_COBBLE)
                    || s.m_60713_(Blocks.f_152481_) || level.m_7702_(p) != null) return;
        }
        var dst = new BlockPos(x, target + 1, z);
        var nestState = level.m_8055_(nest);
        var facing = nestState.m_61143_(net.minecraft.world.level.block.BeehiveBlock.f_49563_);
        var entrance = level.m_8055_(dst.m_121945_(facing));
        if (!entrance.m_60795_() && !PlotVillageLandscape.plant(entrance)
                && !PlotVillageLandscape.snowLayer(entrance)) return;
        var cover = level.m_8055_(nest.m_7494_());
        var old = level.m_8055_(dst);
        var occupants = hive.m_187482_();
        if (!level.m_7731_(dst, nestState, FLAGS)) return;
        if (!(level.m_7702_(dst) instanceof net.minecraft.world.level.block.entity.BeehiveBlockEntity moved)) {
            level.m_7731_(dst, old, FLAGS);
            return;
        }
        moved.m_142466_(occupants);
        moved.m_6596_();
        if (PlotVillageLandscape.snowLayer(cover))
            level.m_7731_(nest.m_7494_(), Blocks.f_50016_.m_49966_(), FLAGS);
        for (int h = y; h > target + 1; h--)
            level.m_7731_(p.m_122178_(x, h, z), Blocks.f_50016_.m_49966_(), FLAGS);
        if (PlotVillageLandscape.snowLayer(cover) && cover.m_60710_(level, dst.m_7494_()))
            level.m_7731_(dst.m_7494_(), cover, FLAGS);
        level.m_7731_(p.m_122178_(x, target, z), Blocks.f_50440_.m_49966_(), FLAGS);
    }

    // Read the finished banks. A single open side rules out a vertical shaft.
    void finishPinhole(ServerLevel level, int x, int z) {
        int i = index(x, z);
        if (i < 0 || !eligible.get(i)) return;
        int ground = PlotVillageLandscape.ground(level, x, z);
        int west = PlotVillageLandscape.ground(level, x - 1, z);
        if (west < ground + 4) return;
        int east = PlotVillageLandscape.ground(level, x + 1, z);
        int north = PlotVillageLandscape.ground(level, x, z - 1);
        int south = PlotVillageLandscape.ground(level, x, z + 1);
        int target = VergeRelief.pinhole(ground, west, east, north, south);
        if (target == ground) return;
        var pos = new BlockPos.MutableBlockPos();
        int[] banks = {west, east, north, south};
        for (int j = 0; j < SIDES.length; j++) {
            int xx = x + SIDES[j][0], zz = z + SIDES[j][1];
            if (!terrain(level.m_8055_(pos.m_122178_(xx, banks[j], zz)))) return;
            if (!level.m_8055_(pos.m_122178_(xx, banks[j] + 1, zz)).m_60819_().m_76178_()) return;
        }
        repair(level, x, z, ground, target, true);
    }

    private void repair(ServerLevel level, int x, int z, int y, int target) {
        repair(level, x, z, y, target, false);
    }

    private void repair(ServerLevel level, int x, int z, int y, int target, boolean enclosed) {
        if (canRepair(level, x, z, y, target, enclosed)) writeRepair(level, x, z, y, target);
    }

    private boolean canRepair(ServerLevel level, int x, int z, int y, int target, boolean enclosed) {
        if (target - y > 32 || y - target > 20 || PlotVillageLandscape.ground(level, x, z) != y) return false;
        var pos = new BlockPos.MutableBlockPos();
        var top = level.m_8055_(pos.m_122178_(x, y, z));
        boolean caveFloor = enclosed && target > y
                && VergeRelief.naturalFloor(BuiltInRegistries.f_256975_.m_7981_(top.m_60734_()).toString());
        if ((!caveFloor && PlotVillageLandscape.protectedColumn(level, x, z, y, true)) || top.m_60713_(Blocks.f_152481_)
                || PlotVillageLandscape.sandyGround(top)) return false;
        if (!intactBank(level, x, z, y, target)) return false;
        // Never excavate into a hollow roof or remove support under a tree or structure.
        for (int h = Math.min(y, target - 2); h <= Math.max(y, target) + 1; h++) {
            var state = level.m_8055_(pos.m_122178_(x, h, z));
            if (!state.m_60819_().m_76178_()) return false;
            if (h <= y) {
                if (!(caveFloor && h == y) && !terrain(state) || state.m_60713_(COBBLE) || state.m_60713_(MOSSY_COBBLE)
                        || state.m_60713_(Blocks.f_152481_)) return false;
            } else if (!(state.m_60795_() || PlotVillageLandscape.plant(state)
                    || PlotVillageLandscape.snowLayer(state)
                    || caveFloor && BuiltInRegistries.f_256975_.m_7981_(state.m_60734_()).toString()
                            .equals("darkerdepths:mossy_sprouts"))) return false;
        }
        if (target - y > 8 && !enclosed) {
            // A narrow skylight can have a roof, but an open cliff cannot support one.
            int banks = 0;
            for (int[] side : SIDES) {
                int bank = height(x + side[0], z + side[1]);
                if (bank == EMPTY || bank < target - 8) return false;
                if (bank >= target - 2) banks++;
            }
            if (banks < 2) return false;
        }
        return true;
    }

    private void writeRepair(ServerLevel level, int x, int z, int y, int target) {
        writeRepair(level, x, z, y, target, target-y>8 ? target-4 : y+1);
    }

    private void writeRepair(ServerLevel level, int x, int z, int y, int target, int start) {
        var pos = new BlockPos.MutableBlockPos();
        var top = level.m_8055_(pos.m_122178_(x, y, z));
        var cover = level.m_8055_(pos.m_122178_(x, y + 1, z));
        var air = Blocks.f_50016_.m_49966_();
        for (int h = y + 1; h > target; h--) level.m_7731_(pos.m_122178_(x, h, z), air, FLAGS);
        for (int h = start; h < target; h++)
            level.m_7731_(pos.m_122178_(x, h, z),
                    (h < target - 2 ? Blocks.f_50069_ : Blocks.f_50493_).m_49966_(), FLAGS);
        var surface = PlotVillageLandscape.snowpack(top) ? top : Blocks.f_50440_.m_49966_();
        level.m_7731_(pos.m_122178_(x, target, z), surface, FLAGS);
        if (PlotVillageLandscape.snowLayer(cover) && cover.m_60710_(level, pos.m_122178_(x, target + 1, z)))
            level.m_7731_(pos, cover, FLAGS);
    }

    static int shelfBase(BlockGetter level, int x, int z, int high, int target) {
        var pos = new BlockPos.MutableBlockPos();
        return VergeRelief.supportFloor(high, target, y -> {
            var b = level.m_8055_(pos.m_122178_(x, y, z));
            return terrain(b) && !b.m_60713_(COBBLE) && !b.m_60713_(MOSSY_COBBLE)
                    && !b.m_60713_(Blocks.f_152481_) && !PlotVillageLandscape.sandyGround(b);
        }, y -> shelfGap(level.m_8055_(pos.m_122178_(x, y, z))));
    }

    static boolean shelfGap(BlockState b) {
        return VergeRelief.openGap(b.m_60819_().m_76178_(), b.m_60795_(),
                PlotVillageLandscape.snowLayer(b) || PlotVillageLandscape.plant(b));
    }

    static boolean intactBank(BlockGetter level, int x, int z, int y, int target) {
        if (target >= y) return true;
        var pos = new BlockPos.MutableBlockPos();
        return VergeRelief.safeBank(y, target, h -> {
            for (var side : SIDES)
                if (!level.m_8055_(pos.m_122178_(x + side[0], h, z + side[1])).m_60819_().m_76178_())
                    return true;
            return false;
        });
    }

    private int index(int x, int z) {
        int dx = x - minX, dz = z - minZ;
        return dx >= 0 && dx < width && dz >= 0 && dz < length ? dx + width * dz : -1;
    }

    private int height(int x, int z) {
        int i = index(x, z);
        return i < 0 ? EMPTY : heights[i];
    }

    private static int interpolate(int start, int end, int step, int distance) {
        return start + (int) Math.round((end - start) * (double) step / distance);
    }

    private static boolean terrain(BlockState state) {
        return state.m_60819_().m_76178_() && (state.m_60713_(COBBLE) || state.m_60713_(MOSSY_COBBLE)
                || state.m_60713_(Blocks.f_152481_) || state.m_60713_(Blocks.f_50069_)
                || state.m_60713_(Blocks.f_50440_) || state.m_60713_(Blocks.f_50493_) || state.m_60713_(Blocks.f_50546_)
                || state.m_60713_(Blocks.f_49994_) || PlotVillageLandscape.snowpack(state)
                || state.m_204336_(BlockTags.f_13061_) || state.m_204336_(BlockTags.f_144274_)
                || state.m_204336_(PlotVillageLandscape.ORES) || PlotVillageLandscape.sandyGround(state));
    }
}
