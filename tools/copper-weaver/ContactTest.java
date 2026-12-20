package copperweaver;

import copperweaver.Anatomy.V;
import static copperweaver.Combat.Action.*;
import static copperweaver.RigTest.*;

public class ContactTest {
    public static void main(String[] args){
        Rig r=new Rig(false,2);
        // Client interpolation can keep a falling entity above the floor after the server hit.
        for(int f=0;f<40;f++){
            double t=f*.25;
            V pos=new V(0,Math.max(0,1.5-.5*t),0);
            r.update(f==0?AIR:RECOVER,t,f==0?15.75:t-.25,pos,Math.PI/2,false,0,0,
                (o,p)->p.y()>1.12?p:new V(p.x(),0,p.z()));
            if(t>=4)for(V foot:r.feet)require(Math.abs(foot.y())<.001,"late landing left a floating foot");
        }
        try{
            Class.forName("copperweaver.Broodling",false,ContactTest.class.getClassLoader())
                .getDeclaredMethod("m_7822_",byte.class);
        }catch(ReflectiveOperationException e){throw new AssertionError("missing client bite signal",e);}
        System.out.println("Interpolated landing and bite event hook OK");
    }
}
