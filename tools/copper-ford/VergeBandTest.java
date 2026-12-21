package com.eternity.simulation.village;

import java.util.Arrays;

public final class VergeBandTest {
    public static void main(String[] args) {
        final int w = 72;
        int[] ground = new int[w*w];
        double[] distance = new double[w*w];
        Arrays.fill(distance, 12);
        Arrays.fill(ground, 63);
        // North-west of world 12. The opening is wider than a narrow slot and
        // crosses a chunk boundary. Some squares are original cave floor.
        for (int z=20; z<32; z++) for (int x=26; x<43; x++)
            ground[z*w+x] = 38 + (x+z)%14;
        int[] plan = VergeBand.plan(ground, w, distance, i -> true);
        for (int z=20; z<32; z++) for (int x=26; x<43; x++)
            if (plan[z*w+x] != 63) throw new AssertionError("unfilled crater");
        int lock=24*w+33;
        if (VergeBand.plan(ground,w,distance,i -> i!=lock)[lock]!=ground[lock])
            throw new AssertionError("protected");
        for (int z=0;z<w;z++) for (int x=0;x<w;x++) ground[z*w+x]=65+x/3;
        if (!Arrays.equals(ground,VergeBand.plan(ground,w,distance,i -> true)))
            throw new AssertionError("natural grade");
        if (!Arrays.equals(ground,VergeBand.plan(ground,w,distance,i -> i%w>18)))
            throw new AssertionError("natural grade near road");
        if (!VergeBand.enabled(true,false) || VergeBand.enabled(true,true) || VergeBand.enabled(false,false))
            throw new AssertionError("resume in natural mode");
        if (VergeBand.fillStart(50,85)!=51 || VergeBand.fillStart(50,70)!=51)
            throw new AssertionError("unfilled cover");
        for (int z=20;z<33;z++) for (int x=21;x<39;x++) ground[z*w+x]-=12;
        plan=VergeBand.plan(ground,w,distance,i -> true);
        for (int z=18;z<35;z++) for (int x=19;x<41;x++) {
            int i=z*w+x;
            if (Math.abs(plan[i]-65-x/3)>1 || Math.abs(plan[i]-plan[i+1])>1 || Math.abs(plan[i]-plan[i+w])>1)
                throw new AssertionError("bitten slope "+x+","+z+" got "+plan[i]);
        }
        Arrays.fill(ground,63);
        ground[lock]=90;
        if (!Arrays.equals(ground, VergeBand.plan(ground,w,distance,i -> i!=lock)))
            throw new AssertionError("protected tower raised the surrounding meadow");
        for (int i=0;i<ground.length;i++) ground[i]=i%w<30?90:60;
        int[] edge=VergeBand.plan(ground,w,distance,i -> true);
        for (int x=1;x<w;x++)
            if (Math.abs(edge[30*w+x]-edge[30*w+x-1])>1)
                throw new AssertionError("cliff moved to "+x);
        for (int i=0;i<ground.length;i++) ground[i]=63+Math.min(4,Math.abs(i%w-30)/2);
        if (!Arrays.equals(ground,VergeBand.plan(ground,w,distance,i->true)))
            throw new AssertionError("shallow valley under trees was raised");
        Arrays.fill(ground,63);
        for (int i=0;i<ground.length;i++) if (i%w>25 && i%w<41) ground[i]=56;
        int[] limits=new int[ground.length];
        Arrays.fill(limits,100);
        limits[lock]=59;
        int[] limited=VergeBand.plan(ground,w,distance,i->true,limits);
        if (limited[lock]>59 || limited[lock-1]>60 || limited[lock+1]>60)
            throw new AssertionError("ceiling ignored");
        Arrays.fill(limits,150);
        for (int i=0;i<ground.length;i++) ground[i]=i%w<30?63:80;
        int[] besideRoad=VergeBand.plan(ground,w,distance,i->i%w>24,limits);
        if (besideRoad[lock-9]!=63 || besideRoad[lock-8]>64 || besideRoad[lock-7]>65)
            throw new AssertionError("raised wall beside road");
        // Tip of a wider ridge at X=72 Z=150 on seed 4641719834836015906.
        // Low canopy on the valley side must not detach the last high column.
        for (int i=0;i<ground.length;i++) {
            int x=i%w,z=i/w;
            ground[i]=(x<=30 && z<=30 || x==30 && z==31)?89:76;
            limits[i]=ground[i]==76?76:153;
        }
        int[] ridge=VergeBand.plan(ground,w,distance,i->true,limits);
        if (ridge[30*w+30]-ridge[31*w+30]>1) throw new AssertionError("ridge tip cut");
        Arrays.fill(distance,40);
        if (!Arrays.equals(ground,VergeBand.plan(ground,w,distance,i -> true)))
            throw new AssertionError("outer edge");
        for (int d=0; d<40; d++)
            if (VergeBand.weight(d) < VergeBand.weight(d+1)) throw new AssertionError("fade");
        if (VergeBand.weight(24)!=1 || VergeBand.weight(40)!=0) throw new AssertionError("radius");
        for (String id : new String[]{"minecraft:dripstone_block","create:ochrum","minecraft:tuff",
                "minecraft:deepslate","minecraft:grass"})
            if (!VergeBand.buriedNatural(id)) throw new AssertionError("gap below "+id);
        for (String id : new String[]{"minecraft:chest","minecraft:stone_bricks","create:cut_ochrum",
                "minecraft:water","minecraft:lava","minecraft:barrel","minecraft:oak_planks"})
            if (VergeBand.buriedNatural(id)) throw new AssertionError("unsafe "+id);
        System.out.println("Continuous band: crater, slope, protection and outer fade OK");
    }
}
