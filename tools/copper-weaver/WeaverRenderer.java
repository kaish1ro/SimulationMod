package copperweaver;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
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
        event.registerEntityRenderer(CopperWeaver.SILK.get(),ctx->new ThrownItemRenderer<Silk>(ctx,1.7f,true));
    }
    public WeaverRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public ResourceLocation m_5478_(T spider){return HIDE;}
    private static double ramp(double t){return Math.max(0,Math.min(1,t));}
    @Override public void m_7392_(T spider,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light){
        Goliath g=spider instanceof Goliath giant?giant:null;
        boolean small=g==null;
        var state=small?Combat.Action.CHASE:g.action();
        double age=small?0:g.age()+partial;
        double flip=small || g.onFloor()?1:switch(state){
            case REST -> 0;
            case DROP -> ramp((age-8)/11);
            case RETURN -> 1-ramp((age-2)/12);
            default -> 1;
        };
        double fold=state==Combat.Action.AIR?.85:Math.sin(Math.PI*flip);
        double bite=state==Combat.Action.BITE?Math.sin(Math.PI*ramp(age/12)):0;
        double crouch=switch(state){
            case LEAP -> ramp(age/13);
            case BROOD -> .55*Math.abs(Math.sin(age*.38));
            case WEB -> .36*ramp(age/10);
            case RECOVER -> .33*(1-ramp(age/6));
            default -> 0;
        };
        double stride=state==Combat.Action.CHASE?1:0;
        double scale=small?.225:1;
        double heading=Math.toRadians(state==Combat.Action.REST?90:yaw);
        double sin=Math.sin(heading),cos=Math.cos(heading);
        double roll=Math.PI*flip,r=Math.cos(roll),s=Math.sin(roll);
        double h=Chamber.HEIGHT*.5;
        var matrix=stack.m_85850_();
        // Sampled light at the centre of the ceiling is almost black between lanterns.
        // Preserve sky light and set a minimum only on this creature, never in the world.
        int shellLight=(light & 0xffff0000) | Math.max(light & 0xffff,11<<4);
        var vertices=buffers.m_6299_(RenderType.m_110458_(HIDE));
        int overlay=OverlayTexture.m_118090_(0,spider.f_20916_>0 || spider.f_20919_>0);
        Anatomy.animated(spider.f_19797_+partial,(p,n,u,v,tint,eye)->{
            double z=(p.y()+h)*s+p.z()*r, nz=n.y()*s+n.z()*r;
            double y=h+(p.y()+h)*r-p.z()*s;
            vertices.m_252986_(matrix.m_252922_(),(float)((p.x()*sin+z*cos)*scale),(float)(y*scale),(float)((z*sin-p.x()*cos)*scale))
                .m_6122_(tint>>16,(tint>>8)&255,tint&255,255)
                .m_7421_(eye?.95f:u,eye?.05f:v).m_86008_(overlay).m_85969_(eye?0xf000f0:shellLight)
                .m_252939_(matrix.m_252943_(),(float)(n.x()*sin+nz*cos),(float)(n.y()*r-n.z()*s),(float)(nz*sin-n.x()*cos)).m_5752_();
        },small,stride,fold,bite,crouch);
        super.m_7392_(spider,yaw,partial,stack,buffers,light);
    }
}
