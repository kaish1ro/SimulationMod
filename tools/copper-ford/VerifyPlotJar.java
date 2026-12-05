import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarFile;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class VerifyPlotJar {
    public static void main(String[] args) throws Exception {
        String pkg = "com/eternity/simulation/village/";
        try (JarFile jar = new JarFile(args[0])) {
            byte[] original = Files.readAllBytes(Path.of(args[1]));
            for (String id : List.of("plot_village_original", "plot_village_legacy")) {
                try (var input = jar.getInputStream(jar.getJarEntry("data/simulation/structures/" + id + ".nbt"))) {
                    if (!MessageDigest.isEqual(input.readAllBytes(), original)) {
                        throw new IllegalStateException(id + " differs from the supplied NBT");
                    }
                }
            }
            verifyTiles(jar, NbtIo.m_128937_(Path.of(args[1]).toFile()), "plot_village_tiles");
            try (var input = jar.getInputStream(jar.getJarEntry("data/simulation/structures/plot_village.nbt"))) {
                verifyTiles(jar, NbtIo.m_128939_(input), "plot_village_extended_tiles");
            }
            for (String name : List.of("PlotVillageManager", "PlotVillageTerrain", "PlotVillageLandscape", "PlotVillageSite",
                    "PlotVillageCleanup", "PlotVillageTerrain$TerrainPass",
                    "PlotVillageTerrain$PlaceApronColumns", "PlotVillageTerrain$SiteWork",
                    "PlotVillageTerrain$ChunkArea", "PlotVillageTerrain$ColumnProtection")) {
                ClassNode type = new ClassNode();
                try (var input = jar.getInputStream(jar.getJarEntry(pkg + name + ".class"))) {
                    new ClassReader(input).accept(type, 0);
                }
                for (var method : type.methods) {
                    new Analyzer<>(new BasicVerifier()).analyze(type.name, method);
                }
            }
        }

        Class<?> terrain = Class.forName("com.eternity.simulation.village.PlotVillageTerrain");
        Class<?> site = Class.forName("com.eternity.simulation.village.PlotVillageSite");
        Class<?> manager = Class.forName("com.eternity.simulation.village.PlotVillageManager", false, terrain.getClassLoader());
        var tick = manager.getDeclaredMethod("tick", Class.forName("net.minecraftforge.event.TickEvent$ServerTickEvent"));
        if (java.util.Arrays.stream(tick.getDeclaredAnnotations()).noneMatch(annotation ->
                annotation.annotationType().getName().equals("net.minecraftforge.eventbus.api.SubscribeEvent"))) {
            throw new IllegalStateException("Player tick is missing the Forge event subscription");
        }
        if (java.util.Arrays.stream(manager.getDeclaredMethods()).anyMatch(method -> method.getName().equals("generateVillageAtStartup"))) {
            throw new IllegalStateException("The startup placement hook is still installed");
        }
        var slopeReach = terrain.getDeclaredMethod("compactReach", int.class, int.class, boolean.class);
        slopeReach.setAccessible(true);
        for (int z = -64; z <= 183; z++) {
            for (int x = -64; x <= 163; x++) {
                double side = (double) slopeReach.invoke(null, x, z, false);
                double mine = (double) slopeReach.invoke(null, x, z, true);
                if (side < 19.999 || mine > 29.001 || Math.abs(mine - side - 3.0) > 0.00001) {
                    throw new IllegalStateException("Landscape reaches outside the checked area");
                }
            }
        }
        var fit = site.getDeclaredMethod("fittedHeight", int[].class, int.class, int.class, int.class, int.class);
        fit.setAccessible(true);
        if ((int) fit.invoke(null, new int[]{62, 59, 58, 60, 61, 63, 60, 60}, 0, -64, 246, 95) != 60
                || (int) fit.invoke(null, new int[]{62, 59, 58, 60, 61, 80, 60, 60}, 0, -64, 246, 95) != Integer.MIN_VALUE
                || (int) fit.invoke(null, new int[]{62, 59, 58, 60, 61, 88, 60, 60}, 2, -64, 246, 95) != Integer.MIN_VALUE) {
            throw new IllegalStateException("Unexpected edge fit for flat terrain or a cliff");
        }
        var palette = site.getDeclaredMethod("allowsPalette", String.class, int.class, int.class, int[][].class);
        palette.setAccessible(true);
        int[][] reference = {{0x91bd59, 0x77ab2f}, {0x79c05a, 0x59ae30}};
        if (!(boolean) palette.invoke(null, "forest", 0x79c05a, 0x59ae30, reference)
                || !(boolean) palette.invoke(null, "plains", 0x91bd59, 0x77ab2f, reference)
                || (boolean) palette.invoke(null, "lush_desert", 0x79c05a, 0x59ae30, reference)
                || (boolean) palette.invoke(null, "wasteland", 0x79c05a, 0x59ae30, reference)
                || (boolean) palette.invoke(null, "dryland", 0x79c05a, 0x59ae30, reference)
                || !(boolean) palette.invoke(null, "biomesoplenty:scrubland", 0xACBB50, 0x98A924, reference)
                || !(boolean) palette.invoke(null, "biomesoplenty:shrubland", 0xA3B76F, 0x8BA44A, reference)
                || !(boolean) palette.invoke(null, "biomesoplenty:forested_field", 0x63B26D, 0x63B26D, reference)
                || (boolean) palette.invoke(null, "othermod:scrubland", 0xACBB50, 0x98A924, reference)
                || (boolean) palette.invoke(null, "biomesoplenty:wasteland_steppe", 0xC9B986, 0xC7C38F, reference)
                || (boolean) palette.invoke(null, "custom_biome", 0xd6b86a, 0xbd9a54, reference)) {
            throw new IllegalStateException("Incompatible biome-color filter");
        }
        var joinLimit = site.getDeclaredMethod("joinLimit", int.class);
        joinLimit.setAccessible(true);
        if ((int) joinLimit.invoke(null, 0) != 7 || (int) joinLimit.invoke(null, 2) != 11)
            throw new IllegalStateException("Fallback must keep a bounded terrain join");
        var blend = terrain.getDeclaredMethod("blendedHeight", int.class, int.class, double.class, double.class);
        blend.setAccessible(true);
        if ((int) blend.invoke(null, 65, 75, 1.0, 0.0) != 75
                || (int) blend.invoke(null, 65, 75, 0.5, 0.0) != 70
                || (int) blend.invoke(null, 65, 75, 0.0, 0.0) != 65) {
            throw new IllegalStateException("Terrain must fade back to the original height");
        }
        var verge = terrain.getDeclaredMethod("vergeHeight", int.class, int.class, double.class, double.class, boolean.class);
        verge.setAccessible(true);
        if ((int) verge.invoke(null, 62, 76, 1.0, 26.0, false) != 76
                || (int) verge.invoke(null, 62, 76, 26.0, 26.0, false) != 62
                || (int) verge.invoke(null, 62, 76, 25.0, 26.0, true) != 76) {
            throw new IllegalStateException("Verge must follow the terrain while gate paths retain their level");
        }
        var transition = terrain.getDeclaredMethod("transitionReach", int.class, int.class, boolean.class, boolean.class);
        transition.setAccessible(true);
        double reach = (double) transition.invoke(null, 1168, 1628, true, true);
        if (reach < 39 || reach > 45
                || (int) verge.invoke(null, 60, 84, 1.0, reach, false) != 84
                || (int) verge.invoke(null, 60, 84, reach, reach, false) != 60) {
            throw new IllegalStateException("Adaptive grading must merge into the native slope after a 24-block change");
        }
        int previous = 84;
        for (int distance = 2; distance < reach; distance++) {
            int current = (int) verge.invoke(null, 60, 84, (double) distance, reach, false);
            if (previous - current > 1 || current > previous)
                throw new IllegalStateException("A flat test hillside gained an abrupt ledge");
            previous = current;
        }
        var box = net.minecraft.world.level.levelgen.structure.BoundingBox.class;
        var conflict = terrain.getDeclaredMethod("pieceProtection", box, box, box);
        conflict.setAccessible(true);
        var core = new net.minecraft.world.level.levelgen.structure.BoundingBox(0, 40, 0, 106, 114, 127);
        var patch = new net.minecraft.world.level.levelgen.structure.BoundingBox(96, 40, 96, 111, 114, 111);
        var outside = new net.minecraft.world.level.levelgen.structure.BoundingBox(108, 70, 97, 110, 125, 108);
        var inside = new net.minecraft.world.level.levelgen.structure.BoundingBox(102, 70, 97, 110, 125, 108);
        var below = new net.minecraft.world.level.levelgen.structure.BoundingBox(102, 20, 97, 110, 35, 108);
        if ((int) conflict.invoke(null, outside, patch, core) != 1
                || (int) conflict.invoke(null, inside, patch, core) != 2
                || (int) conflict.invoke(null, below, patch, core) != 0) {
            throw new IllegalStateException("Structure protection must distinguish the footprint and verge");
        }
        var volume = terrain.getDeclaredMethod("volumeIntersects", box, int.class, int.class, int.class, int.class);
        volume.setAccessible(true);
        var dungeon = new net.minecraft.world.level.levelgen.structure.BoundingBox(1164, 45, 1627, 1172, 51, 1637);
        if ((boolean) volume.invoke(null, dungeon, 1168, 1628, 75, 90)
                || !(boolean) volume.invoke(null, dungeon, 1168, 1628, 52, 80)
                || (boolean) volume.invoke(null, dungeon, 1168, 1616, 40, 80)
                || (boolean) volume.invoke(null, dungeon, 1159, 1628, 40, 80)) {
            throw new IllegalStateException("Verge must protect the dungeon only where the edits reach it");
        }
        Field sites = terrain.getDeclaredField("SITES");
        sites.setAccessible(true);
        List<?> offsets = (List<?>) sites.get(null);
        var seen = new HashSet<String>();
        for (var offset : offsets) {
            int[] xy = (int[]) offset;
            int distance = xy[0] * xy[0] + xy[1] * xy[1];
            if (distance < 1500 * 1500 || distance > 2000 * 2000 || !seen.add(xy[0] + "," + xy[1])) {
                throw new IllegalStateException("Invalid village search offset");
            }
        }
        Field fartherSites = terrain.getDeclaredField("FAR_SITES");
        fartherSites.setAccessible(true);
        List<?> farther = (List<?>) fartherSites.get(null);
        for (var offset : farther) {
            int[] xy = (int[]) offset;
            int distance = xy[0] * xy[0] + xy[1] * xy[1];
            if (distance <= 2000 * 2000 || distance > 2800 * 2800 || !seen.add(xy[0] + "," + xy[1])) {
                throw new IllegalStateException("Invalid expanded search offset");
            }
        }
        Field orderField = terrain.getDeclaredField("EXPANDED_SEARCH");
        orderField.setAccessible(true);
        List<?> order = (List<?>) orderField.get(null);
        Class<?> point = order.get(0).getClass();
        var isFarther = point.getDeclaredMethod("farther");
        var offsetIndex = point.getDeclaredMethod("index");
        isFarther.setAccessible(true);
        offsetIndex.setAccessible(true);
        var nearbyIndexes = new HashSet<Integer>();
        var fartherIndexes = new HashSet<Integer>();
        for (int i = 0; i < order.size(); i++) {
            boolean outer = (boolean) isFarther.invoke(order.get(i));
            int offset = (int) offsetIndex.invoke(order.get(i));
            if (i < 96 && outer || i >= 96 && i < 144 && !outer
                    || !(outer ? fartherIndexes : nearbyIndexes).add(offset)) {
                throw new IllegalStateException("Unexpected search order or duplicate search point");
            }
        }
        if (nearbyIndexes.size() != offsets.size() || fartherIndexes.size() != farther.size()) {
            throw new IllegalStateException("Search must cover both rings");
        }
        Class<?> dataClass = Class.forName("com.eternity.simulation.village.PlotVillageData");
        var prepare = terrain.getDeclaredMethod("prepare", dataClass);
        var locate = terrain.getDeclaredMethod("locatable", dataClass);
        prepare.setAccessible(true);
        locate.setAccessible(true);
        Object state = dataClass.getConstructor().newInstance();
        prepare.invoke(null, state);
        if (dataClass.getField("searchVersion").getInt(state) != 21 || (boolean) locate.invoke(null, state)) {
            throw new IllegalStateException("Fresh village state is incorrect");
        }
        var status = terrain.getDeclaredMethod("status", dataClass);
        status.setAccessible(true);
        Object exhausted = dataClass.getConstructor().newInstance();
        dataClass.getField("searchVersion").setInt(exhausted, 14);
        dataClass.getField("searched").setInt(exhausted, 9216);
        if (!((String) status.invoke(null, exhausted)).contains("1500–2800")) {
            throw new IllegalStateException("Wrong exhausted search radius");
        }
        prepare.invoke(null, exhausted);
        if (dataClass.getField("searched").getInt(exhausted) != 0
                || !((String) status.invoke(null, exhausted)).contains("Этап 1.")) {
            throw new IllegalStateException("Old exhausted searches must restart");
        }
        dataClass.getField("searchVersion").setInt(exhausted, 15);
        dataClass.getField("searched").setInt(exhausted, 9216);
        dataClass.getField("suitable").setInt(exhausted, 17);
        prepare.invoke(null, exhausted);
        if (dataClass.getField("searched").getInt(exhausted) != 24
                || dataClass.getField("suitable").getInt(exhausted) != 17
                || !((String) status.invoke(null, exhausted)).contains("Этап 4.")) {
            throw new IllegalStateException("The old shortlist must continue from its first unused round");
        }
        var canSearch = terrain.getDeclaredMethod("canSearch", dataClass);
        canSearch.setAccessible(true);
        dataClass.getField("searched").setInt(exhausted, 9216);
        if (!(boolean) canSearch.invoke(null, exhausted)) {
            throw new IllegalStateException("The old cutoff must not stop new searches");
        }
        dataClass.getField("ready").setBoolean(exhausted, true);
        dataClass.getField("searchVersion").setInt(exhausted, 15);
        prepare.invoke(null, exhausted);
        if (dataClass.getField("searchVersion").getInt(exhausted) != 15) {
            throw new IllegalStateException("An already built village cannot be moved");
        }
        dataClass.getField("searchVersion").setInt(state, 16);
        dataClass.getField("searched").setInt(state, 35);
        dataClass.getField("suitable").setInt(state, 27);
        prepare.invoke(null, state);
        if (dataClass.getField("searchVersion").getInt(state) != 21
                || dataClass.getField("searched").getInt(state) != 35
                || dataClass.getField("suitable").getInt(state) != 27) {
            throw new IllegalStateException("Updating terrain must keep the active shortlist position");
        }
        var adapted = terrain.getDeclaredMethod("adapted", dataClass);
        adapted.setAccessible(true);
        if (!(boolean) adapted.invoke(null, state)) throw new IllegalStateException("Adaptive search must grade the first site");
        dataClass.getField("searchVersion").setInt(state, 14);
        dataClass.getField("searched").setInt(state, 48);
        if ((boolean) adapted.invoke(null, state)) throw new IllegalStateException("Natural site was marked for terrain conversion");
        dataClass.getField("searched").setInt(state, 49);
        if (!(boolean) adapted.invoke(null, state)) throw new IllegalStateException("No fallback after natural candidates");
        dataClass.getField("searchVersion").setInt(state, 15);
        var adaptedHeight = site.getDeclaredMethod("adaptedHeight", int[].class, int.class, int.class, int.class, int.class);
        adaptedHeight.setAccessible(true);
        if ((int) adaptedHeight.invoke(null, new int[]{28, 27, 29, 28}, 400, 63, -64, 246) != 33
                || (int) adaptedHeight.invoke(null, new int[]{67, 100, 120, 80}, 0, 63, -64, 246) != 90
                || (int) adaptedHeight.invoke(null, new int[]{1, 2}, 0, 63, 64, 20) != Integer.MIN_VALUE) {
            throw new IllegalStateException("Bad fallback foundation height");
        }
        net.minecraft.SharedConstants.m_183705_(net.minecraft.DetectedVersion.m_195834_());
        net.minecraft.server.Bootstrap.m_135870_();
        verifySnowAndSlopes(terrain);
        verifyCleanupPlanning();
        verifyVegetation();
        verifyApronGrass(terrain);
        verifyTerrainSeam(terrain);
        var ground = Class.forName("com.eternity.simulation.village.PlotVillageLandscape").getDeclaredMethod(
                "isGround", net.minecraft.world.level.block.state.BlockState.class);
        ground.setAccessible(true);
        for (var block : java.util.List.of(net.minecraft.world.level.block.Blocks.f_50440_,
                net.minecraft.world.level.block.Blocks.f_50493_, net.minecraft.world.level.block.Blocks.f_50069_)) {
            if (!(boolean) ground.invoke(null, block.m_49966_())) throw new IllegalStateException("Skipped solid ground");
        }
        if ((boolean) ground.invoke(null, net.minecraft.world.level.block.Blocks.f_50016_.m_49966_()))
            throw new IllegalStateException("Counted air as ground");
        var emptyFluid = net.minecraft.world.level.block.Blocks.f_50016_.m_49966_().m_60819_();
        if (!emptyFluid.m_76178_() || emptyFluid.m_76170_()) {
            throw new IllegalStateException("Fluid emptiness and a source are distinct");
        }
        Object existing = dataClass.getConstructor().newInstance();
        var position = Class.forName("net.minecraft.core.BlockPos").getConstructor(int.class, int.class, int.class)
                .newInstance(1, 2, 3);
        dataClass.getField("origin").set(state, new net.minecraft.core.BlockPos(1152, 42, 1488));
        if (!((String) status.invoke(null, state)).contains("0/90"))
            throw new IllegalStateException("Site validation must use only the footprint and near verge");
        dataClass.getField("checkedChunks").setInt(state, 90);
        if (!((String) status.invoke(null, state)).contains("0/182"))
            throw new IllegalStateException("Terrain work area must be limited to the blending radius");
        dataClass.getField("checkedChunks").setInt(state, 272);
        dataClass.getField("placedChunks").setInt(state, 182);
        if (!((String) status.invoke(null, state)).contains("очистка растительности"))
            throw new IllegalStateException("The finished terrain must be cleaned before the village becomes ready");
        dataClass.getField("origin").set(existing, position);
        dataClass.getField("placedChunks").setInt(existing, 1);
        prepare.invoke(null, existing);
        if (dataClass.getField("origin").get(existing) != position || !(boolean) locate.invoke(null, existing)) {
            throw new IllegalStateException("Existing village state was replaced");
        }
        System.out.println("Validated tick hook, biome and edge checks, saved state and " + offsets.size() + " candidate centers");
    }

    private static void verifyVegetation() throws Exception {
        var type = Class.forName("com.eternity.simulation.village.PlotVillageLandscape");
        var unsupported = type.getDeclaredMethod("unsupportedVegetation",
                LevelReader.class, BlockPos.class, BlockState.class, Set.class, boolean.class);
        unsupported.setAccessible(true);
        var leaves = Blocks.f_50050_.m_49966_();
        var moss = Blocks.f_152543_.m_49966_();
        var stone = Blocks.f_50069_.m_49966_();
        var air = Blocks.f_50016_.m_49966_();
        var floating = new BlockPos(2, 80, 5);
        var carpet = new BlockPos(7, 81, 5);
        var rootedCrown = new BlockPos(15, 80, 5);
        var chunkEdge = new BlockPos(31, 80, 5);
        var blocks = new HashMap<BlockPos, BlockState>();
        blocks.put(floating, leaves);
        blocks.put(floating.m_7918_(1, 0, 0), leaves);
        blocks.put(carpet, moss);
        blocks.put(rootedCrown, leaves);
        blocks.put(rootedCrown.m_7918_(1, 0, 0), leaves);
        blocks.put(rootedCrown.m_7918_(2, 0, 0), stone);
        blocks.put(chunkEdge, leaves);
        var level = (LevelReader) Proxy.newProxyInstance(LevelReader.class.getClassLoader(),
                new Class<?>[] {LevelReader.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "m_8055_" -> blocks.getOrDefault(args[0], air);
                    case "m_7232_" -> (int) args[0] < 2;
                    default -> throw new IllegalStateException(method.toString());
                });
        var supported = new HashSet<BlockPos>();
        if (!(boolean) unsupported.invoke(null, level, floating, leaves, supported, false)
                || !(boolean) unsupported.invoke(null, level, carpet, moss, supported, false)
                || (boolean) unsupported.invoke(null, level, rootedCrown, leaves, supported, false)
                || (boolean) unsupported.invoke(null, level, chunkEdge, leaves, supported, true)
                || (boolean) unsupported.invoke(null, level, floating, stone, supported, true)) {
            throw new IllegalStateException("Vegetation cleanup must distinguish unsupported fragments and anchored crowns");
        }
        blocks.put(carpet.m_7495_(), stone);
        if ((boolean) unsupported.invoke(null, level, carpet, moss, supported, false))
            throw new IllegalStateException("Supported moss must be kept");

        var birch = Blocks.f_50052_.m_49966_();
        var oakLog = Blocks.f_49999_.m_49966_();
        var birchLog = Blocks.f_50001_.m_49966_();
        var otherCrown = new BlockPos(18, 80, 5);
        blocks.put(rootedCrown.m_7918_(2, 0, 0), oakLog);
        blocks.put(otherCrown, birch);
        if ((boolean) unsupported.invoke(null, level, rootedCrown, leaves, supported, true)
                || !(boolean) unsupported.invoke(null, level, otherCrown, birch, supported, true)
                || (boolean) unsupported.invoke(null, level, otherCrown, birch, supported, false)) {
            throw new IllegalStateException("Birch foliage must detach from an oak without damaging the oak's own crown");
        }
        blocks.put(otherCrown.m_7918_(1, 0, 0), birch);
        blocks.put(otherCrown.m_7918_(2, 0, 0), birchLog);
        if ((boolean) unsupported.invoke(null, level, otherCrown, birch, supported, true))
            throw new IllegalStateException("Two touching crowns with their own trunks must be kept");
        System.out.println("Validated unsupported and overlapping crowns, moss and chunk boundaries");
    }

    private static void verifyApronGrass(Class<?> terrain) throws Exception {
        var apron = terrain.getDeclaredMethod("apronProfile", int.class, int.class);
        apron.setAccessible(true);
        var grass = terrain.getDeclaredMethod("apronGrass", BlockPos.class, BlockPos.class, BlockState.class);
        grass.setAccessible(true);
        var village = new BlockPos(1056, 30, -1184);
        int height = (int) apron.invoke(null, 37, -2);
        if (height < 0 || height >= 100) throw new IllegalStateException("Missing the test-world verge column");
        var top = village.m_7918_(37, height, -2);
        var coarseDirt = Blocks.f_50546_.m_49966_();
        var dirtPath = Blocks.f_152481_.m_49966_();
        if (grass.invoke(null, village, top, coarseDirt) != Blocks.f_50440_.m_49966_()
                || grass.invoke(null, village, top.m_7495_(), coarseDirt) != coarseDirt
                || grass.invoke(null, village, top, dirtPath) != dirtPath
                || grass.invoke(null, village, village.m_7918_(37, height, 5), coarseDirt) != coarseDirt
                || grass.invoke(null, null, top, coarseDirt) != coarseDirt) {
            throw new IllegalStateException("Grass should replace only exposed coarse dirt on the generated verge");
        }
        System.out.println("Validated grass on the verge and preservation of paths and subsurface");
    }

    private static void verifyTerrainSeam(Class<?> terrain) throws Exception {
        var target = terrain.getDeclaredMethod("shapedTarget", BlockPos.class, int.class, int.class, int.class,
                double.class, double.class, int.class, boolean.class, double.class, boolean.class);
        target.setAccessible(true);
        var world28 = new BlockPos(1856, 32, -352);
        for (int d = 1; d <= 42; d++) {
            if ((int) target.invoke(null, world28, 106 + d, 50, 68, (double) d, 42.0, 35, false, 36.0, true) != 68)
                throw new IllegalStateException("A flat hillside and fence should blend without a trough");
        }
        var ramp = terrain.getDeclaredMethod("platformRamp", List.class, int.class, int.class, int.class, int.class);
        ramp.setAccessible(true);
        var hut = new net.minecraft.world.level.levelgen.structure.BoundingBox(589, 71, 1564, 595, 75, 1571);
        var basement = new net.minecraft.world.level.levelgen.structure.BoundingBox(589, 51, 1565, 595, 56, 1573);
        for (int step = 2; step <= 7; step++) {
            if ((int) ramp.invoke(null, List.of(hut, basement), 595 + step, 1568, 67, 65)
                    != Math.max(65, 73 - step)) throw new IllegalStateException("The igloo pad must taper into the soil");
        }
        if ((int) ramp.invoke(null, List.of(basement), 598, 1568, 67, 65) != 65)
            throw new IllegalStateException("A connected basement must not shape the exposed ground");

        var roof = terrain.getDeclaredMethod("keepCaveRoof", net.minecraft.world.level.BlockGetter.class,
                int.class, int.class, int.class, int.class);
        roof.setAccessible(true);
        var cap = terrain.getDeclaredMethod("canCapDryOpening", LevelReader.class, int.class, int.class, int.class, int.class);
        cap.setAccessible(true);
        var air = Blocks.f_50016_.m_49966_();
        var stone = Blocks.f_50069_.m_49966_();
        var modified = new HashMap<BlockPos, BlockState>();
        var level = (LevelReader) Proxy.newProxyInstance(LevelReader.class.getClassLoader(),
                new Class<?>[] {LevelReader.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "m_8055_" -> {
                        var pos = (BlockPos) args[0];
                        int height = pos.m_123341_() == 0 ? 59 : 89;
                        if (pos.m_123341_() == 3 && pos.m_123342_() <= 94) height = 94;
                        yield modified.getOrDefault(pos, pos.m_123342_() <= height ? stone : air);
                    }
                    case "m_6924_" -> (int) args[1] == 0 ? 60 : 90;
                    case "m_141937_" -> -64;
                    case "m_151558_" -> 320;
                    case "m_7232_" -> true;
                    default -> throw new IllegalStateException(method.toString());
                });
        if (!(boolean) cap.invoke(null, level, 0, 0, 59, 89)) throw new IllegalStateException("Dry cleft was left open");
        modified.put(new BlockPos(0, 59, 0), Blocks.f_49990_.m_49966_());
        if ((boolean) cap.invoke(null, level, 0, 0, 59, 89)) throw new IllegalStateException("Water must be left open");
        modified.put(new BlockPos(3, 88, 0), air);
        if ((int) roof.invoke(null, level, 3, 0, 94, 86) != 91
                || (int) roof.invoke(null, level, 4, 0, 89, 84) != 84) {
            throw new IllegalStateException("Only a cut that would open a cavity should retain a thicker roof");
        }
        var shelf = terrain.getDeclaredMethod("trimShallowShelf", net.minecraft.world.level.BlockGetter.class,
                int.class, int.class, int.class, int.class);
        shelf.setAccessible(true);
        if ((int) shelf.invoke(null, level, 3, 0, 94, 86) != 86
                || (int) shelf.invoke(null, level, 3, 0, 94, 88) != 91) {
            throw new IllegalStateException("Cut a shallow shelf only when the new ground has solid support");
        }
        for (int height = 87; height <= 91; height++) modified.put(new BlockPos(3, height, 0), air);
        if ((int) shelf.invoke(null, level, 3, 0, 94, 84) != 94) {
            throw new IllegalStateException("A larger cavity must keep its roof");
        }
        for (int height = 76; height <= 78; height++) modified.put(new BlockPos(4, height, 0), air);
        modified.put(new BlockPos(4, 74, 0), air);
        if ((int) shelf.invoke(null, level, 4, 0, 80, 75) != 75) {
            throw new IllegalStateException("A shallow pocket below a solid shelf must not preserve a pillar");
        }
        modified.put(new BlockPos(4, 73, 0), air);
        if ((int) shelf.invoke(null, level, 4, 0, 80, 75) != 80) {
            throw new IllegalStateException("A lower cave must remain protected");
        }
        var supported = terrain.getDeclaredMethod("supportedVergeHeight", net.minecraft.world.level.BlockGetter.class,
                int.class, int.class, int.class, int.class);
        supported.setAccessible(true);
        for (int height = 91; height <= 94; height++) modified.put(new BlockPos(5, height, 0), air);
        for (int height = 95; height <= 98; height++) modified.put(new BlockPos(5, height, 0), stone);
        if ((int) supported.invoke(null, level, 5, 0, 98, 85) != 85
                || (int) supported.invoke(null, level, 5, 0, 98, 92) != 89) {
            throw new IllegalStateException("Cut above a stable floor instead of retaining a detached cave roof");
        }
        for (int height = 80; height <= 84; height++) modified.put(new BlockPos(6, height, 0), air);
        for (int height = 111; height <= 115; height++) modified.put(new BlockPos(7, height, 0), stone);
        for (int height = 91; height <= 102; height++) modified.put(new BlockPos(8, height, 0), stone);
        modified.put(new BlockPos(8, 89, 0), air);
        if ((int) supported.invoke(null, level, 6, 0, 89, 85) != 87
                || (int) supported.invoke(null, level, 5, 0, 89, 92) != 92
                || (int) supported.invoke(null, level, 5, 0, 95, 98) != 95
                || (int) supported.invoke(null, level, 7, 0, 115, 93) != 89
                || (int) supported.invoke(null, level, 8, 0, 102, 89) != 88) {
            throw new IllegalStateException("A fill needs solid support and a cut must preserve the cave underneath");
        }
        var well = terrain.getDeclaredMethod("wellVergeHeight", List.class, int.class, int.class, int.class);
        well.setAccessible(true);
        var wells = List.of(new BlockPos(-702, 70, 2317));
        if ((int) well.invoke(null, wells, -705, 2318, 74) != 70
                || (int) well.invoke(null, wells, -707, 2318, 75) != 72
                || (int) well.invoke(null, wells, -711, 2318, 77) != 77
                || (int) well.invoke(null, wells, -702, 2317, 68) != 68) {
            throw new IllegalStateException("Keep the well approach level and merge back into the slope");
        }
        System.out.println("Validated a level fence, graded igloo foundation, and dry and flooded cave openings");
    }

    private static void verifySnowAndSlopes(Class<?> terrain) throws Exception {
        Class<?> landscape = Class.forName("com.eternity.simulation.village.PlotVillageLandscape");
        var layer = landscape.getDeclaredMethod("snowLayer", BlockState.class);
        var pack = landscape.getDeclaredMethod("snowpack", BlockState.class);
        var ground = landscape.getDeclaredMethod("isGround", BlockState.class);
        layer.setAccessible(true);
        pack.setAccessible(true);
        ground.setAccessible(true);
        var registry = net.minecraft.core.registries.BuiltInRegistries.f_256975_;
        var snow = registry.m_7745_(new net.minecraft.resources.ResourceLocation("minecraft", "snow")).m_49966_();
        var block = registry.m_7745_(new net.minecraft.resources.ResourceLocation("minecraft", "snow_block")).m_49966_();
        if (!(boolean) layer.invoke(null, snow) || (boolean) ground.invoke(null, snow)
                || !(boolean) pack.invoke(null, block) || !(boolean) ground.invoke(null, block)) {
            throw new IllegalStateException("Snow layers and solid snow need different terrain treatment");
        }
        var mountain = terrain.getDeclaredMethod("mountainHeight", int.class, int.class, int.class, double.class);
        mountain.setAccessible(true);
        int previous = 105;
        for (int step = 0; step <= 40; step++) {
            int y = (int) mountain.invoke(null, 133, 138, 105, step / 40.0);
            if (y < previous || y - previous > 2) throw new IllegalStateException("Mountain transition is too steep");
            previous = y;
        }
        if (previous != 133 || (int) mountain.invoke(null, 153, 150, 100, 0.0) != 123) {
            throw new IllegalStateException("Mountain grading must reach native terrain and bound the deepest cuts");
        }
        var uphill = terrain.getDeclaredMethod("raisedVergeHeight", int.class, int.class, double.class);
        uphill.setAccessible(true);
        previous = 77;
        for (int step = 1; step <= 20; step++) {
            int y = (int) uphill.invoke(null, 65, 77, (double) step);
            if (y > previous || previous - y > 2) throw new IllegalStateException("Raised foundation has an abrupt edge");
            previous = y;
        }
        if (previous != 65 || (int) uphill.invoke(null, 65, 77, 1.0) != 77
                || (int) uphill.invoke(null, 65, 90, 1.0) != 81
                || (int) uphill.invoke(null, 79, 77, 1.0) != 79) {
            throw new IllegalStateException("The verge must meet the foundation and return to existing ground within the rise limit");
        }
        System.out.println("Validated the raised foundation transition at Y=77 over ground at Y=65");
    }

    private static void verifyCleanupPlanning() throws Exception {
        Class<?> cleanup = Class.forName("com.eternity.simulation.village.PlotVillageCleanup");
        var constructor = cleanup.getDeclaredConstructor(int.class, int.class, int.class, int.class, int.class);
        constructor.setAccessible(true);
        Object planner = constructor.newInstance(0, 0, 32, 32, 44);
        var heightField = cleanup.getDeclaredField("heights");
        var cutField = cleanup.getDeclaredField("cuts");
        var allowedField = cleanup.getDeclaredField("eligible");
        heightField.setAccessible(true);
        cutField.setAccessible(true);
        allowedField.setAccessible(true);
        int[] heights = (int[]) heightField.get(planner);
        int[] cuts = (int[]) cutField.get(planner);
        var allowed = (java.util.BitSet) allowedField.get(planner);
        java.util.Arrays.fill(heights, 64);
        allowed.set(0, heights.length);
        for (int z = 6; z <= 7; z++) for (int x = 6; x <= 7; x++) heights[z * 32 + x] = 77;
        for (int z = 0; z < 32; z++) for (int x = 14; x < 32; x++) heights[z * 32 + x] = 72;
        heights[11 * 32 + 7] = 78;
        allowed.clear(11 * 32 + 7);
        var plan = cleanup.getDeclaredMethod("planPillars", int.class, int.class);
        plan.setAccessible(true);
        plan.invoke(planner, 0, 0);
        for (int z = 6; z <= 7; z++) for (int x = 6; x <= 7; x++) {
            if (cuts[z * 32 + x] != 64) throw new IllegalStateException("A narrow raised island must be trimmed");
        }
        if (cuts[11 * 32 + 7] != Integer.MIN_VALUE || cuts[5 * 32 + 14] != Integer.MIN_VALUE) {
            throw new IllegalStateException("The cleanup must preserve a protected structure and a continuous slope");
        }

        java.util.Arrays.fill(heights, 120);
        for (int z = 0; z < 32; z++) for (int x = 0; x < 4; x++) heights[z * 32 + x] = 110;
        allowed.clear(6 * 32 + 5);
        var stone = Blocks.f_50069_.m_49966_();
        var air = Blocks.f_50016_.m_49966_();
        var water = Blocks.f_49990_.m_49966_();
        var terrainView = (net.minecraft.world.level.BlockGetter) Proxy.newProxyInstance(LevelReader.class.getClassLoader(),
                new Class<?>[] {net.minecraft.world.level.BlockGetter.class}, (proxy, method, args) -> {
                    if (!method.getName().equals("m_8055_")) throw new IllegalStateException(method.toString());
                    var pos = (BlockPos) args[0];
                    int x = pos.m_123341_(), y = pos.m_123342_(), z = pos.m_123343_();
                    if (z >= 5 && z <= 7 && x >= 4 && x <= 12 && !(x == 8 && z == 5) && y > 103 && y < 118) {
                        return x == 5 && z == 7 && y == 104 ? water : air;
                    }
                    return y <= (x < 4 ? 110 : 120) ? stone : air;
                });
        var planOverhangs = cleanup.getDeclaredMethod("planOverhangs", net.minecraft.world.level.BlockGetter.class,
                int.class, int.class, java.util.function.IntBinaryOperator.class);
        planOverhangs.setAccessible(true);
        planOverhangs.invoke(planner, terrainView, 0, 0, (java.util.function.IntBinaryOperator) (x, z) -> 110);
        var floorField = cleanup.getDeclaredField("shelfFloors");
        floorField.setAccessible(true);
        int[] floors = (int[]) floorField.get(planner);
        var exposed = cleanup.getDeclaredMethod("exposedShelf", int.class, int.class);
        exposed.setAccessible(true);
        if (floors[6 * 32 + 4] != 103 || !(boolean) exposed.invoke(planner, 6 * 32 + 4, 2)
                || floors[6 * 32 + 9] != 103 || !(boolean) exposed.invoke(planner, 6 * 32 + 9, 2)
                || (boolean) exposed.invoke(planner, 6 * 32 + 10, 2)
                || floors[6 * 32 + 5] != Integer.MIN_VALUE || floors[5 * 32 + 8] != Integer.MIN_VALUE
                || floors[7 * 32 + 5] != Integer.MIN_VALUE) {
            throw new IllegalStateException("Exposed shelves should meet the dry floor while preserving protected, solid, and flooded terrain");
        }
        System.out.println("Validated a broad overhang cut down to its original dry floor");
    }

    private static void verifyTiles(JarFile jar, CompoundTag original, String directory) throws Exception {
        String base = "data/simulation/structures/" + directory + "/";
        var size = original.m_128437_("size", 3);
        int rows = (size.m_128763_(2) + 15) / 16;
        int columns = (size.m_128763_(0) + 15) / 16;
        var pieces = new ListTag[rows][columns];
        var counts = new int[rows][columns];
        for (int z = 0; z < pieces.length; z++) {
            for (int x = 0; x < pieces[z].length; x++) {
                try (var input = jar.getInputStream(jar.getJarEntry(base + x + "_" + z + ".nbt"))) {
                    CompoundTag tile = NbtIo.m_128939_(input);
                    if (!tile.m_128423_("palette").equals(original.m_128423_("palette"))
                            || tile.m_128451_("DataVersion") != original.m_128451_("DataVersion")) {
                        throw new IllegalStateException("Tile palette or data version differs");
                    }
                    pieces[z][x] = tile.m_128437_("blocks", 10);
                }
            }
        }
        var blocks = original.m_128437_("blocks", 10);
        for (int i = 0; i < blocks.size(); i++) {
            var block = blocks.m_128728_(i);
            var point = block.m_128437_("pos", 3);
            int x = point.m_128763_(0), z = point.m_128763_(2);
            var candidate = pieces[z >> 4][x >> 4].m_128728_(counts[z >> 4][x >> 4]++);
            var local = candidate.m_128437_("pos", 3);
            if (local.m_128763_(0) != (x & 15) || local.m_128763_(2) != (z & 15)
                    || local.m_128763_(1) != point.m_128763_(1)
                    || candidate.m_128451_("state") != block.m_128451_("state")
                    || !java.util.Objects.equals(candidate.m_128423_("nbt"), block.m_128423_("nbt"))) {
                throw new IllegalStateException("Tile block or block entity differs at " + x + "," + z);
            }
        }
        for (int z = 0; z < pieces.length; z++) {
            for (int x = 0; x < pieces[z].length; x++) {
                if (counts[z][x] != pieces[z][x].size()) throw new IllegalStateException("Extra tile blocks");
            }
        }
        System.out.println("All " + rows * columns + " tiles match the template with " + blocks.size() + " blocks");
    }
}
