package copperweaver;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import java.util.*;

import static copperweaver.Combat.Action.*;

// All hit decisions are made by the server. The renderer only follows the current pose.
final class Fight {
    private final Goliath boss;
    private final List<Broodling> children=new ArrayList<>();
    private Vec3 home,aim,launch;
    private double floor;
    private Combat timers=new Combat();
    private Combat.Action state=REST;
    private int time,age,absent,wait,stalled,climbTicks;
    private boolean resume,returning;
    private ServerPlayer locked;

    Fight(Goliath boss){this.boss=boss;}
    private ServerLevel level(){return (ServerLevel)boss.m_9236_();}
    boolean active(){return state!=REST && state!=RETURN;}
    boolean inside(Entity e){
        if(home==null || e.m_9236_()!=boss.m_9236_())return false;
        return Chamber.inside(e.m_20185_()-home.f_82479_,e.m_20186_()-floor-8,
                e.m_20189_()-home.f_82481_);
    }
    void webAt(Vec3 impact,Vec3 previous){
        if(!active() || !boss.m_6084_() || !ForgeEventFactory.getMobGriefingEvent(level(),boss))return;
        // A wall hit can fall exactly on the boundary of a solid block.
        for(Vec3 point:new Vec3[]{impact,previous}){
            BlockPos cell=BlockPos.m_274561_(point.f_82479_,floor+.001,point.f_82481_);
            Vec3 center=Vec3.m_82539_(cell);
            BlockPos base=cell.m_7495_();
            if(Chamber.trap(center.f_82479_-home.f_82479_,center.f_82481_-home.f_82481_,
                    level().m_8055_(cell).m_60795_(),
                    level().m_8055_(base).m_60783_(level(),base,Direction.UP))){
                level().m_46597_(cell,Blocks.f_50033_.m_49966_());
                return;
            }
        }
    }
    boolean valid(ServerPlayer p){
        return p!=null && Combat.canFight(p.m_6084_() && !p.m_213877_(),inside(p),
                p.m_7500_() || p.m_5833_() || p.m_150110_().f_35934_,level().m_46791_()==Difficulty.PEACEFUL);
    }
    ServerPlayer nearest(Mob from){
        ServerPlayer best=null;
        double distance=Double.MAX_VALUE;
        for(var p:level().m_6907_()){
            if(!valid(p))continue;
            double d=from.m_20280_(p);
            if(d<distance && from.m_142582_(p)){best=p;distance=d;}
        }
        return best;
    }
    static float bearing(Mob spider,Vec3 to){
        return Combat.aimYaw(spider.m_146908_(),to.f_82479_,to.f_82481_);
    }
    void save(CompoundTag tag){
        if(home==null)return;
        tag.m_128347_("NestX",home.f_82479_);
        tag.m_128347_("NestY",home.f_82480_);
        tag.m_128347_("NestZ",home.f_82481_);
        tag.m_128347_("FloorY",floor);
        tag.m_128379_("Fighting",active() || resume);
        tag.m_128379_("Returning",state==RETURN || returning);
    }
    void load(CompoundTag tag){
        if(!tag.m_128441_("NestY"))return;
        home=new Vec3(tag.m_128459_("NestX"),tag.m_128459_("NestY"),tag.m_128459_("NestZ"));
        floor=tag.m_128459_("FloorY");
        syncNest();
        resume=tag.m_128471_("Fighting");
        returning=tag.m_128471_("Returning");
    }
    private void syncNest(){
        boss.grounded(floor==home.f_82480_);
        if(floor!=home.f_82480_)boss.setRoof(home.f_82479_,home.f_82480_,home.f_82481_);
    }
    private boolean blocks(AABB box){
        return level().m_186434_(boss,box).iterator().hasNext();
    }
    private void begin(Combat.Action next){
        if(next==RETURN){
            launch=boss.m_20182_();
            climbTicks=Math.max(29,(int)Math.ceil(home.m_82546_(launch).m_82553_()*2.9));
        }
        state=next;
        age=0;
        boss.pose(next);
    }
    private void recover(int ticks){
        wait=ticks;locked=null;
        begin(RECOVER);
    }
    private void move(Vec3 goal,double speed){
        Vec3 delta=goal.m_82546_(boss.m_20182_());
        if(delta.m_82553_()>speed)delta=delta.m_82541_().m_82490_(speed);
        boss.m_6478_(MoverType.SELF,delta);
    }
    private Vec3 landing(Vec3 pos){
        return new Vec3(home.f_82479_+Combat.clampX(pos.f_82479_-home.f_82479_),floor,
                home.f_82481_+Combat.clampZ(pos.f_82481_-home.f_82481_));
    }
    private void ring(Vec3 center,int count){
        for(int i=0;i<count;i++){
            double angle=i*2*Math.PI/count;
            level().m_8767_(ParticleTypes.f_123797_,center.f_82479_+Combat.RADIUS*Math.cos(angle),
                center.f_82480_+.15,center.f_82481_+Combat.RADIUS*Math.sin(angle),1,0,0,0,.01);
        }
    }
    private void splash(){
        boss.m_5496_(SoundEvents.f_11913_,.65f,.75f);
        var pos=boss.m_20182_();
        level().m_8767_(ParticleTypes.f_123796_,pos.f_82479_,pos.f_82480_+.22,pos.f_82481_,45,1.15,.1,1.15,.055);
        for(ServerPlayer p:level().m_6907_()){
            if(!valid(p) || !boss.m_142582_(p))continue;
            var delta=pos.m_82546_(p.m_20182_());
            if(delta.m_165924_()<=Combat.RADIUS && Math.abs(delta.f_82480_)<1.65
                    && p.m_6469_(boss.m_269291_().m_269333_(boss),10)){
                p.m_147240_(.72,delta.f_82479_,delta.f_82481_);
            }
        }
    }
    private void hatch(){
        int added=0;
        for(int i=0;i<10 && added<2 && children.size()<Combat.LIMIT;i++){
            double angle=(i*3+time)*Math.PI/5;
            Vec3 point=boss.m_20182_().m_82520_(2.3*Math.cos(angle),.05,2.3*Math.sin(angle));
            var child=CopperWeaver.YOUNG.get().m_20615_(level());
            if(child==null)break;
            child.m_146884_(point);
            if(!inside(child) || !level().m_45756_(child,child.m_20191_())
                    || !blocks(child.m_20191_().m_82386_(0,-.15,0)))continue;
            child.mother=boss;
            if(level().m_7967_(child)){
                children.add(child);added++;
                level().m_8767_(ParticleTypes.f_123759_,point.f_82479_,point.f_82480_+.2,point.f_82481_,12,.18,.1,.18,.04);
            }
        }
    }
    void cleanup(){
        for(var young:children)young.m_146870_();
        children.clear();
        locked=null;
    }

