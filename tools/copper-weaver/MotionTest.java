package copperweaver;

// Catch invalid normals during the moving poses, which don't appear in the idle test.
public final class MotionTest {
    public static void main(String[] args){
        for(int i=0;i<100;i++){
            double t=i/99.0;
            check(i,false,1,0,0,0);
            check(i,false,0,t,0,0);
            check(i,false,0,0,t,0);
            check(i,false,0,0,0,t);
            check(i,true,1,0,0,0);
        }
        System.out.println("Motion checks OK");
    }
    private static void check(int i,boolean small,double stride,double fold,double bite,double crouch){
        int[] count={0};
        Anatomy.animated(i,(p,n,u,v,c,eye)->{
            if(!Double.isFinite(p.length()+n.length()) || Math.abs(n.length()-1)>.001)
                throw new AssertionError("bad vertex "+p);
            if(p.y()>.01 || p.y()<-2.38 || Math.hypot(p.x(),p.z())>4.8)
                throw new AssertionError("bad reach "+p);
            count[0]++;
        },small,stride,fold,bite,crouch);
        if(count[0]==0 || count[0]%4!=0)throw new AssertionError("incomplete mesh");
    }
}
