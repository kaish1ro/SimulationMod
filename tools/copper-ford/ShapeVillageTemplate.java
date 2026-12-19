import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;

public final class ShapeVillageTemplate {
    private static final int MARGIN = 16;
    private static final int SOIL_DEPTH = 3;
    private static final int PATH_HEIGHT_OFFSET = 100;
    private static final int ROAD_LENGTH = 5;
    private static final int[][] FACES = {
            {-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}
    };
    private static final Set<String> SOIL = Set.of(
            "grass_block", "dirt", "coarse_dirt", "podzol", "stone", "deepslate",
            "andesite", "diorite", "granite", "tuff", "gravel", "sand", "red_sand",
            "sandstone", "clay", "mud", "snow_block", "bedrock");
    private static final Set<String> LOW_PLANTS = Set.of(
            "air", "cave_air", "grass", "tall_grass", "fern", "large_fern", "dandelion",
            "poppy", "azure_bluet", "cornflower", "oxeye_daisy");

    private final Map<String, Integer> states = new HashMap<>();
    private final Map<Integer, String> names = new HashMap<>();
    private final Set<Integer> waterlogged = new java.util.HashSet<>();
    private final ListTag palette;
    private final CompoundTag[][][] core;
    private final int[][] ground;
    private final int[][] mine;
    private final int[][] floors;
    private final int[][] apron;
    private final int width;
    private final int height;
    private final int length;
    private final ListTag result = new ListTag();

    private ShapeVillageTemplate(CompoundTag template) {
        ListTag size = template.m_128437_("size", 3);
        width = size.m_128763_(0);
        height = size.m_128763_(1);
        length = size.m_128763_(2);
        core = new CompoundTag[length][width][height];
        ground = new int[length][width];
        mine = new int[length][width];
        floors = new int[length][width];
        apron = new int[length + MARGIN * 2][width + MARGIN * 2];
        for (var row : apron) Arrays.fill(row, -1);
        for (var row : ground) Arrays.fill(row, -1);
        palette = template.m_128437_("palette", 10);
        for (int i = 0; i < palette.size(); i++) {
            var state = palette.m_128728_(i);
            String name = state.m_128461_("Name").replace("minecraft:", "");
            names.put(i, name);
            if (state.m_128469_("Properties").m_128461_("waterlogged").equals("true")) waterlogged.add(i);
            if (!state.m_128471_("Properties")) states.put(name, i);
        }
        for (var tag : template.m_128437_("blocks", 10)) {
            var block = (CompoundTag) tag;
            ListTag pos = block.m_128437_("pos", 3);
            int x = pos.m_128763_(0), y = pos.m_128763_(1), z = pos.m_128763_(2);
            core[z][x][y] = block;
            if (natural(name(block))) ground[z][x] = Math.max(ground[z][x], y);
        }
        shapeMine();
    }

    public static void main(String[] args) throws Exception {
        var template = NbtIo.m_128937_(Path.of(args[0]).toFile());
        var shape = new ShapeVillageTemplate(template);
        shape.copyCore();
        shape.buildVerge();
        Path output = Path.of(args[1]);
        Files.createDirectories(output.getParent());
        if (args.length > 6) {
            // The author edited the expanded structure in game, including the apron.
            // Keep the sparse air mask and the exact authored block entities.
            var edited = Path.of(args[6]);
            var captured = NbtIo.m_128937_(edited.toFile());
            if (!triple(shape.width + 2 * MARGIN, shape.height, shape.length + 2 * MARGIN)
                    .equals(captured.m_128423_("size"))) throw new IllegalArgumentException("Wrong capture size");
            shape.result.clear();
            shape.result.addAll(captured.m_128437_("blocks", 10));
            Files.copy(edited, output);
        } else {
            shape.stabilizeTerrain();
            template.m_128365_("size", triple(shape.width + 2 * MARGIN, shape.height, shape.length + 2 * MARGIN));
            template.m_128365_("blocks", shape.result);
            for (var tag : template.m_128437_("entities", 10)) {
                var entity = (CompoundTag)tag;
                var point = entity.m_128437_("pos", 6);
                var cell = entity.m_128437_("blockPos", 3);
                for (int axis : new int[]{0, 2}) {
                    point.set(axis, net.minecraft.nbt.DoubleTag.m_128500_(point.m_128772_(axis) + MARGIN));
                    cell.set(axis, IntTag.m_128679_(cell.m_128763_(axis) + MARGIN));
                }
            }
            NbtIo.m_128944_(template, output.toFile());
        }
        writeGrid(Path.of(args[2]), shape.apron);
        writeGrid(Path.of(args[3]), shape.floors);
        writeGrid(Path.of(args[4]), shape.mine);
        writeGrid(Path.of(args[5]), shape.lowestPlacedBlocks());
        System.out.println("Shaped village contains " + shape.result.size() + " blocks");
    }

