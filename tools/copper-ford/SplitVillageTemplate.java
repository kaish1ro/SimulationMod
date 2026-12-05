import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;

public final class SplitVillageTemplate {
    private static final int TILE = 16;

    public static void main(String[] args) throws Exception {
        CompoundTag original = NbtIo.m_128937_(Path.of(args[0]).toFile());
        var size = original.m_128437_("size", 3);
        var blocks = original.m_128437_("blocks", 10);
        if (!original.m_128437_("entities", 10).isEmpty() || original.m_128471_("palettes")) {
            throw new IllegalArgumentException("Expected a single palette and no template entities");
        }
        int width = size.m_128763_(0);
        int height = size.m_128763_(1);
        int length = size.m_128763_(2);
        int columns = (width + TILE - 1) / TILE;
        int rows = (length + TILE - 1) / TILE;
        var tiles = new ListTag[rows][columns];
        for (var row : tiles) {
            java.util.Arrays.setAll(row, i -> new ListTag());
        }

        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.m_128728_(i);
            ListTag position = block.m_128437_("pos", 3);
            int x = position.m_128763_(0);
            int z = position.m_128763_(2);
            position.set(0, IntTag.m_128679_(x % TILE));
            position.set(2, IntTag.m_128679_(z % TILE));
            tiles[z / TILE][x / TILE].add(block);
        }

        Path output = Path.of(args[1]);
        Files.createDirectories(output);
        for (int z = 0; z < rows; z++) {
            for (int x = 0; x < columns; x++) {
                var part = new CompoundTag();
                part.m_128405_("DataVersion", original.m_128451_("DataVersion"));
                part.m_128365_("palette", original.m_128423_("palette"));
                part.m_128365_("entities", new ListTag());
                part.m_128365_("blocks", tiles[z][x]);
                ListTag partSize = new ListTag();
                partSize.add(IntTag.m_128679_(Math.min(TILE, width - x * TILE)));
                partSize.add(IntTag.m_128679_(height));
                partSize.add(IntTag.m_128679_(Math.min(TILE, length - z * TILE)));
                part.m_128365_("size", partSize);
                NbtIo.m_128944_(part, output.resolve(x + "_" + z + ".nbt").toFile());
            }
        }
        System.out.println("Wrote " + columns * rows + " tiles containing " + blocks.size() + " blocks");
    }
}
