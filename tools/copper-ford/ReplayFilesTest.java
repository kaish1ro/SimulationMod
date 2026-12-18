package com.eternity.simulation.village;

import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.nio.ByteBuffer;
import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;

public final class ReplayFilesTest {
    static void check(boolean ok) {
        if (!ok) throw new AssertionError("Replay safety check failed");
    }

    public static void main(String[] args) throws Exception {
        Path profile = Files.createTempDirectory(Path.of("build"), "replay-test-");
        Path world = Files.createDirectories(profile.resolve("saves/Test"));
        Files.createDirectories(world.resolve("data"));
        Files.createFile(world.resolve("session.lock"));
        CompoundTag level = new CompoundTag(), data = new CompoundTag(), settings = new CompoundTag();
        settings.m_128356_("seed", 123456789L);
        data.m_128365_("WorldGenSettings", settings);
        data.m_128405_("DataVersion", 3465);
        level.m_128365_("Data", data);
        NbtIo.m_128944_(level, world.resolve("level.dat").toFile());
        CompoundTag village = new CompoundTag(), state = new CompoundTag();
        state.m_128356_("origin", (-16L << 38) | (16L << 12) | 50);
        state.m_128356_("spawn", 100L);
        state.m_128405_("searchVersion", 21);
        state.m_128405_("placedChunks", 182);
        state.m_128405_("checkedChunks", 272);
        state.m_128379_("ready", true);
        village.m_128365_("data", state);
        NbtIo.m_128944_(village, world.resolve("data/simulation_plot_village.dat").toFile());
        byte[] raw = new byte[16384];
        ByteBuffer b = ByteBuffer.wrap(raw);
        b.putInt(4 * 31, 513).putInt(4096 + 4 * 31, 111); // chunk -1,0
        b.putInt(0, 769).putInt(4096, 222); // chunk -32,0
        b.putInt(8192, 1).put(8196, (byte)2).putInt(12288, 1).put(12292, (byte)2);
        for (String folder : new String[]{"region", "entities", "poi"}) {
            Files.write(Files.createDirectories(world.resolve(folder)).resolve("r.-1.0.mca"), raw);
        }
        var site = ReplayFiles.inspect(world);
        check(site.x() == -16 && site.z() == 16 && site.seed() == 123456789L);
        Path orphan = Files.createDirectory(world.resolve("playerdata")).resolve("00000000-0000-0000-0000-000000000001.dat");
        NbtIo.m_128944_(new CompoundTag(), orphan.toFile());
        try { ReplayFiles.inspect(world); throw new AssertionError("Unaccounted player accepted"); }
        catch (java.io.IOException expected) { Files.delete(orphan); }
        try (var ch = FileChannel.open(world.resolve("session.lock"), StandardOpenOption.WRITE);
                var lock = ch.lock()) {
            try { ReplayFiles.apply(site, false); throw new AssertionError("Open world accepted"); }
            catch (java.io.IOException expected) { check(expected.getMessage().contains("открыт")); }
        }
        var backup = ReplayFiles.apply(site, false);
        check(ReplayFiles.inspect(world).version() == 21001);
        byte[] expected = raw.clone();
        ByteBuffer.wrap(expected).putInt(4 * 31, 0).putInt(4096 + 4 * 31, 0);
        for (String folder : new String[]{"region", "entities", "poi"}) {
            check(Arrays.equals(raw, Files.readAllBytes(backup.resolve(folder + "/r.-1.0.mca"))));
            check(Arrays.equals(expected, Files.readAllBytes(world.resolve(folder + "/r.-1.0.mca"))));
        }
        check(Files.mismatch(backup.resolve("level.dat"), world.resolve("level.dat")) == -1);
        try { ReplayFiles.apply(site, true); throw new AssertionError("Stale preview accepted"); }
        catch (java.io.IOException expectedFailure) { /* selection changed */ }
        ReplayFiles.apply(ReplayFiles.inspect(world), true);
        var again = ReplayFiles.inspect(world);
        check(again.version() == 21002 && again.seed() == site.seed() && again.x() == -16);
        Files.write(world.resolve("poi/r.-1.0.mca"), new byte[10]);
        try { ReplayFiles.apply(again, false); throw new AssertionError("Broken region accepted"); }
        catch (java.io.IOException expectedFailure) { check(ReplayFiles.inspect(world).version() == 21002); }
        System.out.println("Replay: lock, negative chunks, backup, neighbors, pause, replay and corruption checks passed");
    }
}
