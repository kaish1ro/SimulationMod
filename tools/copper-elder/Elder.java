package copperelder;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class Elder extends Mob {
    BlockPos home;
    final Motion motion=new Motion();

    Elder(EntityType<? extends Elder> type, Level level){
        super(type,level);
        m_21530_();
        m_20331_(true);
    }
    @Override protected void m_8099_(){
        f_21345_.m_25352_(1,new LookAtPlayerGoal(this,Player.class,7,1));
        f_21345_.m_25352_(2,new Pace(this));
    }
    @Override protected void m_8024_(){
        super.m_8024_();
        if(home==null && m_20096_() && !m_20159_())
            home=BlockPos.m_274561_(m_20185_(),m_20186_()+.5,m_20189_());
    }
    @Override protected PathNavigation m_6037_(Level level){
        return new GroundPathNavigation(this,level){
            // A changed obstacle invalidates the walk. Only Pace can approve a fresh path.
            @Override public void m_26569_(){m_26573_();}
        };
    }
    @Override public void m_7380_(CompoundTag data){
        super.m_7380_(data);
        if(home!=null)data.m_128356_("ElderHome",home.m_121878_());
    }
    @Override public void m_7378_(CompoundTag data){
        super.m_7378_(data);
        home=data.m_128441_("ElderHome")?BlockPos.m_122022_(data.m_128454_("ElderHome")):null;
    }
    @Override public boolean m_6573_(Player player){return false;}
    @Override protected InteractionResult m_6071_(Player player,InteractionHand hand){
        if(player instanceof ServerPlayer p && accessible(p)){
            m_21573_().m_26573_();
            CopperElder.open(p,this);
        }
        return InteractionResult.m_19078_(m_9236_().f_46443_);
    }
    boolean accessible(ServerPlayer p){
        return Quest.allowed(p.m_20280_(this),p.m_142582_(this),
            m_6084_() && p.m_6084_() && !p.m_5833_() && p.m_9236_()==m_9236_());
    }
}
