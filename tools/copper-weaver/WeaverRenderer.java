package copperweaver;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=CopperWeaver.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class WeaverRenderer extends EntityRenderer<Goliath> {
    private static final ResourceLocation HIDE=new ResourceLocation(CopperWeaver.ID,"textures/entity/goliath.png");
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(CopperWeaver.TYPE.get(),WeaverRenderer::new);
    }
    public WeaverRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public ResourceLocation m_5478_(Goliath spider){return HIDE;}
    @Override public void m_7392_(Goliath spider,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light){
        var matrix=stack.m_85850_();
        // Sampled light at the centre of the ceiling is almost black between lanterns.
        // Preserve sky light and set a minimum only on this creature, never in the world.
        int shellLight=(light & 0xffff0000) | Math.max(light & 0xffff,11<<4);
        var vertices=buffers.m_6299_(RenderType.m_110458_(HIDE));
        int overlay=OverlayTexture.m_118090_(0,spider.f_20916_>0 || spider.f_20919_>0);
        Anatomy.draw(spider.f_19797_+partial,(p,n,u,v,tint,eye)->{
            vertices.m_252986_(matrix.m_252922_(),(float)p.x(),(float)p.y()+Chamber.HEIGHT,(float)p.z())
                .m_6122_(tint>>16,(tint>>8)&255,tint&255,255)
                .m_7421_(eye?.95f:u,eye?.05f:v).m_86008_(overlay).m_85969_(eye?0xf000f0:shellLight)
                .m_252939_(matrix.m_252943_(),(float)n.x(),(float)n.y(),(float)n.z()).m_5752_();
        });
        super.m_7392_(spider,yaw,partial,stack,buffers,light);
    }
}
