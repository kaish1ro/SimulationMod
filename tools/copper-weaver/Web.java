package copperweaver;

import copperweaver.Anatomy.V;
import static java.lang.Math.*;

// Flight is along +X. The rim lags behind the knot, then opens under tension.
final class Web {
    private static final int SPOKES=9;
    private static V rib(int i,double t,double scale){
        double a=i*(2*PI/SPOKES)+t*.31+.1*sin(i*4*PI/SPOKES+t*.39);
        double r=scale*(.19+.35*Rig.ease(t/4.5))*(1+.09*sin(t*.94+i*6*PI/SPOKES));
        return new V(-scale*(.34-.15*Rig.ease(t/5)+.073*cos(t*.81+2*a)),r*cos(a),r*sin(a));
    }
    static void draw(double t,Anatomy.Mesh mesh){
        Anatomy silk=new Anatomy((p,n,u,v,c,e)->mesh.vertex(p,n,.95f,.05f,c,true));
        double size=.126+.017*cos(t*1.4);
        silk.oval(Rig.ZERO,.175,size,size,0xfffce4,true);
        for(int i=0;i<SPOKES;i++){
            V a=rib(i,t,1);
            silk.limb(Rig.ZERO,a,.034,.014,0xfffbe9);
            for(double scale:new double[]{.54,1}){
                V start=a.times(scale),end=rib(i+1,t,scale);
                V mid=start.toward(end,.5).times(.89).plus(new V(-.043,0,0));
                silk.limb(start,mid,.016,.011,0xd1eaf2);
                silk.limb(mid,end,.011,.016,0xfffdf1);
            }
        }
        double length=min(1.85,.14+t*.55);
        for(int i=0;i<3;i++){
            V last=Rig.ZERO;
            for(int j=1;j<=10;j++){
                double f=j*.1,a=t*.56+i*2*PI/3-f*6;
                double r=.19*sin(PI*f)+.06*f;
                V p=new V(-length*f*(1-.14*i),r*cos(a)+.13*f*f*sin(t*.8),r*sin(a));
                silk.limb(last,p,.032-.027*f,.03-.028*f,0xd7e9ff);
                last=p;
            }
        }
    }
}
