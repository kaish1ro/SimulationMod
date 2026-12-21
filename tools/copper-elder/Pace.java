package copperelder;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.Path;

/** Short, level, reversible walks. No player tracking or teleportation. */
final class Pace extends Goal {
    // Keep the original .7 movement attribute of both existing and newly summoned elders.
    static final double NAV_SPEED=.125;
    // On ordinary ground the movement attribute enters both forward input and acceleration.
    // Convert the desired blocks/tick (base * NAV_SPEED) to a navigation multiplier.
    static double groundModifier(double base){
        return Math.sqrt(NAV_SPEED*(1-.6*.91)/(.98*base));
    }
    private final Elder elder;
    private int nextTry=60, deadline;
    private Path path;

    Pace(Elder elder){
        this.elder=elder;
        m_7021_(EnumSet.of(Flag.MOVE));
    }
    static boolean within(int dx,int dz){return dx*dx+dz*dz<=9;}
    static boolean mayWalk(double distance){return distance>4.35;}
    private boolean free(){
        if(!elder.m_20096_() || elder.m_20069_() || elder.m_20159_() || elder.m_21523_())return false;
        var player=elder.m_9236_().m_45930_(elder,5);
        return player==null || mayWalk(Math.sqrt(elder.m_20280_(player)));
    }
    private boolean plan(BlockPos goal){
        BlockPos home=elder.home;
        var level=elder.m_9236_();
        if(!level.m_7726_().m_5563_(goal.m_123341_()>>4,goal.m_123343_()>>4))return false;
        if(level.m_45924_(goal.m_123341_()+.5,goal.m_123342_(),goal.m_123343_()+.5,4.35,false)!=null)return false;
        Path candidate=elder.m_21573_().m_7864_(goal,0);
        if(candidate==null || !candidate.m_77403_() || candidate.m_77398_()>6)return false;
        for(int i=0;i<candidate.m_77398_();i++){
            var n=candidate.m_77375_(i);
            if(n.f_77272_!=home.m_123342_() || n.f_77282_!=BlockPathTypes.WALKABLE || n.f_77281_>0
                || !within(n.f_77271_-home.m_123341_(),n.f_77273_-home.m_123343_()))return false;
        }
        path=candidate;
        return true;
    }
    @Override public boolean m_8036_(){
        if(elder.f_19797_<nextTry)return false;
        nextTry=elder.f_19797_+20;
        if(elder.home==null || !free())return false;
        var here=BlockPos.m_274561_(elder.m_20185_(),elder.m_20186_()+.5,elder.m_20189_());
        nextTry+=60;
        if(!here.equals(elder.home))return plan(elder.home);
        int start=elder.m_217043_().m_188503_(4);
        for(int i=0;i<4;i++){
            int dir=(start+i)%4;
            int dx=dir==0?1:dir==2?-1:0, dz=dir==1?1:dir==3?-1:0;
            if(plan(here.m_7918_(3*dx,0,3*dz)) || plan(here.m_7918_(2*dx,0,2*dz)))return true;
        }
        return false;
    }
    @Override public void m_8056_(){
        deadline=elder.f_19797_+90;
        elder.m_21573_().m_26536_(path,groundModifier(.7));
    }
    @Override public boolean m_8045_(){
        return elder.f_19797_<deadline && !elder.m_21573_().m_26571_() && free();
    }
    @Override public void m_8041_(){
        elder.m_21573_().m_26573_();
        path=null;
        nextTry=elder.f_19797_+65+elder.m_217043_().m_188503_(65);
    }
}
