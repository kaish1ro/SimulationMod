package copperweaver;

import static copperweaver.Combat.Action.*;
import static copperweaver.RigTest.*;
import copperweaver.Anatomy.V;

public class ReleaseTest {
    public static void main(String[] args){
        Rig r=new Rig(false,3);
        r.roof=new V(0,8,0);
        for(int f=-1;f<=88;f++){
            double t=f*.25;
            double d=Suspension.lower(t/22);
            V p=new V(0,(8-Chamber.HEIGHT)*(1-d),0);
            r.update(f<0?REST:DROP,t+10,Math.max(0,t),p,-Math.PI/2,false,0,0,(a,b)->b);
            if(d==0)require(Math.abs(r.heading-Math.PI/2)<1e-6,"feet sliding while still on ceiling");
        }
        require(Math.sin(r.heading)<-.995,"must face the player by landing");
        System.out.println("Opposite approach and fixed ceiling grip OK");
    }
}
