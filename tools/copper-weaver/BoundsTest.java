package copperweaver;

// Check all eight supports individually. A single tapered tip can produce several vertices.
public final class BoundsTest {
    public static void main(String[] args) throws Exception {
        var mob=Class.forName("copperweaver.Goliath",false,BoundsTest.class.getClassLoader());
        int missing=0;
        for(String method:new String[]{"m_6921_","m_7378_"}) {
            if(java.util.Arrays.stream(mob.getDeclaredMethods()).noneMatch(m->m.getName().equals(method))){
                System.err.println("Missing render bounds or NBT override: "+method);
                missing++;
            }
        }
        if(missing!=0)throw new AssertionError("missing lifecycle hooks");
        for(int edge:new int[]{-5,5}){
            if(Chamber.fits((x,y,z)->y==0 && x!=edge?1:0))throw new AssertionError("ceiling edge "+edge);
        }
        for(int frame=0;frame<200;frame++){
            var tips=new java.util.HashSet<Integer>();
            Anatomy.draw(frame,(p,n,u,v,color,eye)->{
                if(p.y()>=0)tips.add((int)Math.round(p.x())*10+(int)Math.signum(p.z()));
                if(Math.abs(p.x())>3.8 || Math.abs(p.z())>3.3)throw new AssertionError("out of view bounds");
            });
            if(tips.size()!=8)throw new AssertionError("contact points: "+tips);
        }
        System.out.println("Bounds and lifecycle hooks OK");
    }
}
