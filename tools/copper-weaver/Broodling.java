package copperweaver;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

// Temporary, owner-bound summons. No ambient spawn, loot or persistence.
public final class Broodling extends Mob {
    private static final EntityDataAccessor<Float> FACING=SynchedEntityData.m_135353_(Broodling.class,EntityDataSerializers.f_135029_);
    @Override protected void m_8097_(){
        super.m_8097_();
        f_19804_.m_135372_(FACING,90f);
    }
    float attackYaw(){return f_19804_.m_135370_(FACING);}
    Goliath mother;
    private int nextBite=14;
    private static final byte STRIKE=71;
    private int strikeTime=-100;
    @Override public void m_7822_(byte event){
        if(event==STRIKE)strikeTime=f_19797_;
        else super.m_7822_(event);
    }
    double strikeAge(float partial){return f_19797_-strikeTime+partial;}

    public Broodling(EntityType<? extends Broodling> type,Level level){
        super(type,level);
        m_21557_(true);
    }
    // Ignore both existing mine webs and silk left by the boss, like a vanilla spider.
    @Override public void m_7601_(net.minecraft.world.level.block.state.BlockState state,Vec3 speed){
        if(!state.m_60713_(net.minecraft.world.level.block.Blocks.f_50033_))super.m_7601_(state,speed);
    }
    @Override public MobType m_6336_(){return MobType.f_21642_;}
    @Override protected SoundEvent m_7975_(DamageSource d){return SoundEvents.f_12434_;}
    @Override protected SoundEvent m_5592_(){return SoundEvents.f_12433_;}
    @Override public void m_8119_(){
        super.m_8119_();
        if(!(m_9236_() instanceof ServerLevel) || !m_6084_())return;
        if(mother==null || !mother.m_6084_() || mother.m_213877_() || !mother.fight.active()
                || !mother.fight.inside(this) || f_19797_>=500){m_146870_();return;}
        var p=mother.fight.nearest(this);
        if(p==null)return;
        Vec3 to=p.m_20182_().m_82546_(m_20182_());
        double dist=to.m_165924_();
        m_146922_(Fight.bearing(this,to));
        f_19804_.m_135381_(FACING,m_146908_());
        if(dist>1.0){
            double speed=.145/dist;
            m_6478_(MoverType.SELF,new Vec3(to.f_82479_*speed,0,to.f_82481_*speed));
        }
        if(dist<=1.35 && Math.abs(to.f_82480_)<1.6 && f_19797_>=nextBite && m_142582_(p)){
            nextBite=f_19797_+28;
            m_9236_().m_7605_(this,STRIKE);
            m_5496_(SoundEvents.f_12432_,.45f,1.65f);
            p.m_6469_(m_269291_().m_269333_(this),2);
        }
    }
}
