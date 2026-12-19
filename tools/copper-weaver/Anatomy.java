package copperweaver;

// Model coordinates relative to the underside of the roof. The entrance is west (-X).
final class Anatomy {
    record V(double x,double y,double z) {
        V plus(V q){return new V(x+q.x,y+q.y,z+q.z);}
        V minus(V q){return new V(x-q.x,y-q.y,z-q.z);}
        V times(double a){return new V(x*a,y*a,z*a);}
        double length(){return Math.sqrt(x*x+y*y+z*z);}
        V unit(){return times(1/length());}
        V cross(V q){return new V(y*q.z-z*q.y,z*q.x-x*q.z,x*q.y-y*q.x);}
        V toward(V q,double t){return plus(q.minus(this).times(t));}
    }
    interface Mesh {
        void vertex(V p,V normal,float u,float v,int tint,boolean eye);
    }

    private static final int BLACK=0x241c22, BARK=0x483338, HAIR=0x66463b,
            RUST=0xa2552c, COPPER=0xdc8942, SILK=0xffd498;
    private static final V X=new V(1,0,0),Y=new V(0,1,0);
    private final Mesh mesh;
    private boolean small;
    private double stride,fold,bite,crouch;
    private Anatomy(Mesh mesh){this.mesh=mesh;}

    // Octagonal cross sections give the limbs a flat, pixel-textured bevel.
    private static final double[] COS={1,.7071,0,-.7071,-1,-.7071,0,.7071};
    private static final double[] SIN={0,.7071,1,.7071,0,-.7071,-1,-.7071};
    private void tube(V a,V b,V r,V s,double ra,double rb,int color,boolean eye) {
        V start=a.plus(r.times(ra)),end=b.plus(r.times(rb));
        for(int i=1;i<=8;i++) {
            V radial=r.times(COS[i%8]).plus(s.times(SIN[i%8]));
            V next=a.plus(radial.times(ra)),far=b.plus(radial.times(rb));
            V n=next.minus(start).cross(end.minus(start)).unit();
            mesh.vertex(start,n,0,0,color,eye);
            mesh.vertex(next,n,.5f,0,color,eye);
            mesh.vertex(far,n,.5f,1,color,eye);
            mesh.vertex(end,n,0,1,color,eye);
            start=next;end=far;
        }
    }
    private void limb(V a,V b,double ra,double rb,int color) {
        V axis=b.minus(a).unit();
        V r=axis.cross(Math.abs(axis.y)>.92?X:Y).unit();
        tube(a,b,r,axis.cross(r),ra,rb,color,false);
    }
    private void oval(V center,double length,double depth,double width,int color,boolean eye) {
        V r=new V(0,depth,0),s=new V(0,0,width);
        double[] sections={-1,-.81,-.38,.22,.7,1};
        double[] sizes={.002,.66,.96,1,.79,.002};
        for(int i=1;i<sections.length;i++)
            tube(center.plus(X.times(length*sections[i-1])),center.plus(X.times(length*sections[i])),
                 r,s,sizes[i-1],sizes[i],color,eye);
    }
    private void joint(V p,double size,int color){oval(p,size,size,size,color,false);}

