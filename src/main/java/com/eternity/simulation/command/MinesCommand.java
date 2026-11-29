package com.eternity.simulation.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkStatus;

public final class MinesCommand {

    public static final ResourceKey<Level> MINES = ResourceKey.create(
            Registries.DIMENSION, new ResourceLocation("simulation", "mines"));

    private static final int ARRIVAL_X = 8;
    private static final int ARRIVAL_Y = 640;
    private static final int ARRIVAL_Z = 8;

    private MinesCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("simmines")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("enter")
                        .executes(context -> enter(context.getSource())))
                .then(Commands.literal("leave")
                        .executes(context -> leave(context.getSource()))));
    }

    private static int enter(CommandSourceStack source) {
        ServerPlayer player;
        try {
            player = source.getPlayerOrException();
        } catch (Exception exception) {
            source.sendFailure(Component.literal("[simmines] \u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430 \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443."));
            return 0;
        }

        ServerLevel mines = source.getServer().getLevel(MINES);
        if (mines == null) {
            source.sendFailure(Component.literal("[simmines] \u0418\u0437\u043c\u0435\u0440\u0435\u043d\u0438\u0435 simulation:mines \u043d\u0435 \u0437\u0430\u0433\u0440\u0443\u0436\u0435\u043d\u043e."));
            return 0;
        }

        Arrival arrival = findOrCreateArrival(mines);
        BlockPos pos = arrival.pos();
        player.teleportTo(mines, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                player.getYRot(), player.getXRot());

        source.sendSuccess(() -> Component.literal(
                "[simmines] \u0412\u0445\u043e\u0434: " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                        + (arrival.carved()
                                ? " (\u0441\u043e\u0437\u0434\u0430\u043d\u0430 \u0442\u0435\u0441\u0442\u043e\u0432\u0430\u044f \u043a\u0430\u043c\u0435\u0440\u0430)"
                                : " (\u0435\u0441\u0442\u0435\u0441\u0442\u0432\u0435\u043d\u043d\u0430\u044f \u043f\u0435\u0449\u0435\u0440\u0430)")), false);
        return 1;
    }

    private static int leave(CommandSourceStack source) {
        ServerPlayer player;
        try {
            player = source.getPlayerOrException();
        } catch (Exception exception) {
            source.sendFailure(Component.literal("[simmines] \u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430 \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443."));
            return 0;
        }

        ServerLevel overworld = source.getServer().overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5,
                player.getYRot(), player.getXRot());
        return 1;
    }

    private static Arrival findOrCreateArrival(ServerLevel level) {
        level.getChunk(0, 0, ChunkStatus.FULL, true);

        int minY = level.getMinBuildHeight() + 16;
        int maxY = level.getMaxBuildHeight() - 18;
        int maxOffset = Math.max(ARRIVAL_Y - minY, maxY - ARRIVAL_Y);

        for (int offset = 0; offset <= maxOffset; offset++) {
            int upper = ARRIVAL_Y + offset;
            if (upper <= maxY) {
                BlockPos found = findSafeInLayer(level, upper);
                if (found != null) return new Arrival(found, false);
            }

            if (offset > 0) {
                int lower = ARRIVAL_Y - offset;
                if (lower >= minY) {
                    BlockPos found = findSafeInLayer(level, lower);
                    if (found != null) return new Arrival(found, false);
                }
            }
        }

        BlockPos center = new BlockPos(ARRIVAL_X, ARRIVAL_Y, ARRIVAL_Z);
        for (int x = center.getX() - 3; x <= center.getX() + 3; x++) {
            for (int z = center.getZ() - 3; z <= center.getZ() + 3; z++) {
                for (int y = center.getY(); y <= center.getY() + 4; y++) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
        }
        return new Arrival(center, true);
    }

    private static BlockPos findSafeInLayer(ServerLevel level, int y) {
        for (int x = 1; x <= 14; x++) {
            for (int z = 1; z <= 14; z++) {
                BlockPos feet = new BlockPos(x, y, z);
                if (level.getBlockState(feet).isAir()
                        && level.getBlockState(feet.above()).isAir()
                        && !level.getBlockState(feet.below()).isAir()
                        && level.getFluidState(feet).isEmpty()
                        && level.getFluidState(feet.above()).isEmpty()) {
                    return feet;
                }
            }
        }
        return null;
    }

    private record Arrival(BlockPos pos, boolean carved) {}
}