    private static void writeGrid(Path path, int[][] heights) throws java.io.IOException {
        var grid = new StringBuilder();
        for (var row : heights) {
            for (int y : row) grid.append(y).append(' ');
            grid.append('\n');
        }
        Files.writeString(path, grid);
    }

    private int[][] lowestPlacedBlocks() {
        int[][] lowest = new int[length][width];
        for (var row : lowest) Arrays.fill(row, height);
        for (var tag : result) {
            var pos = ((CompoundTag) tag).m_128437_("pos", 3);
            int x = pos.m_128763_(0) - MARGIN, z = pos.m_128763_(2) - MARGIN;
            if (inside(x, 0, z)) lowest[z][x] = Math.min(lowest[z][x], pos.m_128763_(1));
        }
        return lowest;
    }

    private void copyCore() {
        boolean[][][] retained = undergroundMask();
        for (int z = 0; z < length; z++) for (int x = 0; x < width; x++) {
            int floor = skinFloor(x, z);
            floors[z][x] = floor;
            int top = mine[z][x], oldTop = ground[z][x];
            for (int y = 0; y < height; y++) {
                if (y < floor && !retained[z][x][y]) continue;
                var block = core[z][x][y];
                if (gateClearance(x, y, z)) {
                    put(x, y, z, "air");
                } else if (z == length - 1 && (Math.abs(x - 44) <= 1 && y == 40
                        || Math.abs(x - 83) <= 1 && y == 35)) {
                    put(x, y, z, "dirt_path");
                } else if (boundary(x, y, z) && wet(block)) {
                    if (waterlogged.contains(block.m_128451_("state"))) {
                        block.m_128405_("state", dryState(block.m_128451_("state")));
                        copy(block, x, y, z);
                    } else {
                        put(x, y, z, y > oldTop - 2 ? "clay" : "stone");
                    }
                } else if (top != oldTop && y >= Math.min(oldTop, top) && y <= Math.max(oldTop, top) + 1
                        && (natural(name(block)) || LOW_PLANTS.contains(name(block)))) {
                    if (y < top) put(x, y, z, "dirt");
                    else if (y == top) put(x, y, z, hillsideSurface(x, z));
                    else if (y == top + 1 && hillsideSurface(x, z).equals("grass_block")
                            && Math.floorMod(x * 29 + z * 37 + x * z * 7, 23) < 3) put(x, y, z, "fern");
                    else put(x, y, z, "air");
                } else {
                    copy(block, x, y, z);
                }
            }
        }
    }

    private void copy(CompoundTag block, int x, int y, int z) {
        block.m_128365_("pos", triple(x + MARGIN, y, z + MARGIN));
        result.add(block);
    }

    private int skinFloor(int x, int z) {
        return Math.max(0, Math.min(ground[z][x], mine[z][x]) - SOIL_DEPTH);
    }

