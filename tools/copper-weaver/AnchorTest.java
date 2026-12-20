package copperweaver;

import static copperweaver.Combat.Action.*;
import static copperweaver.RigTest.require;

public class AnchorTest {
    public static void main(String[] args) throws Exception{
        require(Suspension.restore(true,false,true)==RETURN,"lost the line when leaving the floor");
        require(Suspension.restore(true,false,false)==RETURN,"lost the line in air");
        require(Suspension.restore(false,true,false)==RETURN,"attack reload in air");
        require(Suspension.restore(false,true,true)==CHASE,"normal floor reload");
        require(Suspension.restore(false,false,false)==REST,"idle reload");
        Class<?> boss=Class.forName("copperweaver.Goliath",false,AnchorTest.class.getClassLoader());
        require(java.util.Arrays.stream(boss.getDeclaredMethods()).anyMatch(m->m.getName().equals("includeRoof")),
                "missing dragline bounds");
        System.out.println("Nest recovery and visibility hook OK");
    }
}
