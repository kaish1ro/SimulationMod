package copperelder;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class Elder extends Mob {
    Elder(EntityType<? extends Elder> type, Level level){
        super(type,level);
        m_21530_();
        m_20331_(true);
    }
    @Override protected void m_8099_(){
        f_21345_.m_25352_(1,new LookAtPlayerGoal(this,Player.class,7,1));
    }
    @Override public boolean m_6573_(Player player){return false;}
    @Override protected InteractionResult m_6071_(Player player,InteractionHand hand){
        if(player instanceof ServerPlayer p && accessible(p)) CopperElder.open(p,this);
        return InteractionResult.m_19078_(m_9236_().f_46443_);
    }
    boolean accessible(ServerPlayer p){
        return Quest.allowed(p.m_20280_(this),p.m_142582_(this),
            m_6084_() && p.m_6084_() && !p.m_5833_() && p.m_9236_()==m_9236_());
    }
}
