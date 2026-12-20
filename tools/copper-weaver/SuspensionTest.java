package copperweaver;
import static copperweaver.RigTest.*;
import static copperweaver.Combat.Action.*;
import copperweaver.Anatomy.V;

public class SuspensionTest {
    public static void main(String[] args){
        for(boolean up:new boolean[]{false,true}){
            Rig rig=new Rig(false,77);
            V anchor=new V(0,8,0);
            rig.roof=anchor;
            int ticks=up?34:22;
            V previous=null;
            double last=up?1:0;
            for(int i=0;i<=ticks*4;i++){
                double age=i*.25;
                double h=up?Suspension.haul(age/ticks):1-Suspension.lower(age/ticks);
                V pos=new V(up?7*(1-h):0,(8-Chamber.HEIGHT)*h,0);
                rig.update(up?RETURN:DROP,age,age,pos,Math.PI/2,false,0,0,(a,b)->b);
                require((rig.flip-last)*(up?-1:1)>=-1e-5,"reversed roll");
                last=rig.flip;
                var pose=new Suspension(rig);
                V toe=pose.point(rig.feet[0]).plus(pos);
                if(previous!=null)require(toe.minus(previous).length()<.65,"jump in attachment");
                previous=toe;
                var end=pose.point(Anatomy.silkRoot(rig));
                if(i==ticks*2){
                    require(end.y()>2,"spinnerets must lift toward the anchor");
                    vertices=0;
                    Suspension.thread(end,anchor.minus(pos),age,mesh);
                    require(vertices>128,"missing silk");
                }
                Anatomy.live(rig,(p,n,u,v,c,e)->{
                    double y=pose.point(p).y()+pos.y();
                    if(!(y>=-.05 && y<=8.05))throw new AssertionError("surface clipping "+age+" "+y);
                });
            }
            require(Math.abs(last-(up?0:1))<1e-6,"wrong orientation");
        }
        System.out.println("Descent, ascent, roof and floor clearances OK");
    }
}
