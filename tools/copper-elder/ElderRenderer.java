package copperelder;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import copperelder.Costume.Bone;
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
        var screen=net.minecraft.client.Minecraft.m_91087_().f_91080_;
        Story page=screen instanceof Dialogue d && d.panel.id()==e.m_19879_()?d.page:null;
        var cue=e.motion.sample(page,age);
        float strength=e.m_20159_()?0:Math.min(1,e.f_267362_.m_267711_(dt)*4);
        float phase=e.f_267362_.m_267590_(dt)*Motion.PHASE_PER_UNIT;
        var left=Motion.step(phase,strength,-1);
        var right=Motion.step(phase,strength,1);
        pose.m_85836_();
        pose.m_85841_(Costume.HORIZONTAL_SCALE,Costume.SCALE,Costume.HORIZONTAL_SCALE);
        pose.m_252781_(Axis.f_252436_.m_252977_(-body));
        leg(pose,v,light,left,-1);
        leg(pose,v,light,right,1);

        // Weight transfer and a small counter-rotation of the shoulders.
        float sway=.31f*strength*(float)Math.cos(phase);
        pose.m_85837_(sway,15+Math.min(left.offset(),right.offset())*.78,0);
        pose.m_252781_(Axis.f_252529_.m_252977_(cue.bow()+strength*2));
        pose.m_252781_(Axis.f_252436_.m_252977_(right.swing()*.23f));
        pose.m_85837_(0,-15,0);
        drawBone(pose,v,light,Bone.TORSO);
        pose.m_85836_();
        pivotX(pose,24,-3,3*strength+Math.abs(right.swing())*.35f+.5f*breath-cue.bow()*.6f);
        drawBone(pose,v,light,Bone.CLOAK);
        pose.m_85849_();
        arm(pose,v,light,-1,left.swing(),breath,cue);
        arm(pose,v,light,1,right.swing(),breath,cue);

        pose.m_85837_(0,25.9+.08*breath,0);
        float yawDelta=Mth.m_14177_(body-head)+cue.glance()-right.swing()*.16f;
        pose.m_252781_(Axis.f_252436_.m_252977_(Math.max(-53,Math.min(53,yawDelta))));
        pose.m_252781_(Axis.f_252403_.m_252977_(cue.tilt()));
        float nod=page==null?breath:1.55f*(float)Math.sin(age*.27);
        pose.m_252781_(Axis.f_252529_.m_252977_(Math.max(-23,Math.min(22,pitch+cue.nod()+nod))));
        pose.m_85837_(0,-25.9,0);
        for(var b:Costume.rig.get(Bone.HEAD)){
            if(b.part()==Costume.Part.EYES && blink || b.part()==Costume.Part.LIDS && !blink)continue;
            boolean talking=b.part()==Costume.Part.BEARD && page!=null;
            if(talking){
                pose.m_85836_();
                pose.m_85837_(0,-.055*(1+Math.sin(age*.83)),0);
            }
            draw(pose.m_85850_(),v,b,light);
            if(talking)pose.m_85849_();
        }
        pose.m_85849_();
        super.m_7392_(e,yaw,dt,pose,buffers,light);
    }

    private static void pivotX(PoseStack pose,double y,double z,float angle){
        pose.m_85837_(0,y,z);
        pose.m_252781_(Axis.f_252529_.m_252977_(angle));
        pose.m_85837_(0,-y,-z);
    }

    private static void leg(PoseStack pose,VertexConsumer v,int light,Motion.Step step,int side){
        boolean left=side<0;
        double z=left?.52:-.38;
        pose.m_85836_();
        pose.m_85837_(0,step.offset(),0);
        pivotX(pose,15,z,step.hip());
        drawBone(pose,v,light,left?Bone.LEFT_THIGH:Bone.RIGHT_THIGH);
        pivotX(pose,9,z,step.knee());
        drawBone(pose,v,light,left?Bone.LEFT_SHIN:Bone.RIGHT_SHIN);
        pivotX(pose,0,z,step.ankle());
        drawBone(pose,v,light,left?Bone.LEFT_BOOT:Bone.RIGHT_BOOT);
        pose.m_85849_();
    }

    private static void arm(PoseStack pose,VertexConsumer v,int light,int side,float swing,float breath,Motion.Pose cue){
        boolean left=side<0;
        double x=side*Costume.SHOULDER;
        float reach=left?cue.book()*.42f:cue.reach();
        float bend=left?cue.book()*.58f:cue.elbow();
        float out=left?cue.book()*.08f:cue.out();
        pose.m_85836_();
        pose.m_85837_(x,23.7+.07*breath,0);
        pose.m_252781_(Axis.f_252403_.m_252977_(side*(1.65f+.35f*breath+out)));
        pose.m_252781_(Axis.f_252529_.m_252977_((left?-5:2)+.9f*breath+swing*(left?.55f:.82f)-reach));
        pose.m_85837_(-x,-23.7,0);
        drawBone(pose,v,light,left?Bone.LEFT_ARM:Bone.RIGHT_ARM);
        pose.m_85837_(x,18,.24);
        pose.m_252781_(Axis.f_252436_.m_252977_(left?cue.book()*.31f:cue.turn()));
        pose.m_252781_(Axis.f_252529_.m_252977_(-bend));
        pose.m_85837_(-x,-18,-.24);
        drawBone(pose,v,light,left?Bone.LEFT_FOREARM:Bone.RIGHT_FOREARM);
        if(left){
            // Counter-rotate at the grip so the reader sees the cover as the elbow bends.
            pose.m_85837_(Costume.GRIP,12.42,1.44);
            pose.m_252781_(Axis.f_252529_.m_252977_(cue.book()*.92f-swing*.3f));
            pose.m_252781_(Axis.f_252403_.m_252977_(-9+cue.book()*.10f));
            pose.m_252781_(Axis.f_252436_.m_252977_(23-cue.book()*.48f));
            pose.m_85837_(-Costume.GRIP,-12.42,-1.44);
            drawBone(pose,v,light,Bone.BOOK);
        }
        pose.m_85849_();
    }

    private static void drawBone(PoseStack pose,VertexConsumer v,int light,Bone bone){
        for(var b:Costume.rig.get(bone))draw(pose.m_85850_(),v,b,light);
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
