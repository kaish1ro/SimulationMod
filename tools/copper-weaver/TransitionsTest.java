package copperweaver;

import copperweaver.Anatomy.V;
import static copperweaver.Combat.Action.*;
import static copperweaver.RigTest.*;

public class TransitionsTest {
    static void takeOff(){
        Rig r=new Rig(false,0);
        for(int f=0;f<96;f++){
            double t=f*.25;
            frame(r,t<6?CHASE:LEAP,t,t-6,-.235*Math.min(t,6));
        }
        V[] feet=r.feet.clone();
        frame(r,AIR,24,0,-.235*6);
        for(int j=0;j<8;j++)
            require(r.feet[j].minus(feet[j]).length()<.15,"takeoff pop "+j);
    }
    static void turn(){
        Rig r=new Rig(false,0);
        V[] last=new V[8];
        for(int f=0;f<80;f++){
            double t=f*.25;
            r.update(CHASE,t,t,ZERO,Math.PI/2+t*.23,false,0,0,(o,p)->p);
            double s=Math.sin(r.heading),c=Math.cos(r.heading);
            for(int j=0;j<8;j++){
                V p=r.feet[j];
                V w=new V(p.x()*s-p.z()*c,0,-p.z()*s-p.x()*c);
                if(last[j]!=null && p.y()==0)require(last[j].minus(w).length()<.001,"sliding on pivot");
                last[j]=p.y()==0?w:null;
            }
        }
    }
    static void wall(){
        Rig r=new Rig(false,7);
        r.update(CHASE,1,0,ZERO,Math.PI/2,false,0,0,(o,p)->new V(Math.max(-1.5,p.x()),p.y(),p.z()));
        for(var p:r.feet)require(p.x()>=-1.501,"claw through wall");
    }
    static void broodling(){
        Rig r=new Rig(true,7);
        frame(r,BITE,9,9,0);
        require(r.snap>.8 && r.offset.x()<-.3,"broodling should strike");
    }
    public static void main(String[] args){
        int failures=0;
        for(Runnable test:new Runnable[]{TransitionsTest::takeOff,TransitionsTest::turn,TransitionsTest::wall,TransitionsTest::broodling}){
            try{test.run();}catch(AssertionError e){failures++;System.err.println(e.getMessage());}
        }
        require(failures==0,"transition failures "+failures);
        System.out.println("Turn, wall, takeoff and broodling poses OK");
    }
}