    void tick(){
        if(home==null){
            home=boss.m_20182_();
            // Older saves have no nest tag. Also support a manual summon at ground level.
            floor=blocks(boss.m_20191_().m_82386_(0,-.08,0))?home.f_82480_:home.f_82480_+Chamber.HEIGHT-8;
            syncNest();
        }
        if(!boss.m_6084_()){cleanup();return;}
        if(resume || returning){
            // Do not replay a free landing hit, a wind-up or a second drop on reload.
            begin(Suspension.restore(returning,resume,Math.abs(boss.m_20186_()-floor)<.08));
            resume=returning=false;
        }
        if(state==RETURN){
            double progress=Suspension.haul(++age/(double)climbTicks);
            move(launch.m_165921_(home,progress),.82);
            if(boss.m_20238_(home)<.0025 || age>=100){
                if(!blocks(boss.m_20191_().m_82383_(home.m_82546_(boss.m_20182_()))))boss.m_146884_(home);
                begin(REST);
            }
            return;
        }
        // Gravity is disabled for the tether. Finish a shortened fall vertically
        // even during recovery or when the target is no longer visible.
        if(state!=REST && !Combat.inMotion(state)){
            double dy=Combat.settle(boss.m_20186_()-floor);
            if(dy<0)boss.m_6478_(MoverType.SELF,new Vec3(0,dy,0));
        }
        var target=nearest(boss);
        if(target==null){
            if(state==REST && boss.m_20238_(home)<.01)return;
            if(Combat.ending(++absent,level().m_46791_()==Difficulty.PEACEFUL)){
                cleanup();begin(RETURN);
                return;
            }
            if(state==REST || state==CHASE)return;
            if(!Combat.inMotion(state) && state!=RECOVER)recover(8);
        }else absent=0;
        if(state==REST){
            time=0;stalled=0;timers=new Combat();
            boss.m_5496_(SoundEvents.f_12432_,1.5f,.55f);
            launch=boss.m_20182_();
            begin(DROP);
        }
        time++;age++;
        Vec3 to=target==null?Vec3.f_82478_:target.m_20182_().m_82546_(boss.m_20182_());
        if(target!=null && (state==DROP || state==CHASE))boss.m_146922_(bearing(boss,to));
        switch(state){
            case DROP -> {
                double f=Suspension.lower(age/22.0);
                move(new Vec3(launch.f_82479_,launch.f_82480_+(floor-launch.f_82480_)*f,launch.f_82481_),1);
                if(age>=22){
                    boss.m_5496_(SoundEvents.f_12388_,1,.58f);
                    recover(9);
                }
            }
            case CHASE -> {
                children.removeIf(c->!c.m_6084_() || c.m_213877_());
                double distance=to.m_165924_();
                if(distance<=Combat.REACH)stalled=0;
                var next=timers.choose(time,distance,children.size(),
                        stalled>=12 || Math.abs(to.f_82480_)>=2.1);
                if(next==CHASE){
                    if(distance>2.25){
                        Vec3 before=boss.m_20182_();
                        move(landing(target.m_20182_()),.235);
                        stalled=boss.m_20238_(before)<.001?stalled+1:0;
                        if(time%7==0)boss.m_5496_(SoundEvents.f_12435_,.7f,.67f);
                    }
                }else{
                    stalled=0;
                    locked=target;
                    aim=next==WEB?target.m_20182_().m_82520_(0,.9,0):landing(target.m_20182_());
                    begin(next);
                    boss.m_5496_(next==WEB?SoundEvents.f_11966_:SoundEvents.f_12432_,1,next==BROOD?1.6f:next==LEAP?.55f:1.05f);
                }
            }
            case BITE -> {
                if(age>=9){
                    boss.m_5496_(SoundEvents.f_12317_,1,.77f);
                    if(valid(locked) && boss.m_142582_(locked)){
                        var d=locked.m_20182_().m_82546_(boss.m_20182_());
                        if(d.m_165924_()<=Combat.REACH && Math.abs(d.f_82480_)<2.1
                                && Math.cos(Math.toRadians(bearing(boss,d)-boss.m_146908_()))>=0)
                            locked.m_6469_(boss.m_269291_().m_269333_(boss),7);
                    }
                    recover(12);
                }
            }
            case WEB -> {
                if(age>=14){
                    if(valid(locked)){
                        level().m_7967_(new Silk(level(),boss,aim));
                        boss.m_5496_(SoundEvents.f_11877_,1,.64f);
                    }
                    recover(12);
                }
            }
            case LEAP -> {
                if(age%4==1)ring(aim,16);
                if(age>=18){
                    launch=boss.m_20182_();
                    boss.m_5496_(SoundEvents.f_12387_,1,.65f);
                    begin(AIR);
                }
            }
            case AIR -> {
                var point=launch.m_165921_(aim,(double)age/Combat.FLIGHT).m_82520_(0,Combat.arc(age),0);
                move(point,1.2);
                if(age>=Combat.FLIGHT){
                    if(Math.abs(boss.m_20186_()-floor)<.35)splash();
                    recover(24);
                }
            }
            case BROOD -> {
                if(age%3==0)level().m_8767_(ParticleTypes.f_123796_,boss.m_20185_(),boss.m_20186_()+.45,
                        boss.m_20189_(),6,.85,.2,.85,.01);
                if(age>=22){hatch();recover(14);}
            }
            case RECOVER -> {if(age>=wait)begin(CHASE);}
            default -> {}
        }
    }
}
