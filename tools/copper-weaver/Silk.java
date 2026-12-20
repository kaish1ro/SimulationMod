package copperweaver;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

public final class Silk extends ThrowableItemProjectile {
    public Silk(EntityType<? extends Silk> type,Level level){super(type,level);}
    Silk(ServerLevel level,Goliath boss,Vec3 target){
        super(CopperWeaver.SILK.get(),boss,level);
        m_6034_(boss.m_20185_(),boss.m_20186_()+1.3,boss.m_20189_());
        Vec3 aim=target.m_82546_(m_20182_());
        m_6686_(aim.f_82479_,aim.f_82480_,aim.f_82481_,.79f,0);
    }
    @Override protected Item m_7881_(){return Items.f_41863_;}
    @Override protected float m_7139_(){return 0;}
    @Override protected boolean m_5603_(Entity entity){
        return entity instanceof ServerPlayer p && m_19749_() instanceof Goliath boss
                && boss.fight.valid(p) && super.m_5603_(entity);
    }
    @Override public void m_8119_(){
        if(m_9236_() instanceof ServerLevel level){
            if(!(m_19749_() instanceof Goliath boss) || !boss.m_6084_()
                    || !boss.fight.inside(this) || !boss.fight.active()){
                m_146870_();return;
            }
            if(f_19797_>45){
                boss.fight.webAt(m_20182_(),m_20182_());
                m_146870_();return;
            }
            level.m_8767_(ParticleTypes.f_123796_,m_20185_(),m_20186_(),m_20189_(),2,.065,.065,.065,.006);
        }
        Vec3 previous=m_20182_();
        super.m_8119_();
        if(!m_213877_() && m_9236_() instanceof ServerLevel && m_19749_() instanceof Goliath boss
                && !boss.fight.inside(this)){
            boss.fight.webAt(previous,previous);
            m_146870_();
        }
    }
    @Override protected void m_6532_(HitResult hit){
        if(!(m_9236_() instanceof ServerLevel level))return;
        if(hit instanceof EntityHitResult contact && contact.m_82443_() instanceof ServerPlayer p
                && m_19749_() instanceof Goliath boss && boss.fight.valid(p)
                && p.m_6469_(m_269291_().m_269299_(this,boss),3)){
            p.m_7292_(new MobEffectInstance(MobEffects.f_19597_,55,3));
        }
        var point=hit.m_82450_();
        if(m_19749_() instanceof Goliath owner){
            Vec3 landing=hit instanceof EntityHitResult contact?contact.m_82443_().m_20182_():point;
            owner.fight.webAt(landing,m_20182_());
        }
        level.m_8767_(ParticleTypes.f_123796_,point.f_82479_,point.f_82480_,point.f_82481_,18,.3,.5,.3,.04);
        m_5496_(SoundEvents.f_11967_,1,.78f);
        m_146870_();
    }
}
