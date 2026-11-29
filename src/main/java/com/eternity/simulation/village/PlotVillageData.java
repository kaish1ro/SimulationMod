package com.eternity.simulation.village;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class PlotVillageData extends SavedData {
    public BlockPos spawn;
    public BlockPos origin;
    public int searchVersion;
    public int searched;
    public int suitable;
    public int placedChunks;
    public int checkedChunks;
    public boolean ready;
    public boolean discovered;
    public UUID guide;
    public long nextEncounter;
    public final Set<UUID> mappedPlayers = new HashSet<>();

    public static PlotVillageData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(PlotVillageData::load,
                PlotVillageData::new, "simulation_plot_village");
    }

    public static PlotVillageData load(CompoundTag tag) {
        PlotVillageData data = new PlotVillageData();
        if (tag.contains("spawn")) data.spawn = BlockPos.of(tag.getLong("spawn"));
        if (tag.contains("origin")) data.origin = BlockPos.of(tag.getLong("origin"));
        data.searchVersion = tag.getInt("searchVersion");
        data.searched = tag.getInt("searched");
        data.suitable = tag.getInt("suitable");
        data.placedChunks = tag.getInt("placedChunks");
        data.checkedChunks = tag.getInt("checkedChunks");
        data.ready = tag.getBoolean("ready");
        data.discovered = tag.getBoolean("discovered");
        if (tag.hasUUID("guide")) data.guide = tag.getUUID("guide");
        data.nextEncounter = tag.getLong("nextEncounter");
        for (var id : tag.getList("mappedPlayers", 8)) data.mappedPlayers.add(UUID.fromString(id.getAsString()));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        if (spawn != null) tag.putLong("spawn", spawn.asLong());
        if (origin != null) tag.putLong("origin", origin.asLong());
        tag.putInt("searchVersion", searchVersion);
        tag.putInt("searched", searched);
        tag.putInt("suitable", suitable);
        tag.putInt("placedChunks", placedChunks);
        tag.putInt("checkedChunks", checkedChunks);
        tag.putBoolean("ready", ready);
        tag.putBoolean("discovered", discovered);
        if (guide != null) tag.putUUID("guide", guide);
        tag.putLong("nextEncounter", nextEncounter);
        ListTag players = new ListTag();
        for (UUID id : mappedPlayers) players.add(StringTag.valueOf(id.toString()));
        tag.put("mappedPlayers", players);
        return tag;
    }
}
