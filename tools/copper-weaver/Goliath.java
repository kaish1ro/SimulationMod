package copperweaver;

import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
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
        anchor(); // /summon also reads a tag, even when no flags are specified
    }
    @Override public AABB m_6921_(){
        // Render the legs even when the much smaller body hitbox is off-screen.
        return m_20191_().m_82377_(2.4,.04,1.9);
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
        if(tracking.isEmpty())return;
        bar.m_142711_(Math.min(1,Math.max(0,m_21223_()/m_21233_())));
        for(var p:tracking) {
            if(m_6084_() && p.m_6084_() && Chamber.inside(p.m_20185_()-m_20185_(),
                    p.m_20186_()-m_20186_()-Chamber.HEIGHT,p.m_20189_()-m_20189_()))bar.m_6543_(p);
            else bar.m_6539_(p);
        }
    }
}
