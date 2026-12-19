package copperweaver;

import java.util.HashSet;

public final class WeaverTest {
    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        check(Chamber.inside(0,-6,0), "player at floor");
        check(Chamber.inside(17,-7.99,5), "door");
        check(!Chamber.inside(0,1,0) && !Chamber.inside(0,-10,0)
                && !Chamber.inside(0,-7,8) && !Chamber.inside(22,-7,0), "outside room");
        check(Chamber.mayPlace(true,true,false,false), "first visit");
        check(!Chamber.mayPlace(false,true,false,false) && !Chamber.mayPlace(true,false,false,false)
             && !Chamber.mayPlace(true,true,true,false) && !Chamber.mayPlace(true,true,false,true),
             "unfinished, obstructed, visited or occupied");
        check(Chamber.fits((x,y,z) -> y==0?1:0), "solid ceiling");
        check(!Chamber.fits((x,y,z) -> y==0 && x!=2?1:0), "missing support");
        check(!Chamber.fits((x,y,z) -> y==0 || y==-2 && z==3?1:0), "obstruction");
        var initial = new HashSet<String>();
        for (int frame=0;frame<600;frame+=3) {
            var feet = new HashSet<String>();
            double[] range={0,0,0};
            int[] verts={0};
            Anatomy.draw(frame, (p,n,u,v,tint,eye)->{
                check(Double.isFinite(p.x()+p.y()+p.z()+n.x()+n.y()+n.z()),"finite geometry");
                check(Math.abs(p.x())<5.49 && Math.abs(p.z())<=3.30 && p.y()<=0.022 && p.y()>=-Chamber.HEIGHT,
                      "outside ceiling space "+p);
                check(Math.abs(n.length()-1)<.001,"normal");
                if(p.y()>-.004) feet.add(Math.round(p.x()*10)+":"+Math.round(p.z()*10));
                range[0]=Math.max(range[0],Math.abs(p.z()));
                range[1]=Math.min(range[1],p.y());
                if(eye)range[2]++;
                verts[0]++;
            });
            if(frame==0)initial.addAll(feet);
            check(feet.size()>=8 && feet.equals(initial),"stationary feet");
            check(range[0]>2.75 && range[1]<-1.6 && range[2]>0,"scale, depth, eyes");
            check(verts[0]%4==0 && verts[0]<36000,"bounded quad count");
            if(frame==0)System.out.printf("span %.2f, depth %.2f, %d quads%n",range[0]*2,-range[1],verts[0]/4);
        }
        System.out.println("Weaver checks OK");
    }
}