    // Each leg has a separate hip, elevated knee, ankle and planted claw.
    private static final double[][] LEGS={
        {-.78,-1.96,1.63,-3.04,2.12,-3.51,2.31},
        {-.55,-1.05,2.06,-1.45,2.82,-1.73,3.09},
        {-.25, .46,2.11, 1.05,2.84, 1.36,3.08},
        { .01,1.43,1.80, 2.56,2.22, 3.03,2.47}
    };
    private void leg(int i,int side,double t,double breath) {
        double[] a=LEGS[i];
        double shift=.027*Math.sin(t*.059+side*1.4+i*1.92);
        V hip=new V(a[0],-1.24+breath,side*.35);
        V knee=new V(a[1]+shift,-1.88+shift+.06*(i%2),side*a[2]);
        V coxa=hip.toward(knee,.31).plus(new V(0,.1,0));
        V ankle=new V(a[3],-.62+shift,side*a[4]);
        V foot=new V(a[5],-.083,side*a[6]);
        if(stride>0 || fold>0 || bite>0 || crouch>0 || small){
            // Opposing tetrapods alternate; the planted half moves back under the body.
            double phase=t*(small?.75:.45)+Math.PI*(i+(side==1?1:0));
            double lift=Math.max(0,Math.sin(phase))*stride;
            double step=.46*Math.cos(phase)*stride;
            double reach=1-.29*fold-.08*crouch;
            double rake=i==0?bite:0;
            knee=knee.plus(new V(.26*step-.25*rake,.38*crouch-.2*lift,-side*.28*fold));
            ankle=new V(ankle.x*reach+.7*step-.43*rake,ankle.y-.19*lift-.42*fold-.48*rake,ankle.z*reach);
            foot=new V(foot.x*reach+step-.45*rake,foot.y-.34*lift-.83*fold-.74*rake,foot.z*reach);
        }
        V tip=foot.plus(new V(i<2?-.14:.14,.083,side*.04));
        limb(hip,coxa,.20,.22,BLACK);
        joint(coxa,.215,BARK);
        V band=coxa.toward(knee,.76);
        limb(coxa,band,.223,.17,HAIR);
        limb(band,knee,.178,.157,BLACK);
        joint(knee,.184,RUST);
        V rim=knee.toward(ankle,.15), shin=knee.toward(ankle,.76);
        limb(knee,rim,.173,.168,COPPER);
        limb(rim,shin,.164,.102,BARK);
        limb(shin,ankle,.103,.094,RUST);
        joint(ankle,.102,BLACK);
        limb(ankle,foot,.095,.053,BLACK);
        limb(foot,tip,.057,0,COPPER);
        // Small contrasting guard hairs point back along the shin.
        for(int j=0;!small && j<4;j++){
            V base=knee.toward(ankle,.24+.105*j);
            limb(base.plus(new V(0,-.07,side*.055)),
                 base.plus(new V((i<2?-.12:.12),-.18,side*(.20-.012*j))),.033,.003,HAIR);
        }
    }
    private void body(double t) {
        double breath=.036*Math.sin(t*.081)+crouch*.34-fold*.08+stride*.045*Math.sin(t*.9);
        double y=-1.25+breath;
        for(int side:new int[]{-1,1})for(int i=0;i<4;i++)leg(i,side,t,breath);
        // Distinct abdomen, pedicel and broad prosoma.
        oval(new V(1.05,y+.08,0),1.11,.74-breath*.55,.89-breath*.52,BARK,false);
        oval(new V(.13,y,0),.4,.35,.38,BLACK,false);
        oval(new V(-.52,y-.04,0),.87,.52,.715,HAIR,false);
        oval(new V(-.63,y-.35,0),.665,.28,.54,BLACK,false);
        for(int s:new int[]{-1,1}) {
            // Paired copper chevrons visible looking up from the floor.
            for(int i=0;!small && i<4;i++) {
                double x=.53+.33*i;
                double radius=new double[]{.895,.98,.985,.89}[i];
                V base=new V(x,y+.08-(.74-breath*.55)*radius,s*.065);
                V elbow=new V(x+.14,y+.08-.608*radius,s*.39*radius);
                V end=new V(x+.18,y+.08-.32*radius,s*.746*radius);
                limb(base,elbow,.063,.084,i==1?COPPER:RUST);
                limb(elbow,end,.084,.028,i==1?COPPER:RUST);
            }
            limb(new V(1.86,y+.06,s*.17),new V(2.34,y+.14,s*.24),.135,.032,BLACK);
            for(int i=0;i<3;i++){
                V a=new V(-.94+.307*i,y-.47,s*.32);
                limb(a,a.plus(new V(.16,.20,s*.30)),.055,.086,RUST);
            }
            // Pedipalps flex independently of the fixed legs.
            double twitch=.05*Math.sin(.14*t+s)*Math.pow(Math.cos(.026*t),8);
            V palp=new V(-1.59,y-.32+twitch,s*.91);
            limb(new V(-.92,y,s*.45),palp,.131,.113,BARK);
            joint(palp,.123,COPPER);
            V pad=new V(-1.99+twitch,y+.09,s*.79);
            limb(palp,pad,.113,.076,BLACK);
            joint(pad,.092,HAIR);
            V jaw=new V(-1.32-.15*bite,y-.02,s*(.19+.085*bite));
            oval(jaw,.342,.275,.20,BARK,false);
            V fang=jaw.plus(new V(-.48,.05,0));
            limb(jaw.plus(new V(-.23,0,0)),fang,.126,.078,COPPER);
            limb(fang,fang.plus(new V(-.14,.18,-s*.08)),.08,0,SILK);
            // A row of eyes on the front of the carapace, aimed down the gallery.
            for(int i=0;i<(small?1:4);i++){
                V p=switch(i){
                    case 0 -> new V(-1.32,y-.335,s*.135);
                    case 1 -> new V(-1.229,y-.343,s*.349);
                    case 2 -> new V(-1.12,y-.217,s*.49);
                    default -> new V(-1.054,y-.11,s*.57);
                };
                double size=i==0?.115:i==1?.074:.056;
                joint(p,size*1.32,BLACK);
                V eye=p.plus(new V(-.66*size,-.42*size,.28*s*size));
                oval(eye,size,size,size,0xff5116,true);
                oval(eye.plus(new V(-.69*size,-.35*size,0)),size*.47,size*.47,size*.47,0xffe387,true);
            }
        }
    }
    static void draw(double ticks,Mesh mesh){new Anatomy(mesh).body(ticks);}
    static void animated(double ticks,Mesh mesh,boolean small,double stride,double fold,double bite,double crouch){
        var body=new Anatomy(mesh);
        body.small=small;body.stride=stride;body.fold=fold;body.bite=bite;body.crouch=crouch;
        body.body(ticks);
    }
}
