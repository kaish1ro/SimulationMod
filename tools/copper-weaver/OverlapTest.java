package copperweaver;
import static copperweaver.RigTest.require;

public class OverlapTest {
    public static void main(String[] args){
        for(float yaw:new float[]{-90,90,180}){
            require(Combat.aimYaw(yaw,0,0)==yaw,"lost heading directly over trapped player");
            require(Combat.aimYaw(yaw,1e-5,-1e-5)==yaw,"flicker on tiny displacement");
        }
        require(Combat.aimYaw(0,-1,0)==90 && Combat.aimYaw(0,1,0)==-90,"normal pursuit");
    }
}
