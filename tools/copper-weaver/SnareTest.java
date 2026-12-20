package copperweaver;

import static copperweaver.RigTest.require;

public class SnareTest {
    public static void main(String[] args) throws Exception {
        ClassLoader loader=SnareTest.class.getClassLoader();
        for(String mob:new String[]{"Goliath","Broodling"}){
            var type=Class.forName("copperweaver."+mob,false,loader);
            require(java.util.Arrays.stream(type.getDeclaredMethods()).anyMatch(m->m.getName().equals("m_7601_")),
                    mob+" gets stuck in webs");
        }
        require(Chamber.trap(0,0,true,true),"open stone floor");
        require(!Chamber.trap(0,0,false,true),"must not overwrite decor");
        require(!Chamber.trap(0,0,true,false),"floating trap");
        require(!Chamber.trap(19,0,true,true) && !Chamber.trap(-17,0,true,true)
                && !Chamber.trap(0,7,true,true),"outside arena");
        double y=2.4;
        for(int i=0;i<5;i++)y+=Combat.settle(y);
        require(Math.abs(y)<1e-6 && Combat.settle(0)==0,"hover after slowed leap");
        require(Combat.settle(-1)==0,"no upward impulses");
        System.out.println("Web immunity, arena bounds and ground recovery OK");
    }
}
