package copperweaver;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import copperweaver.Anatomy.V;
import java.util.WeakHashMap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=CopperWeaver.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class WeaverRenderer<T extends Mob> extends EntityRenderer<T> {
    private static final ResourceLocation HIDE=new ResourceLocation(CopperWeaver.ID,"textures/entity/goliath.png");
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(CopperWeaver.TYPE.get(),WeaverRenderer<Goliath>::new);
        event.registerEntityRenderer(CopperWeaver.YOUNG.get(),WeaverRenderer<Broodling>::new);
        event.registerEntityRenderer(CopperWeaver.SILK.get(),SilkRenderer::new);
    }
    public WeaverRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public ResourceLocation m_5478_(T spider){return HIDE;}
    private final WeakHashMap<Mob,Rig> poses=new WeakHashMap<>();
    private static V vector(Vec3 v){return new V(v.f_82479_,v.f_82480_,v.f_82481_);}
    private static Vec3 point(V v){return new Vec3(v.x(),v.y(),v.z());}
    private static BlockHitResult trace(Mob spider,V from,V to){
        return spider.m_9236_().m_45547_(new ClipContext(point(from),point(to),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,spider));
    }
    private static V place(Mob spider,V origin,V target,double scale){
        V lift=new V(0,scale*1.12,0);
        var wall=trace(spider,origin.plus(lift),target.plus(lift));
        if(wall.m_6662_()!=HitResult.Type.MISS){
            V limit=vector(wall.m_82450_()).minus(lift);
            target=limit.toward(origin,.055);
        }
        var floor=trace(spider,target.plus(lift),target.minus(lift));
        return floor.m_6662_()==HitResult.Type.MISS?target:vector(floor.m_82450_());
    }
    @Override public void m_7392_(T spider,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light){
        Goliath g=spider instanceof Goliath giant?giant:null;
        boolean small=g==null;
        Combat.Action state;
        double age;
        if(small){
            double strike=((Broodling)spider).strikeAge(partial);
            state=strike<2?Combat.Action.BITE:strike<6?Combat.Action.RECOVER:Combat.Action.CHASE;
            age=strike<2?strike*4.5:(strike-2)*1.75;
        }else{
            state=g.action();
            age=g.age()+partial;
        }
        Rig rig=poses.computeIfAbsent(spider,m->new Rig(small,m.m_19879_()));
        double scale=rig.scale;
        V pos=vector(spider.m_20318_(partial));
        rig.roof=small?null:g.roof().map(p->vector(Vec3.m_82539_(p))).orElse(null);
        rig.update(state,spider.f_19797_+(double)partial,age,pos,
                Math.toRadians(small?((Broodling)spider).attackYaw():g.attackYaw()),small || g.onFloor(),Math.max(0,spider.f_20916_-partial),
                spider.f_20919_>0?spider.f_20919_+partial:0,(origin,target)->place(spider,origin,target,scale));
        Suspension pose=new Suspension(rig);
        var matrix=stack.m_85850_();
        // Sampled light at the centre of the ceiling is almost black between lanterns.
        // Preserve sky light and set a minimum only on this creature, never in the world.
        int shellLight=(light & 0xffff0000) | Math.max(light & 0xffff,11<<4);
        var vertices=buffers.m_6299_(RenderType.m_110458_(HIDE));
        int overlay=OverlayTexture.m_118090_(0,spider.f_20916_>0 || spider.f_20919_>0);
        Anatomy.Mesh emit=(p,n,u,v,tint,eye)->{
            vertices.m_252986_(matrix.m_252922_(),(float)(p.x()*scale),(float)(p.y()*scale),(float)(p.z()*scale))
                .m_6122_(tint>>16,(tint>>8)&255,tint&255,255)
                .m_7421_(eye?.95f:u,eye?.05f:v).m_86008_(overlay).m_85969_(eye?0xf000f0:shellLight)
                .m_252939_(matrix.m_252943_(),(float)n.x(),(float)n.y(),(float)n.z()).m_5752_();
        };
        Anatomy.live(rig,(p,n,u,v,tint,eye)->emit.vertex(pose.point(p),pose.normal(n),u,v,tint,eye));
        if(rig.silk>.001 && spider.f_20919_==0){
            V root=pose.point(Anatomy.silkRoot(rig));
            V roof=rig.roof.minus(pos);
            V a=state==Combat.Action.DROP?roof.toward(root,rig.silk):root;
            V b=state==Combat.Action.DROP?roof:root.toward(roof,rig.silk);
            Suspension.thread(a,b,rig.time,emit);
        }
        super.m_7392_(spider,yaw,partial,stack,buffers,light);
    }
    private static final class SilkRenderer extends EntityRenderer<Silk> {
        SilkRenderer(EntityRendererProvider.Context context){super(context);}
        @Override public ResourceLocation m_5478_(Silk silk){return HIDE;}
        @Override public void m_7392_(Silk silk,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light){
            V speed=vector(silk.m_20184_());
            V axis=speed.length()<.0001?new V(1,0,0):speed.unit();
            V right=axis.cross(Math.abs(axis.y())>.98?new V(1,0,0):new V(0,1,0)).unit();
            V up=right.cross(axis);
            var matrix=stack.m_85850_();
            var vertices=buffers.m_6299_(RenderType.m_110458_(HIDE));
            Web.draw(silk.f_19797_+partial,(p,n,u,v,tint,eye)->{
                V pt=axis.times(p.x()).plus(up.times(p.y())).plus(right.times(p.z()));
                V normal=axis.times(n.x()).plus(up.times(n.y())).plus(right.times(n.z()));
                vertices.m_252986_(matrix.m_252922_(),(float)pt.x(),(float)pt.y(),(float)pt.z())
                    .m_6122_(tint>>16,(tint>>8)&255,tint&255,255)
                    .m_7421_(u,v).m_86008_(OverlayTexture.m_118090_(0,false)).m_85969_(0xf000f0)
                    .m_252939_(matrix.m_252943_(),(float)normal.x(),(float)normal.y(),(float)normal.z()).m_5752_();
            });
            super.m_7392_(silk,yaw,partial,stack,buffers,light);
        }
    }
}
