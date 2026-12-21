package copperelder;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
class JournalTest {
    public static void main(String[] args){
        var j=new Journal();
        UUID a=new UUID(1,2),b=new UUID(1,3);
        j.set(a,Quest.Stage.HUNT);
        if(j.get(b)!=Quest.Stage.NEW)throw new AssertionError("shared progress");
        j.set(b,Quest.Stage.DONE);
        CompoundTag tag=j.m_7176_(new CompoundTag());
        tag.m_128359_("other","bad");
        var restored=Journal.load(tag);
        if(restored.get(a)!=Quest.Stage.HUNT || restored.get(b)!=Quest.Stage.DONE)
            throw new AssertionError("lost progress");
        System.out.println("Journal persisted two separate players");
    }
}
