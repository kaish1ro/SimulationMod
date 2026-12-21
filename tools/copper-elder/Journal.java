package copperelder;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

final class Journal extends SavedData {
    private final Map<UUID,Quest.Stage> entries=new HashMap<>();
    static Journal of(ServerPlayer player){
        return player.m_284548_().m_7654_().m_129783_().m_8895_()
            .m_164861_(Journal::load,Journal::new,"copperelder_last_shift");
    }
    Quest.Stage get(UUID id){return entries.getOrDefault(id,Quest.Stage.NEW);}
    void set(UUID id,Quest.Stage stage){
        if(get(id)!=stage){
            entries.put(id,stage);
            m_77762_();
        }
    }
    static Journal load(CompoundTag tag){
        var journal=new Journal();
        for(String key:tag.m_128431_()){
            try {journal.entries.put(UUID.fromString(key),Quest.Stage.valueOf(tag.m_128461_(key)));}
            catch(IllegalArgumentException ignored){} // Ignore unrelated or malformed records.
        }
        return journal;
    }
    @Override public CompoundTag m_7176_(CompoundTag tag){
        entries.forEach((id,stage)->tag.m_128359_(id.toString(),stage.name()));
        return tag;
    }
}
