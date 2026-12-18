package com.eternity.simulation.village;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import net.minecraft.nbt.*;

final class ReplayFiles {
    static final String STATE = "data/simulation_plot_village.dat";
    private static final String PENDING = ".copper-ford-pending";
    record Site(Path world, int x, int y, int z, long seed, int version, boolean move, int spawnX, int spawnZ,
                long lastPlayed, int checked, int placed) {
        int west() { return x - 48; }
        int north() { return z - 48; }
        int east() { return (x + 106 + 48) | 15; }
        int south() { return z + 127 + 48; }
        String bounds() { return "X " + west() + " … " + east() + "    Z " + north() + " … " + south(); }
        String teleport() { return "/tp @s " + (x + 53) + " " + (y + 85) + " " + (z + 64); }
        public String toString() { return world.getFileName().toString(); }
    }

    private static void require(boolean ok, String message) throws IOException {
        if (!ok) throw new IOException(message);
    }

    static CompoundTag read(Path path) throws IOException {
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS), "Нет файла " + path.getFileName());
        return NbtIo.m_128937_(path.toFile());
    }

    static Site inspect(Path world) throws IOException {
        require(Files.notExists(world.resolve(PENDING)), "Предыдущая запись прервалась. Восстанови мир из CopperFord-backups.");
        return readSite(world);
    }

    private static Site readSite(Path world) throws IOException {
        require(!Files.isSymbolicLink(world) && !Files.isSymbolicLink(world.resolve("data")), "Ссылка вместо папки мира");
        CompoundTag level = read(world.resolve("level.dat")).m_128469_("Data");
        CompoundTag settings = level.m_128469_("WorldGenSettings");
        require(level.m_128451_("DataVersion") == 3465 && settings.m_128425_("seed", 4), "Нужен мир 1.20.1");
        CompoundTag state = read(world.resolve(STATE)).m_128469_("data");
        int version = state.m_128451_("searchVersion");
        require(state.m_128425_("origin", 4) && state.m_128425_("spawn", 4)
                && ((version == 21 && state.m_128471_("ready")) || ReplayMode.stopped(version)
                    || version == ReplayMode.REBUILD), "Деревня ещё не готова или версия не поддерживается");
        long pos = state.m_128454_("origin");
        int x = (int)(pos >> 38), z = (int)(pos << 26 >> 38), y = (int)(pos << 52 >> 52);
        require((x & 15) == 0 && (z & 15) == 0 && y >= -64 && y <= 246
                && Math.abs(x) < 30000000 && Math.abs(z) < 30000000, "Некорректная площадка");
        int sx = level.m_128451_("SpawnX"), sz = level.m_128451_("SpawnZ");
        CompoundTag player = level.m_128469_("Player");
        Path players = world.resolve("playerdata");
        if (Files.exists(players)) {
            require(!Files.isSymbolicLink(players), "Ссылка вместо playerdata");
            try (var entries = Files.list(players)) {
                for (Path file : entries.toList()) {
                    if (!file.getFileName().toString().matches("[0-9a-fA-F-]{36}\\.dat")) continue;
                    CompoundTag saved = read(file);
                    require(saved.m_128403_("UUID") && saved.m_128425_("Dimension", 8)
                            && saved.m_128437_("Pos", 6).size() == 3, "Повреждены данные игрока");
                    boolean host = player.m_128403_("UUID") && player.m_128342_("UUID").equals(saved.m_128342_("UUID"));
                    if (host) {
                        require((saved.m_128342_("UUID") + ".dat").equals(file.getFileName().toString())
                                && saved.m_128461_("Dimension").equals(player.m_128461_("Dimension"))
                                && saved.m_128423_("Pos").equals(player.m_128423_("Pos")),
                                "Координаты игрока различаются. Сохрани мир ещё раз.");
                    } else if ("minecraft:overworld".equals(saved.m_128461_("Dimension"))) {
                        var posList = saved.m_128437_("Pos", 6);
                        require(Math.hypot(posList.m_128772_(0) - x - 53, posList.m_128772_(2) - z - 64) > 800,
                                "В районе деревни остался другой игрок. Сначала перенеси его в безопасное место.");
                    }
                }
            }
        }
        boolean move = false;
        if (level.m_128441_("Player") && "minecraft:overworld".equals(player.m_128461_("Dimension"))) {
            var p = player.m_128437_("Pos", 6);
            require(p.size() == 3, "Не найдены координаты персонажа");
            move = Math.abs(p.m_128772_(0) - x - 53) < 512 && Math.abs(p.m_128772_(2) - z - 64) < 512;
            if (move) {
                require(player.m_128451_("playerGameType") == 1 && player.m_128469_("abilities").m_128471_("mayfly")
                        && !player.m_128441_("RootVehicle") && player.m_128403_("UUID")
                        && level.m_128425_("SpawnX", 3) && level.m_128425_("SpawnZ", 3)
                        && Math.hypot(sx - x - 53, sz - z - 64) > 800,
                        "Перед сбросом отойди от деревни на 800 блоков и выйди из мира.");
            }
        }
        return new Site(world, x, y, z, settings.m_128454_("seed"), version, move, sx, sz,
                level.m_128454_("LastPlayed"), state.m_128451_("checkedChunks"), state.m_128451_("placedChunks"));
    }

    private static ListTag vector(double x, double y, double z) {
        ListTag list = new ListTag();
        for (double v : new double[]{x,y,z}) list.add(DoubleTag.m_128500_(v));
        return list;
    }

    private static void movePlayer(CompoundTag player, Site site) throws IOException {
        require("minecraft:overworld".equals(player.m_128461_("Dimension")) && player.m_128451_("playerGameType") == 1
                && player.m_128469_("abilities").m_128471_("mayfly") && !player.m_128441_("RootVehicle"),
                "Данные игрока отличаются. Перед сбросом отойди от деревни на 800 блоков.");
        player.m_128365_("Pos", vector(site.spawnX + .5, 270, site.spawnZ + .5));
        player.m_128365_("Motion", vector(0,0,0));
        player.m_128350_("FallDistance", 0);
        player.m_128379_("OnGround", false);
        player.m_128469_("abilities").m_128379_("flying", true);
    }

    private static void stageTag(Path stage, String name, CompoundTag root, List<String> changes) throws IOException {
        Path output = stage.resolve(name);
        Files.createDirectories(output.getParent());
        NbtIo.m_128944_(root, output.toFile());
        require(root.equals(read(output)), "Не удалось проверить " + name);
        changes.add(name);
    }

    // Only the location and timestamp entries in the Anvil headers are cleared.
    // Other sectors remain byte-identical. Minecraft will reuse unreferenced space.
    private static int stageRegions(Site site, Path stage, String folder, List<String> changes) throws IOException {
        int count = 0;
        for (int rz = site.north() >> 9; rz <= site.south() >> 9; rz++)
        for (int rx = site.west() >> 9; rx <= site.east() >> 9; rx++) {
            String name = folder + "/r." + rx + "." + rz + ".mca";
            Path path = site.world.resolve(name);
            if (Files.notExists(path) || Files.size(path) == 0) continue;
            long bytes = Files.size(path);
            require(bytes >= 8192 && bytes % 4096 == 0, "Повреждён регион " + name);
            byte[] header = new byte[8192];
            try (var in = new DataInputStream(Files.newInputStream(path))) { in.readFully(header); }
            ByteBuffer slots = ByteBuffer.wrap(header);
            boolean changed = false;
            for (int offset = 0; offset < 1024; offset++) {
                int cx = rx * 32 + offset % 32, cz = rz * 32 + offset / 32;
                if (cx < site.west() >> 4 || cx > site.east() >> 4 || cz < site.north() >> 4 || cz > site.south() >> 4)
                    continue;
                int entry = slots.getInt(offset * 4);
                if (entry == 0) continue;
                int sector = entry >>> 8, size = entry & 255;
                require(sector >= 2 && size > 0 && (sector + (long)size) * 4096 <= bytes, "Неверная запись " + name);
                require(Files.notExists(path.resolveSibling("c." + cx + "." + cz + ".mcc")),
                        "Слишком большой внешний чанк. Сброс отменён.");
                slots.putInt(offset * 4, 0).putInt(4096 + offset * 4, 0);
                count++;
                changed = true;
            }
            if (changed) {
                Path next = stage.resolve(name);
                Files.createDirectories(next.getParent());
                Files.copy(path, next);
                try (var out = new RandomAccessFile(next.toFile(), "rw")) { out.write(header); out.getFD().sync(); }
                changes.add(name);
            }
        }
        return count;
    }

    private static void backup(Path world, Path copy) throws IOException {
        Files.walkFileTree(world, new SimpleFileVisitor<>() {
            @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                require(!attrs.isOther() && !attrs.isSymbolicLink(), "Не поддерживаются ссылки в сохранении");
                Files.createDirectory(copy.resolve(world.relativize(dir)));
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                require(attrs.isRegularFile() && !attrs.isSymbolicLink(), "Посторонняя ссылка в сохранении");
                if (!file.equals(world.resolve("session.lock"))) {
                    Path dest = copy.resolve(world.relativize(file));
                    Files.copy(file, dest);
                    require(Files.mismatch(file, dest) == -1, "Ошибка проверки резервной копии");
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static FileLock lock(FileChannel channel) throws IOException {
        try {
            FileLock held = channel.tryLock();
            if (held != null) return held;
        } catch (OverlappingFileLockException ignored) {}
        throw new IOException("Мир открыт. Выйди в главное меню.");
    }

    static Path apply(Site site, boolean rebuild) throws IOException {
        Path world = site.world;
        Path lockFile = world.resolve("session.lock");
        require(Files.isRegularFile(lockFile, LinkOption.NOFOLLOW_LINKS), "Нет штатного session.lock");
        try (FileChannel channel = FileChannel.open(lockFile, StandardOpenOption.WRITE);
                FileLock held = lock(channel)) {
            require(site.equals(inspect(world)), "Мир изменился. Открой утилиту заново.");
            Path base = world.getParent().getParent().resolve("CopperFord-backups");
            Files.createDirectories(base);
            require(!Files.isSymbolicLink(base) && !base.toRealPath().startsWith(world.toRealPath()), "Неверная папка копий");
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
            Path run = Files.createDirectory(base.resolve(stamp + "-" + UUID.randomUUID().toString().substring(0, 6)));
            Path copy = run.resolve(world.getFileName());
            backup(world, copy);
            Path stage = Files.createTempDirectory(run, ".stage-");
            var changes = new ArrayList<String>();
            int terrain = stageRegions(site, stage, "region", changes);
            require(terrain > 0 || site.version != 21, "Не найдены чанки готовой деревни");
            stageRegions(site, stage, "entities", changes);
            stageRegions(site, stage, "poi", changes);
            if (site.move) {
                CompoundTag level = read(world.resolve("level.dat"));
                CompoundTag player = level.m_128469_("Data").m_128469_("Player");
                UUID id = player.m_128342_("UUID");
                movePlayer(player, site);
                stageTag(stage, "level.dat", level, changes);
                String file = "playerdata/" + id + ".dat";
                if (Files.exists(world.resolve(file))) {
                    CompoundTag saved = read(world.resolve(file));
                    require(id.equals(saved.m_128342_("UUID")), "Не совпадает идентификатор игрока");
                    movePlayer(saved, site);
                    stageTag(stage, file, saved, changes);
                }
            }
            CompoundTag root = read(world.resolve(STATE));
            CompoundTag state = root.m_128469_("data");
            state.m_128379_("ready", false);
            state.m_128405_("checkedChunks", 0);
            state.m_128405_("placedChunks", 0);
            state.m_128405_("searchVersion", rebuild ? ReplayMode.REBUILD : ReplayMode.PAUSED);
            stageTag(stage, STATE, root, changes);
            for (String file : changes) require(Files.mismatch(world.resolve(file), copy.resolve(file)) == -1,
                    "Мир изменился во время подготовки");
            var written = new ArrayList<String>();
            Path pending = world.resolve(PENDING);
            Files.writeString(pending, copy.toAbsolutePath().toString(), StandardOpenOption.CREATE_NEW);
            try {
                for (String file : changes) {
                    Files.move(stage.resolve(file), world.resolve(file), StandardCopyOption.ATOMIC_MOVE,
                            StandardCopyOption.REPLACE_EXISTING);
                    written.add(file);
                }
                Site result = readSite(world);
                require(result.version == (rebuild ? ReplayMode.REBUILD : ReplayMode.PAUSED)
                        && result.x == site.x && result.z == site.z && result.seed == site.seed,
                        "Ошибка проверки записанного мира");
                Files.delete(pending);
            } catch (Exception failure) {
                Collections.reverse(written);
                IOException error = new IOException("Сбой записи. Проверь копию перед входом в мир. " + copy, failure);
                for (String file : written) {
                    try {
                        Files.copy(copy.resolve(file), stage.resolve(file));
                        Files.move(stage.resolve(file), world.resolve(file), StandardCopyOption.ATOMIC_MOVE,
                                StandardCopyOption.REPLACE_EXISTING);
                    } catch (IOException rollback) { error.addSuppressed(rollback); }
                }
                if (error.getSuppressed().length == 0) Files.deleteIfExists(pending);
                throw error;
            }
            return copy;
        }
    }
}
