package com.eternity.simulation.village;

import java.nio.file.*;
import java.util.Objects;

/** Optional read-only source. Exercise the tool strictly on a new private copy. */
public final class ReplayCopyTest {
    public static void main(String[] args) throws Exception {
        Path source = Path.of(args[0]).toRealPath();
        Path scratch = Files.createTempDirectory(Path.of("build"), "closed-copy-").toAbsolutePath();
        Path world = Files.createDirectories(scratch.resolve("saves/Test"));
        ReplayFilesTest.check(!scratch.startsWith(source));
        try (var paths = Files.walk(source)) {
            for (Path file : paths.toList()) {
                ReplayFilesTest.check(!Files.isSymbolicLink(file));
                Path dest = world.resolve(source.relativize(file));
                if (Files.isDirectory(file)) Files.createDirectories(dest);
                else Files.copy(file, dest);
            }
        }
        var original = ReplayFiles.inspect(world);
        var before = ReplayFiles.read(source.resolve("level.dat")).m_128469_("Data").m_128469_("Player");
        var backup = ReplayFiles.apply(original, false);
        var paused = ReplayFiles.inspect(world);
        ReplayFilesTest.check(!paused.move() && paused.version() == ReplayMode.PAUSED);
        ReplayFilesTest.check(Files.mismatch(source.resolve("level.dat"), backup.resolve("level.dat")) == -1);
        var after = ReplayFiles.read(world.resolve("level.dat")).m_128469_("Data").m_128469_("Player");
        ReplayFilesTest.check(Objects.equals(before.m_128423_("Inventory"), after.m_128423_("Inventory")));
        if (original.move()) {
            var id = before.m_128342_("UUID");
            var player = ReplayFiles.read(world.resolve("playerdata/" + id + ".dat"));
            ReplayFilesTest.check(player.m_128423_("Pos").equals(after.m_128423_("Pos")));
            ReplayFilesTest.check(after.m_128469_("abilities").m_128471_("flying"));
        }
        ReplayFiles.apply(paused, true);
        var active = ReplayFiles.inspect(world);
        ReplayFilesTest.check(active.version() == ReplayMode.REBUILD && active.seed() == original.seed()
                && active.x() == original.x() && active.z() == original.z() && active.y() == original.y()
                && active.checked() == 0 && active.placed() == 0);
        System.out.println("Verified copy: " + active.bounds() + " " + active.teleport() + " " + scratch);
    }
}
