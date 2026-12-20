package copperweaver;

import copperweaver.Anatomy.V;
import static java.lang.Math.*;

// The body rolls around its centre while the abdomen points up the dragline.
final class Suspension {
    private static final double H=Chamber.HEIGHT*.5;
    private final double c,s,cp,sp,cy,sy;
    Suspension(Rig pose){
        double angle=PI*pose.flip;
        double lift=pose.suspended*(.65+.055*sin(pose.time*.81));
        c=cos(angle);s=sin(angle);cp=cos(lift);sp=sin(lift);
        cy=cos(pose.heading);sy=sin(pose.heading);
    }
    V transform(V p,double h){
        double y=(p.y()+h)*c-p.z()*s;
        double z=(p.y()+h)*s+p.z()*c;
        double x=p.x()*cp-y*sp;
        return new V(x*sy+z*cy,h+y*cp+p.x()*sp,z*sy-x*cy);
    }
    V point(V p){return transform(p,H);}
    V normal(V p){return transform(p,0);}
    static Combat.Action restore(boolean returning,boolean fighting,boolean onFloor){
        if(returning || (fighting && !onFloor))return Combat.Action.RETURN;
        return fighting?Combat.Action.CHASE:Combat.Action.REST;
    }
    static double lower(double progress){
        // Let go in stages, then brake on the silk before contact.
        return Rig.ease((progress-.09)/.91);
    }
    static double haul(double progress){
        double t=Rig.clamp(progress);
        return Rig.ease(t-.018*sin(6*PI*t));
    }
    static void thread(V start,V roof,double ticks,Anatomy.Mesh mesh){
        V delta=roof.minus(start);
        if(delta.length()<.07)return;
        V side=delta.cross(abs(delta.unit().y())>.98?new V(1,0,0):new V(0,1,0)).unit();
        V across=delta.unit().cross(side);
        Anatomy silk=new Anatomy((p,n,u,v,color,e)->mesh.vertex(p,n,.95f,.05f,color,true));
        double width=min(1,delta.length()*.65);
        for(int strand=-1;strand<=1;strand++){
            V prev=start;
            for(int i=1;i<=12;i++){
                double f=i/12.,a=ticks*.45+f*PI*3;
                double spread=width*strand*(.035*sin(PI*f)+.23*pow(f,9));
                V pt=start.toward(roof,f).plus(side.times(spread*cos(a)*(1-f)+spread*f))
                        .plus(across.times(spread*sin(a)*(1-f)+.027*sin(PI*f)*sin(a*.5)*width));
                double radius=(strand==0?.019:.009)*width;
                silk.limb(prev,pt,radius,radius,strand==0?0xe3ded1:0xadb7bf);
                prev=pt;
            }
        }
    }
}
