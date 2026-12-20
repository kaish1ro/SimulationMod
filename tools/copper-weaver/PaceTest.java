package copperweaver;

import copperweaver.Anatomy.V;
import static copperweaver.RigTest.*;
import static copperweaver.Combat.Action.*;

public class PaceTest {
    public static void main(String[] args){
        double peak=0;
        for(boolean small:new boolean[]{false,true})for(int id=1;id<=4;id++)for(int fps:new int[]{15,30,60,144}){
            Rig rig=new Rig(small,id);
            double x=0,z=0;
            for(int f=0;f<=fps*12;f++){
                double t=f*20.0/fps,yaw=t<80?.05*t:4+Math.sin(t*.1)*1.55;
                var state=t<175?CHASE:t<184?BITE:t<196?RECOVER:t<218?BROOD:CHASE;
                if(t<175){
                    x-=(small?.145:.235)*Math.sin(yaw)*20/fps;
                    z+=(small?.145:.235)*Math.cos(yaw)*20/fps;
                }
                V pos=new V(x,0,z);
                double age=t<175?t:t<184?t-175:t<196?t-184:t-196;
                double hurt=Math.max(0,10-t%65),death=Math.max(0,t-220);
                rig.update(state,t,age,pos,yaw,small,hurt,death,(a,b)->b);
                V[] tips=rig.feet.clone();
                rig.update(state,t,age,pos,yaw,small,hurt,death,(a,b)->b);
                for(int j=0;j<8;j++){
                    require(rig.feet[j].minus(tips[j]).length()<1e-5,"nondeterministic draw");
                    peak=Math.max(peak,rig.feet[j].length());
                }
                if(f%19==0)Anatomy.live(rig,mesh);
            }
        }
        require(peak<5.2,"overextended leg on tight turn "+peak);
        System.out.println("Gait at 15 to 144 FPS OK, peak reach "+peak);
    }
}
