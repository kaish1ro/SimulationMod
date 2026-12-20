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

    private static final int BLACK=0x302029, BARK=0x503536, HAIR=0x715044,
            RUST=0x8c533a, COPPER=0xc67b44, SILK=0xffdfa2;
    private static final V X=new V(1,0,0),Y=new V(0,1,0);
    private Mesh mesh;
    private boolean small;
    private Rig rig;
    private double cp,sp,cr,sr,cs,ss;
    private V rotate(V p){
        double x=p.x*cp-p.y*sp, y=p.x*sp+p.y*cp;
        double z=p.z*cr+y*sr;
        return new V(x*cs-z*ss,y*cr-p.z*sr,z*cs+x*ss);
    }
    private V mounted(V p){
        return rotate(p.plus(Y.times(1.25))).minus(Y.times(1.25)).plus(rig.offset);
    }
    Anatomy(Mesh mesh){this.mesh=mesh;}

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
    void limb(V a,V b,double ra,double rb,int color) {
        V axis=b.minus(a).unit();
        V r=axis.cross(Math.abs(axis.y)>.92?X:Y).unit();
        tube(a,b,r,axis.cross(r),ra,rb,color,false);
    }
    void oval(V center,double length,double depth,double width,int color,boolean eye) {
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
    static V toe(int j){
        double[] a=LEGS[j%4];
        return new V(a[5]+(j%4<2?-.14:.14),0,(j<4?-1:1)*(a[6]+.04));
    }
    // Stable roots and direction in the coordinates of each segment. Each cutout
    // carries a small fan of tapering fibres rather than a solid triangular spike.
    private static double hash(int i){
        int n=i*0x45d9f3b;
        n=(n^(n>>>16))*0x45d9f3b;
        return ((n^(n>>>16)) & 0xffff)/65535.;
    }
    private static final int[] FUR={0x422b2e,0x543331,0x6c4337,0x86553d,0x9a694c,0xb88765};
    private void tuft(V root,V out,V along,int seed,double length,double width){
        V tangent=out.cross(along);
        if(tangent.length()<1e-6)return;
        V w=tangent.unit().times(width*(.50+hash(seed+47)*.58));
        V tip=root.plus(out.times(length*(.57+.5*hash(seed+13))))
                .plus(along.times(length*(.42+.76*hash(seed+7))))
                .plus(w.times(.95*hash(seed+17)-.475));
        // Near the joint limit the long guard hairs lie flat against the knee.
        if(seed<5000 && tip.y-Math.abs(w.y)<-2.36)
            tip=new V(tip.x,-2.36+Math.abs(w.y),tip.z);
        V narrow=w.times(.77);
        int shade=(int)(hash(seed)*4.999);
        int base=FUR[Math.max(0,shade-1)],end=FUR[shade+1];
        float u=.53125f+(seed&1)*.171875f;
        mesh.vertex(root.minus(w),out,u,.984375f,base,false);
        mesh.vertex(root.plus(w),out,u+.15625f,.984375f,base,false);
        mesh.vertex(tip.plus(narrow),out,u+.15625f,.015625f,end,false);
        mesh.vertex(tip.minus(narrow),out,u,.015625f,end,false);
    }
    private void brush(V a,V b,double ra,double rb,int count,double len,int seed){
        if(small)return;
        V axis=b.minus(a).unit();
        V r=axis.cross(Math.abs(axis.z())<.96?new V(0,0,1):X).unit();
        V s=axis.cross(r);
        for(int k=0;k<count;k++){
            int id=seed+k;
            double t=(k+.5)/count,angle=k*2.399963+seed;
            V out=r.times(Math.cos(angle)).plus(s.times(Math.sin(angle)));
            V root=a.toward(b,t).plus(out.times(.87*(ra+(rb-ra)*t)));
            tuft(root,out,axis,id,len*(k%9==0?1.4:.83),len*.5);
        }
    }
    private void coat(V center,double length,double depth,double width,int count,int seed){
        if(small)return;
        for(int j=0;j<count;j++){
            double x=2*(j+.5)/count-1,angle=2.399963*j;
            double r=Math.sqrt(1-x*x),y=r*Math.cos(angle),z=r*Math.sin(angle);
            V normal=new V(x/length,y/depth,z/width).unit();
            V root=center.plus(new V(x*length,y*depth,z*width).times(.91));
            V back=X.minus(normal.times(normal.x));
            double lengthScale=(1-.68*Math.max(0,y)*Math.max(0,y))*depth/.74;
            tuft(root,normal,back,seed+j,(j%7==0?.235:.165)*lengthScale,.105*lengthScale);
        }
    }
    private void leg(int i,int side,double t) {
        double[] a=LEGS[i];
        V root=new V(a[0],-1.24,side*.35);
        V high=new V(a[1],-1.88+.06*(i%2),side*a[2]);
        V low=new V(a[3],-.62,side*a[4]);
        V hip=mounted(root);
        V tip=rig.feet[i+(side<0?0:4)];
        V foot=tip.plus(new V(i<2?.14:-.14,-.083,-side*.04));
        double flex=.055*Math.sin(.19*t+i*1.8+side)+.12*rig.fold;
        V ankle=foot.plus(new V(a[3]-a[5],-.537+flex,side*(a[4]-a[6])));
        // Intersect two spheres in the leg's bend plane. A little compliance near
        // full extension prevents knee flips while a claw is still in stance.
        V span=ankle.minus(hip);
        double d=Math.max(.001,span.length());
        V axis=span.times(1/d);
        V pole=new V((i-1.5)*.095,-1,side*(.12+.085*rig.brace+flex));
        V up=axis.cross(pole).cross(axis);
        up=up.length()<1e-6?X:up.unit();
        double upper=high.minus(root).length(),lower=low.minus(high).length();
        double along=Math.max(.22*d,Math.min(.78*d,(upper*upper-lower*lower+d*d)/(2*d)));
        double bend=Math.sqrt(Math.max(.12,upper*upper-along*along));
        V knee=hip.plus(axis.times(along)).plus(up.times(bend));
        knee=new V(knee.x,Math.max(-2.17,knee.y),knee.z);
        V coxa=hip.toward(knee,.31).plus(new V(0,.1,0));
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
        int seed=2000+side*1000+i*200;
        brush(coxa,knee,.22,.162,68,.203,seed);
        brush(knee,ankle,.172,.095,88,.173,seed+70);
        brush(ankle,ankle.toward(foot,.68),.094,.064,24,.102,seed+160);
    }
    private void posture(Rig pose){
        rig=pose;small=rig.small;
        cp=Math.cos(rig.pitch);sp=Math.sin(rig.pitch);
        cr=Math.cos(rig.roll);sr=Math.sin(rig.roll);
        cs=Math.cos(rig.scan);ss=Math.sin(rig.scan);
    }
    private void body(Rig pose) {
        posture(pose);
        double t=rig.time;
        for(int side:new int[]{-1,1})for(int i=0;i<4;i++)leg(i,side,t);
        Mesh out=mesh;
        mesh=(p,n,u,v,c,e)->out.vertex(mounted(p),rotate(n),u,v,c,e);
        double breath=.054*Math.sin(t*.113-.8)-.21*rig.pulse-.065*rig.charge;
        double y=-1.25;
        double bite=rig.snap;
        // Distinct abdomen, pedicel and broad prosoma.
        V abdomen=new V(1.05,y+.08,0);
        oval(abdomen,1.11,.74-breath*.55,.89-breath*.52,BARK,false);
        coat(abdomen,1.11,.74-breath*.55,.89-breath*.52,610,5000);
        oval(new V(.13,y,0),.4,.35,.38,BLACK,false);
        oval(new V(-.52,y-.04,0),.87,.52,.715,HAIR,false);
        oval(new V(-.63,y-.35,0),.665,.28,.54,BLACK,false);
        coat(new V(-.52,y-.04,0),.87,.52,.715,280,6000);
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
            limb(new V(1.86,y+.06,s*.17),new V(2.34,y+.14+breath,s*(.24+.09*rig.pulse)),.135,.032,BLACK);
            for(int i=0;i<3;i++){
                V a=new V(-.94+.307*i,y-.47,s*.32);
                limb(a,a.plus(new V(.16,.20,s*.30)),.055,.086,RUST);
            }
            // Pedipalps flex independently of the fixed legs.
            double twitch=.12*Math.sin(.49*t+s*2)*Math.pow(Math.cos(.061*t+s),6)+.04*Math.sin(.17*t+s);
            double gather=rig.charge*(.7+.3*Math.sin(t*1.8+s));
            V palp=new V(-1.59-.26*bite,y-.32+twitch-.24*rig.gape,s*(.91+.25*rig.gape-.39*gather));
            limb(new V(-.92,y,s*.45),palp,.131,.113,BARK);
            joint(palp,.123,COPPER);
            V pad=new V(-1.99+twitch-.32*bite,y+.09+.09*Math.cos(t*.41+s)-.14*rig.gape,s*(.79+.37*rig.gape-.86*gather));
            limb(palp,pad,.113,.076,BLACK);
            joint(pad,.092,HAIR);
            brush(new V(-.92,y,s*.45),palp,.13,.11,38,.15,6500+s*100);
            brush(palp,pad,.11,.076,27,.13,6800+s*100);
            V jaw=new V(-1.32-.15*bite,y-.02,s*(.19+.14*rig.gape));
            oval(jaw,.342,.275,.20,BARK,false);
            brush(jaw.plus(new V(.12,-.02,0)),jaw.plus(new V(-.27,0,0)),.22,.17,48,.156,7100+s*100);
            V fang=jaw.plus(new V(-.48-.09*bite,.05-.11*rig.gape,s*.19*rig.gape));
            limb(jaw.plus(new V(-.23,0,0)),fang,.144,.104,0x3c2424);
            V curve=fang.plus(new V(-.135-.06*bite,.136+.06*bite,-s*.027));
            limb(fang,curve,.107,.071,0xae7849);
            limb(curve,curve.plus(new V(.113,.294+.09*bite,-s*(.131+.06*bite))),.073,0,SILK);
            V ridge=new V(-1.35,y-.452,s*.067);
            V temple=new V(-1.08,y-.502,s*.392);
            limb(ridge,temple,.069,.089,0x402329);
            brush(ridge,temple,.065,.083,31,.098,8100+s*100);
            // A row of eyes on the front of the carapace, aimed down the gallery.
            for(int i=0;i<(small?1:4);i++){
                V p=switch(i){
                    case 0 -> new V(-1.32,y-.342,s*.101);
                    case 1 -> new V(-1.229,y-.373,s*.288);
                    case 2 -> new V(-1.12,y-.217,s*.49);
                    default -> new V(-1.054,y-.11,s*.57);
                };
                double size=i==0?.084:i==1?.071:.055;
                joint(p,size*1.32,BLACK);
                V eye=p.plus(new V(-.66*size,-.42*size,.28*s*size));
                oval(eye,size,size,size,0x913818,true);
                oval(eye.plus(new V(-.33*size,-.22*size,0)),size*.86,size*.86,size*.86,0x190f15,true);
                oval(eye.plus(new V(-.91*size,-.85*size,-.10*s*size)),size*.215,size*.215,size*.215,0xffc279,true);
            }
        }
        if(rig.charge>.02){
            V knot=new V(-2.02,y+.03,0);
            double size=.205*rig.charge;
            oval(knot,size,size,size,0xfff6df,true);
            for(int i=0;i<6;i++){
                double a=i*Math.PI/3+t*.74;
                V thread=knot.plus(new V(-.1,size*1.55*Math.cos(a),size*1.55*Math.sin(a)));
                limb(thread,knot.plus(new V(.25,0,(i%2==0?.46:-.46))),.02,.008,0xfff9ea);
            }
        }
    }
    static V silkRoot(Rig pose){
        Anatomy spider=new Anatomy(null);
        spider.posture(pose);
        return spider.mounted(new V(2.02,-1.17,0));
    }
    static void live(Rig pose,Mesh mesh){new Anatomy(mesh).body(pose);}
    static void draw(double ticks,Mesh mesh){
        Rig pose=new Rig(false,0);
        pose.update(Combat.Action.REST,ticks,0,Rig.ZERO,Math.PI/2,false,0,0,(o,p)->p);
        live(pose,mesh);
    }
    // Stateless pose samples used by the mesh checks.
    static void animated(double ticks,Mesh mesh,boolean small,double stride,double fold,double bite,double crouch){
        Rig pose=new Rig(small,0);
        pose.time=ticks;pose.fold=fold;pose.snap=bite;pose.brace=crouch;
        pose.offset=new V(-.54*bite,.39*crouch+.04*Math.sin(ticks*.1),.09*stride);
        for(int j=0;j<8;j++){
            double phase=ticks*.61+j*Math.PI+(j>=4?Math.PI:0);
            pose.feet[j]=toe(j).times(1-.32*fold).plus(new V(.53*stride*Math.cos(phase),
                    -.97*fold-.43*stride*Math.max(0,Math.sin(phase)),0));
        }
        live(pose,mesh);
    }
}
