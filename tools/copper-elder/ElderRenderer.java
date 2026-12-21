package copperelder;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=CopperElder.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class ElderRenderer extends EntityRenderer<Elder> {
    private static final ResourceLocation CLOTH=new ResourceLocation(CopperElder.ID,"textures/entity/weave.png");
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(CopperElder.TYPE.get(),ElderRenderer::new);
    }
    public ElderRenderer(EntityRendererProvider.Context context){super(context);f_114477_=.39f;}
    @Override public ResourceLocation m_5478_(Elder e){return CLOTH;}
    @Override public void m_7392_(Elder e,float yaw,float dt,PoseStack pose,MultiBufferSource buffers,int light){
        var v=buffers.m_6299_(RenderType.m_110458_(CLOTH));
        float body=Mth.m_14189_(dt,e.f_20884_,e.f_20883_);
        float head=Mth.m_14189_(dt,e.f_20886_,e.f_20885_);
        float pitch=e.f_19860_+(e.m_146909_()-e.f_19860_)*dt;
        float age=e.f_19797_+dt;
        float breath=(float)Math.sin(age*.105);
        boolean blink=(age+e.m_19879_()%37)%87<3;
        boolean talk=net.minecraft.client.Minecraft.m_91087_().f_91080_ instanceof Dialogue d && d.panel.id()==e.m_19879_();
        pose.m_85836_();
        pose.m_85841_(Costume.HORIZONTAL_SCALE,Costume.SCALE,Costume.HORIZONTAL_SCALE);
        pose.m_252781_(Axis.f_252436_.m_252977_(-body));
        for(var part:Costume.Part.values()){
            if(part==Costume.Part.EYES && blink || part==Costume.Part.LIDS && !blink)continue;
            pose.m_85836_();
            if(part==Costume.Part.BOOK || part==Costume.Part.LEFT || part==Costume.Part.RIGHT){
                // The ledger follows the wrist even while the shoulders rise.
                int side=part==Costume.Part.RIGHT?1:-1;
                pose.m_85837_(side*Costume.SHOULDER,23.7+.07*breath,0);
                pose.m_252781_(Axis.f_252403_.m_252977_(side*(1.65f+.35f*breath)));
                pose.m_252781_(Axis.f_252529_.m_252977_((side<0?-5:2)+.9f*breath));
                pose.m_85837_(-side*Costume.SHOULDER,-23.7,0);
                if(part==Costume.Part.BOOK){
                    pose.m_85837_(Costume.GRIP,12.42,1.44);
                    pose.m_252781_(Axis.f_252403_.m_252977_(-9));
                    pose.m_252781_(Axis.f_252436_.m_252977_(23));
                    pose.m_85837_(-Costume.GRIP,-12.42,-1.44);
                }
            } else if(part!=Costume.Part.COAT){
                pose.m_85837_(0,25.9+.08*breath,0);
                pose.m_252781_(Axis.f_252436_.m_252977_(Math.max(-46,Math.min(46,Mth.m_14177_(body-head)))));
                pose.m_252781_(Axis.f_252529_.m_252977_(Math.max(-16,Math.min(14,pitch))+
                    (talk?1.8f*(float)Math.sin(age*.27):breath)));
                pose.m_85837_(0,-25.9,0);
                if(part==Costume.Part.BEARD && talk)pose.m_85837_(0,-.055*(1+Math.sin(age*.83)),0);
            }
            for(var b:Costume.boxes)if(b.part()==part)draw(pose.m_85850_(),v,b,light);
            pose.m_85849_();
        }
        pose.m_85849_();
        super.m_7392_(e,yaw,dt,pose,buffers,light);
    }
    // A material tile repeats in model units so small metalwork stays crisp.
    private static final int[][] FACES={
        {0,0,1,4,5,7,6},{0,0,-1,1,0,2,3},{1,0,0,5,1,3,7},
        {-1,0,0,0,4,6,2},{0,1,0,6,7,3,2},{0,-1,0,0,1,5,4}};
    private static void draw(PoseStack.Pose matrix,VertexConsumer v,Costume.Box b,int light){
        float x=(float)(b.x()-b.w()/2), y=(float)b.y(), z=(float)(b.z()-b.d()/2);
        float w=(float)b.w(),h=(float)b.h(),d=(float)b.d();
        float u0=Math.abs(x*3+y)%24/64f,v0=Math.abs(y*5+z)%24/64f;
        for(var f:FACES){
            float du=(f[0]!=0?d:w)/32f, dv=(f[1]!=0?d:h)/32f;
            int c=b.rgb();
            for(int i=0;i<4;i++){
                int k=f[i+3];
                v.m_252986_(matrix.m_252922_(),x+(k&1)*w,y+((k>>1)&1)*h,z+((k>>2)&1)*d)
                    .m_6122_(c>>16,(c>>8)&255,c&255,255)
                    .m_7421_(u0+(i==1||i==2?du:0),v0+(i<2?dv:0))
                    .m_86008_(OverlayTexture.f_118083_).m_85969_(light)
                    .m_252939_(matrix.m_252943_(),f[0],f[1],f[2]).m_5752_();
            }
        }
    }
}
