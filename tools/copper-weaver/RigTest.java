package copperweaver;

import copperweaver.Anatomy.V;
import static copperweaver.Combat.Action.*;

public class RigTest {
    static final V ZERO=new V(0,0,0);
    static void require(boolean ok,String reason){ if(!ok)throw new AssertionError(reason); }
    static int vertices;
    static final Anatomy.Mesh mesh=(p,n,u,v,c,l)->{
        require(Double.isFinite(p.length()) && Math.abs(n.length()-1)<.001,"invalid animated geometry");
        vertices++;
    };
    static void frame(Rig rig,Combat.Action action,double t,double age,double x){
        rig.update(action,t,age,new V(x,0,0),Math.PI/2,false,0,0,(origin,target)->target);
    }
    public static void main(String[] args){
        Rig rig=new Rig(false,0);
        int steps=0,contacts=0;
        V[] last=new V[8];
        for(int f=0;f<400;f++){
            double t=f*.25,x=-.235*Math.min(65,t);
            frame(rig,CHASE,t,t,x);
            int down=0;
            for(int j=0;j<8;j++){
                V tip=rig.feet[j],world=new V(tip.x()+x,-tip.y(),-tip.z());
                if(Math.abs(tip.y())<.0001){
                    down++;
                    if(last[j]!=null){
                        require(world.minus(last[j]).length()<.001,"skating during stance");
                        contacts++;
                    }
                    last[j]=world;
                }else{
                    if(tip.y()<-.2)steps|=1<<j;
                    last[j]=null;
                }
            }
            require(down>=3,"no support");
            if(t>80)require(down==8,"walking in place");
            if(f%4==0)Anatomy.live(rig,mesh);
        }
        require(steps==255 && contacts>900,"all eight legs should lift and plant");
        frame(rig,LEAP,101,13,0);
        double crouch=rig.offset.y();
        frame(rig,LEAP,106,18,0);
        require(crouch-rig.offset.y()>.45,"missing push off");
        frame(rig,AIR,114,8,0);
        for(V toe:rig.feet)require(toe.y()<-.45,"flight tuck");
        frame(rig,RECOVER,123,1,0);
        require(rig.offset.y()>.2,"landing compression");
        for(var action:Combat.Action.values())for(int i=0;i<48;i++){
            frame(rig,action,130+action.ordinal()*24+i*.5,i*.5,0);
            vertices=0;
            Anatomy.live(rig,mesh);
            require(vertices>3000 && vertices%4==0,"missing pose "+action);
        }
        double[] span=new double[2];
        for(int i=0;i<2;i++){
            int index=i;vertices=0;
            Web.draw(i*6,(p,n,u,v,c,l)->{
                mesh.vertex(p,n,u,v,c,l);
                span[index]=Math.max(span[index],Math.hypot(p.y(),p.z()));
            });
            require(vertices>500 && vertices%4==0,"missing web");
        }
        require(span[1]>span[0]*1.4,"web should unfurl");
        System.out.println("Stance, jump, animated mesh and silk checks OK");
    }
}
