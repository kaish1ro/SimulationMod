package copperweaver;

import static copperweaver.RigTest.*;
import static copperweaver.Combat.Action.*;

public class FacingTest {
    public static void main(String[] args) throws Exception {
        for(double old:new double[]{-48,-90,179}){
            Rig rig=new Rig(false,0);
            for(int f=0;f<=90;f++){
                double t=f*.25;
                rig.update(t==0?REST:DROP,t,t,ZERO,Math.toRadians(t==0?old:90),false,0,0,(a,b)->b);
            }
            require(Math.sin(rig.heading)>.999,"incorrect direction after reload");
        }
        // Both mobs must supply the direction of the server's attack independently of
        // client-side rotation, which can still be the saved facing after a reload.
        for(String mob:new String[]{"Goliath","Broodling"}){
            Class<?> type=Class.forName("copperweaver."+mob,false,FacingTest.class.getClassLoader());
            require(type.getDeclaredMethod("attackYaw").getReturnType()==float.class,"attack angle");
            require(type.getDeclaredField("FACING").getType().getSimpleName().equals("EntityDataAccessor"),"synced facing");
        }
        System.out.println("Reload facing and synced heading hooks OK");
    }
}
