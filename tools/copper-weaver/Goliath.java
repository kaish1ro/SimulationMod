package copperweaver;

import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.HashSet;
import java.util.Set;

public final class Goliath extends Mob {
    private static final EntityDataAccessor<Integer> ACTION=SynchedEntityData.m_135353_(Goliath.class,EntityDataSerializers.f_135028_);
    private static final EntityDataAccessor<Integer> START=SynchedEntityData.m_135353_(Goliath.class,EntityDataSerializers.f_135028_);
    private static final EntityDataAccessor<Boolean> FLOOR=SynchedEntityData.m_135353_(Goliath.class,EntityDataSerializers.f_135035_);
    private static final EntityDataAccessor<Float> FACING=SynchedEntityData.m_135353_(Goliath.class,EntityDataSerializers.f_135029_);
    private static final EntityDataAccessor<Optional<BlockPos>> ROOF=SynchedEntityData.m_135353_(Goliath.class,EntityDataSerializers.f_135039_);
    void setRoof(double x,double y,double z){f_19804_.m_135381_(ROOF,Optional.of(BlockPos.m_274561_(x,y+Chamber.HEIGHT+.001,z)));}
    Optional<BlockPos> roof(){return f_19804_.m_135370_(ROOF);}
    float attackYaw(){return f_19804_.m_135370_(FACING);}
    final Fight fight=new Fight(this);
    @Override protected void m_8097_(){
        super.m_8097_();
        f_19804_.m_135372_(ROOF,Optional.empty());
        f_19804_.m_135372_(FACING,90f);
        f_19804_.m_135372_(ACTION,0);
        f_19804_.m_135372_(START,0);
        f_19804_.m_135372_(FLOOR,false);
    }
    void pose(Combat.Action act){
        f_19804_.m_135381_(START,(int)m_9236_().m_46467_());
        f_19804_.m_135381_(ACTION,act.ordinal());
    }
    void grounded(boolean grounded){f_19804_.m_135381_(FLOOR,grounded);}
    boolean onFloor(){return f_19804_.m_135370_(FLOOR);}
    Combat.Action action(){return Combat.Action.values()[f_19804_.m_135370_(ACTION)];}
    int age(){return Math.max(0,(int)m_9236_().m_46467_()-f_19804_.m_135370_(START));}
    private final ServerBossEvent bar = new ServerBossEvent(Component.m_237115_("entity.copperweaver.goliath"),
            BossEvent.BossBarColor.RED,BossEvent.BossBarOverlay.PROGRESS);
    private final Set<ServerPlayer> tracking=new HashSet<>();

    Goliath(EntityType<? extends Goliath> type,Level level) {
        super(type,level);
        anchor();
    }
    private void anchor(){
        m_21530_(); // persistent
        m_21557_(true); // no AI
        m_20242_(true); // no gravity
    }
    @Override public void m_7378_(CompoundTag tag){
        super.m_7378_(tag);
        fight.load(tag);
        anchor(); // /summon also reads a tag, even when no flags are specified
    }
    @Override public void m_7380_(CompoundTag tag){super.m_7380_(tag);fight.save(tag);}
    @Override public boolean m_142535_(float d,float f,DamageSource src){return false;}
    @Override protected SoundEvent m_7975_(DamageSource src){return SoundEvents.f_12434_;}
    @Override protected SoundEvent m_5592_(){return SoundEvents.f_12433_;}
    @Override public void m_6667_(DamageSource src){
        super.m_6667_(src);
        if(!m_6084_()){fight.cleanup();bar.m_7706_();}
    }
    @Override public AABB m_6921_(){
        // Render the legs even when the much smaller body hitbox is off-screen.
        AABB body=m_20191_().m_82377_(3.5,2.7,3.5);
        return action()==Combat.Action.DROP || action()==Combat.Action.RETURN ? includeRoof(body):body;
    }
    private AABB includeRoof(AABB body){
        return roof().map(anchor->body.m_82367_(new AABB(anchor))).orElse(body);
    }
    // Ignore both existing mine webs and silk left by the boss, like a vanilla spider.
    @Override public void m_7601_(net.minecraft.world.level.block.state.BlockState state,Vec3 speed){
        if(!state.m_60713_(net.minecraft.world.level.block.Blocks.f_50033_))super.m_7601_(state,speed);
    }
    @Override public MobType m_6336_(){return MobType.f_21642_;}
    @Override public boolean m_7327_(Entity other){return false;} // never deal contact damage
    @Override public boolean m_6094_(){return false;}
    @Override public boolean m_6063_(){return false;}
    @Override protected void m_6138_(){}
    @Override public void m_7023_(Vec3 motion){m_20256_(Vec3.f_82478_);}
    @Override public void m_6457_(ServerPlayer player){
        super.m_6457_(player);
        tracking.add(player);
    }
    @Override public void m_6452_(ServerPlayer player){
        super.m_6452_(player);
        tracking.remove(player);
        bar.m_6539_(player);
    }
    @Override public void m_8119_(){
        super.m_8119_();
        if(m_9236_().m_5776_())return;
        fight.tick();
        // Vanilla mob rotation can still point along the last saved heading on re-entry.
        f_19804_.m_135381_(FACING,m_146908_());
        if(tracking.isEmpty())return;
        bar.m_142711_(Math.min(1,Math.max(0,m_21223_()/m_21233_())));
        for(var p:tracking) {
            if(m_6084_() && p.m_6084_() && fight.inside(p))bar.m_6543_(p);
            else bar.m_6539_(p);
        }
    }
}