    private boolean[][][] undergroundMask() {
        boolean[][][] keep = new boolean[length][width][height];
        boolean[][][] visited = new boolean[length][width][height];
        var tunnel = new ArrayDeque<Integer>();
        for (int z = 0; z < length; z++) for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                var block = core[z][x][y];
                String name = name(block);
                boolean reservoir = wet(block);
                if (!reservoir && (y > ground[z][x] || natural(name) || air(name))) continue;
                retainRock(keep, x, y, z, reservoir ? 1 : 2);
                for (int[] face : FACES) visitTunnel(tunnel, visited, x + face[0], y + face[1], z + face[2]);
                keep[z][x][y] = true;
            }
        }
        while (!tunnel.isEmpty()) {
            int p = tunnel.removeFirst();
            int x = p % width, y = p / width % height, z = p / width / height;
            keep[z][x][y] = true;
            retainRock(keep, x, y, z, 1);
            for (int[] face : FACES) visitTunnel(tunnel, visited, x + face[0], y + face[1], z + face[2]);
        }
        return keep;
    }

    private void visitTunnel(ArrayDeque<Integer> queue, boolean[][][] visited, int x, int y, int z) {
        if (!inside(x, y, z) || y >= ground[z][x] - 1 || visited[z][x][y] || !air(name(core[z][x][y]))) return;
        visited[z][x][y] = true;
        queue.addLast(x + width * (y + height * z));
    }

    private void retainRock(boolean[][][] keep, int x, int y, int z, int radius) {
        for (int dz = -radius; dz <= radius; dz++) for (int dx = -radius; dx <= radius; dx++) {
            int remaining = radius - Math.abs(dx) - Math.abs(dz);
            for (int dy = -remaining; dy <= remaining; dy++) {
                int xx = x + dx, yy = y + dy, zz = z + dz;
                if (inside(xx, yy, zz) && !air(name(core[zz][xx][yy]))) keep[zz][xx][yy] = true;
            }
        }
    }

    private void shapeMine() {
        for (int z = 0; z < length; z++) System.arraycopy(ground[z], 0, mine[z], 0, width);
        int[][] proposed = new int[length][width];
        for (int z = 0; z < length; z++) {
            for (int x = 0; x < width; x++) proposed[z][x] = flankHeight(x, z);
        }
        clearConflictingMineTrees(proposed);
        for (int z = 32; z < 125; z++) for (int x = 0; x < 23; x++) {
            int top = ground[z][x];
            int target = proposed[z][x];
            // Pull the surface back to the original contour as it approaches masonry, a tree or a reservoir.
            int direction = Integer.compare(top, target);
            while (target != top && !canShapeMine(x, z, top, target)) target += direction;
            mine[z][x] = target;
        }
        // Spread local transitions without resetting either flank to the old hillside.
        for (int pass = 0; pass < 3; pass++) for (int z = 33; z < 124; z++) for (int x = 0; x < 23; x++) {
            int here = mine[z][x], total = mine[z-1][x] + mine[z+1][x] + mine[z][x+1] + mine[z][Math.max(0,x-1)];
            int rounded = (int) Math.round((total + 4 * here) / 8.0);
            if (proposed[z][x] != ground[z][x] && canShapeMine(x, z, ground[z][x], rounded)) mine[z][x] = rounded;
        }
    }

    private int flankHeight(int x, int z) {
        int top = ground[z][x];
        if (x >= 23 || z < 32 || z >= 125) return top;
        // Different profiles on either side leave the entrance in a shallow saddle.
        double north = smooth((z - 32) / 13.0) * (1 - smooth((z - 55) / 14.0));
        double south = smooth((z - 82) / 11.0) * (1 - smooth((z - 116) / 9.0));
        double bank = clamp(x / 23.0);
        double outer = 34.0 + 1.6 * Math.sin((z - 40) * .10) + .75 * Math.cos(z * .24);
        double inner = (ground[z - 2][23] + ground[z][23] * 2 + ground[z + 2][23]) / 4.0;
        double ribs = north * (4.4 * lobe(x, z, 10, 48, 7, 13) + 2.5 * lobe(x, z, 16, 59, 6, 8))
                + south * (5.9 * lobe(x, z, 10, 96, 7, 14) + 3.2 * lobe(x, z, 18, 110, 6, 10));
        double gully = 2.7 * lobe(x, z, 5, 105, 5, 10) + 1.5 * lobe(x, z, 4, 55, 4, 9);
        double relief = outer + (inner - outer) * Math.pow(bank, .82) + ribs - gully
                + .95 * Math.sin(.40 * x + .21 * z) + .40 * Math.sin(.73 * x - .61 * z);
        double strength = Math.max(north, south) * (1 - smooth((x - 18) / 5.0));
        return (int) Math.round(top + (relief - top) * strength);
    }

    private static double lobe(int x, int z, double centerX, double centerZ, double width, double length) {
        return Math.exp(-Math.pow((x - centerX) / width, 2) - Math.pow((z - centerZ) / length, 2));
    }

    private static double smooth(double value) {
        double t = clamp(value);
        return t * t * (3 - 2 * t);
    }

    private record Point(int x, int y, int z) {
        Point offset(int dx, int dy, int dz) {
            return new Point(x + dx, y + dy, z + dz);
        }
    }

    private void clearConflictingMineTrees(int[][] proposed) {
        for (int z = 36; z < 123; z++) for (int x = 0; x < 23; x++) {
            // The structures in the saddle include exposed timber, outside the two new slopes.
            if (z >= 64 && z <= 86) continue;
            int y = ground[z][x] + 1;
            String species = name(core[z][x][y]);
            if (!species.endsWith("_log") || species.startsWith("stripped_")) continue;
            var root = new Point(x, y, z);
            Set<Point> logs = connectedLogs(root, species);
            Set<Point> crown = growCrown(logs, 6);
            if (crown.isEmpty() || !(logs.stream().anyMatch(p -> treeIntersects(p, proposed))
                    || crown.stream().anyMatch(p -> treeIntersects(p, proposed)))) continue;
            var otherTrunks = new HashSet<Point>();
            for (var p : crown) for (int[] face : FACES) {
                var q = p.offset(face[0], face[1], face[2]);
                if (!logs.contains(q) && treeName(q).endsWith("_log")) otherTrunks.add(q);
            }
            crown.removeAll(growCrown(otherTrunks, 6));
            logs.addAll(crown);
            for (var p : logs) core[p.z][p.x][p.y].m_128405_("state", state("air"));
        }
    }

    private Set<Point> connectedLogs(Point root, String species) {
        var logs = new HashSet<Point>();
        var queue = new ArrayDeque<Point>();
        logs.add(root);
        queue.add(root);
        while (!queue.isEmpty()) {
            var p = queue.removeFirst();
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) {
                var q = p.offset(dx, dy, dz);
                if (Math.abs(q.x - root.x) <= 5 && Math.abs(q.z - root.z) <= 5 && q.y >= root.y
                        && treeName(q).equals(species) && logs.add(q)) queue.addLast(q);
            }
        }
        return logs;
    }

    private Set<Point> growCrown(Set<Point> trunks, int limit) {
        var leaves = new HashSet<Point>();
        Set<Point> frontier = trunks;
        for (int step = 0; step < limit && !frontier.isEmpty(); step++) {
            var next = new HashSet<Point>();
            for (var p : frontier) for (int[] face : FACES) {
                var q = p.offset(face[0], face[1], face[2]);
                if (treeName(q).endsWith("_leaves") && leaves.add(q)) next.add(q);
            }
            frontier = next;
        }
        return leaves;
    }

    private String treeName(Point p) {
        return inside(p.x, p.y, p.z) ? name(core[p.z][p.x][p.y]) : "";
    }

    private boolean treeIntersects(Point p, int[][] proposed) {
        return proposed[p.z][p.x] > ground[p.z][p.x] && p.y <= proposed[p.z][p.x] + 1;
    }

    private boolean canShapeMine(int x, int z, int top, int target) {
        for (int y = Math.min(top, target) - 1; y <= Math.max(top, target) + 1; y++) {
            var block = core[z][x][y];
            String name = name(block);
            if (wet(block) || (!natural(name) && !LOW_PLANTS.contains(name)) || block.m_128471_("nbt")) return false;
        }
        if (target <= top) return true;
        for (int zz = z - 1; zz <= z + 1; zz++) for (int xx = Math.max(0, x - 1); xx <= x + 1; xx++) {
            for (int y = top + 1; y <= target + 2; y++) {
                String name = name(core[zz][xx][y]);
                if (name.endsWith("_log") || name.endsWith("_wood") || name.endsWith("_leaves")) return false;
            }
        }
        return true;
    }

    private String hillsideSurface(int x, int z) {
        int rise = mine[z][x] - mine[z][Math.max(0, x - 1)];
        double vein = Math.sin(x * .49 + z * .33) + Math.cos(x * .28 - z * .59);
        return Math.abs(rise) >= 2 && vein > .65 ? "andesite" : vein > 1.5 ? "coarse_dirt" : "grass_block";
    }

    private boolean boundary(int x, int y, int z) {
        return x == 0 || x == width - 1 || y == 0 || z == 0 || z == length - 1;
    }

    private boolean inside(int x, int y, int z) {
        return x >= 0 && x < width && y >= 0 && y < height && z >= 0 && z < length;
    }

    private boolean wet(CompoundTag block) {
        String name = name(block);
        return name.equals("water") || name.equals("bubble_column") || name.endsWith("seagrass")
                || name.equals("kelp") || name.equals("kelp_plant") || waterlogged.contains(block.m_128451_("state"));
    }

    private static boolean air(String name) {
        return name.equals("air") || name.equals("cave_air");
    }

    private int dryState(int index) {
        var dry = palette.m_128728_(index).m_6426_();
        dry.m_128469_("Properties").m_128359_("waterlogged", "false");
        int found = palette.indexOf(dry);
        if (found >= 0) return found;
        int dryIndex = palette.size();
        palette.add(dry);
        names.put(dryIndex, names.get(index));
        return dryIndex;
    }

    private boolean gateClearance(int x, int y, int z) {
        if (z != length - 1) return false;
        return Math.abs(x - 44) <= 1 && y > 40 && y <= 46
                || Math.abs(x - 83) <= 1 && y > 35 && y <= 41;
    }

    private void buildVerge() {
        for (int z = -MARGIN; z < length + MARGIN; z++) for (int x = -MARGIN; x < width + MARGIN; x++) {
            if (x >= 0 && x < width && z >= 0 && z < length) continue;
            int nearX = Math.max(0, Math.min(width - 1, x));
            int nearZ = Math.max(0, Math.min(length - 1, z));
            double distance = Math.hypot(x - nearX, z - nearZ);
            double vergeWidth = 7.5 + 2.0 * Math.cos(x * .19 + z * .091) + 1.6 * Math.sin(z * .17 - x * .25);
            if (x < 0 && z >= 38 && z <= 124) vergeWidth += 3 * Math.sin(Math.PI * (z - 38) / 86);
            int step = z - length + 1;
            int roadDistance = step >= 1 && step <= ROAD_LENGTH + 1 ? distanceToRoad(x, step) : MARGIN;
            int halfWidth = step >= ROAD_LENGTH ? 0 : 1;
            int shoulderWidth = halfWidth + 1;
            boolean road = step <= ROAD_LENGTH && roadDistance <= halfWidth;
            if (roadDistance > shoulderWidth && distance > vergeWidth) continue;
            int edge = mine[nearZ][nearX];
            double fade = clamp((distance - 1) / 13);
            double variation = .8 * Math.sin(.37 * x + .21 * z) + .55 * Math.cos(.27 * z - .19 * x);
            double naturalHeight = edge + (34 - edge) * fade + fade * variation;
            double shoulder = 1 - clamp((roadDistance - shoulderWidth) / 4.0);
            int top = (int) Math.round(naturalHeight + (roadHeight(x, step) - naturalHeight) * shoulder);
            apron[z + MARGIN][x + MARGIN] = road ? top + PATH_HEIGHT_OFFSET : top;
            put(x, top - 2, z, "stone");
            put(x, top - 1, z, "dirt");
            int texture = Math.floorMod(x * 151 + z * 269 + x * z * 13, 61);
            String cover = road ? "dirt_path"
                    : texture < 3 ? "coarse_dirt" : "grass_block";
            put(x, top, z, cover);
            if (!road && texture >= 4 && texture <= 6) put(x, top + 1, z, "grass");
        }
    }

    private static int distanceToRoad(int x, int step) {
        return Math.min(Math.abs(x - westRoad(step)), Math.abs(x - eastRoad(step)));
    }

    private static int roadHeight(int x, int step) {
        if (Math.abs(x - westRoad(step)) < Math.abs(x - eastRoad(step))) return 40 - Math.min(5, (step - 1) / 3);
        return 35 - Math.min(2, (step - 1) / 6);
    }

    private static int westRoad(int step) {
        return 44 - (int) Math.round(3 * Math.sin(step * .12));
    }

    private static int eastRoad(int step) {
        return 83 + (int) Math.round(3 * Math.sin(step * .11));
    }

    private void stabilizeTerrain() {
        int expandedWidth = width + MARGIN * 2, expandedLength = length + MARGIN * 2;
        var blocks = new CompoundTag[expandedLength][expandedWidth][height];
        for (var tag : result) {
            var block = (CompoundTag) tag;
            var pos = block.m_128437_("pos", 3);
            blocks[pos.m_128763_(2)][pos.m_128763_(0)][pos.m_128763_(1)] = block;
        }
        int sealed = 0, anchored = 0;
        for (int z = 0; z < expandedLength; z++) for (int x = 0; x < expandedWidth; x++) {
            for (int y = 0; y < height; y++) {
                var block = blocks[z][x][y];
                if (block == null || !wet(block)) continue;
                for (int[] face : FACES) {
                    if (face[1] > 0) continue;
                    int xx = x + face[0], yy = y + face[1], zz = z + face[2];
                    var side = blocks[zz][xx][yy];
                    if (side != null && !LOW_PLANTS.contains(name(side))) continue;
                    if (side == null) {
                        side = blockAt(xx, yy, zz, "clay");
                        blocks[zz][xx][yy] = side;
                        result.add(side);
                    } else {
                        side.m_128405_("state", state("clay"));
                    }
                    sealed++;
                }
            }
        }
        for (int z = 0; z < expandedLength; z++) for (int x = 0; x < expandedWidth; x++) {
            // Walk up the column so a sandstone or andesite base supports the original upper layers.
            for (int y = 0; y < height; y++) {
                var block = blocks[z][x][y];
                String material = name(block);
                if (!material.equals("sand") && !material.equals("red_sand") && !material.equals("gravel")) continue;
                var below = y > 0 ? blocks[z][x][y - 1] : null;
                if (below != null && !LOW_PLANTS.contains(name(below)) && !wet(below)) continue;
                String base = material.equals("gravel") ? "andesite" : material.equals("red_sand") ? "red_sandstone" : "sandstone";
                block.m_128405_("state", state(base));
                anchored++;
            }
        }
        System.out.println("Sealed " + sealed + " openings beside water and anchored " + anchored + " loose sediment bases");
    }

    private String name(CompoundTag block) {
        return block == null ? "air" : names.get(block.m_128451_("state"));
    }

    private static boolean natural(String name) {
        return SOIL.contains(name) || name.endsWith("_ore");
    }

    private void put(int x, int y, int z, String name) {
        result.add(blockAt(x + MARGIN, y, z + MARGIN, name));
    }

    private int state(String name) {
        return states.computeIfAbsent(name, key -> {
            var entry = new CompoundTag();
            entry.m_128359_("Name", "minecraft:" + key);
            int index = palette.size();
            palette.add(entry);
            names.put(index, key);
            return index;
        });
    }

    private CompoundTag blockAt(int x, int y, int z, String name) {
        var block = new CompoundTag();
        block.m_128365_("pos", triple(x, y, z));
        block.m_128405_("state", state(name));
        return block;
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private static ListTag triple(int x, int y, int z) {
        var values = new ListTag();
        values.add(IntTag.m_128679_(x));
        values.add(IntTag.m_128679_(y));
        values.add(IntTag.m_128679_(z));
        return values;
    }
}
