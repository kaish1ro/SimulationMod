package com.eternity.simulation.village;

public final class VergeSlotTest {
    public static void main(String[] args) {
        // North edge at -1863 -550. Four columns expose a much deeper cavity.
        check(new int[]{64,64,51,51,51,51,63,63},3,64);
        check(new int[]{63,63,48,63,63},2,63);
        check(new int[]{72,72,60,72,72},2,72);
        check(new int[]{78,78,53,77,77},2,78);
        check(new int[]{78,78,74,73,72,71,70,69,68},2,74);
        check(new int[]{80,80,70,70,70,70,70,70,70,80,80},5,70);
        check(new int[]{80,80,70,70,70,87,87},3,70);
        check(new int[]{80,80,44,80,80},2,44);
        check(new int[]{80,80,78,80,80},2,78);
        check(new int[]{80,80,64,Integer.MIN_VALUE,80,80},2,64);
        check(new int[]{75,80,65,80,75},2,65);
        check(new int[]{80,80,40,50,50,40,80,80},3,50);
        int[] dry={80,80,50,50,50,50,80,80};
        var row=(java.util.function.IntUnaryOperator)(d -> d < -3 || d > 4 ? Integer.MIN_VALUE : dry[d+3]);
        for(int blocked=-1;blocked<=2;blocked++){
            int wet=blocked;
            if(VergeRelief.span(row,(offset,target)->offset!=wet)!=null)
                throw new AssertionError("partial roof at offset "+wet);
        }
        if(VergeRelief.span(row,(offset,target)->true)==null)throw new AssertionError("dry slot");
        // X=-1870, Z=-550. The west edge is a verified roof laid across Z.
        int[] narrow = {50,63,51,63,62};
        var gap = (java.util.function.IntUnaryOperator)(d -> d < -2 || d > 2 ? Integer.MIN_VALUE : narrow[d+2]);
        if (VergeRelief.span(gap, (d, h) -> true, d -> d == -1) == null
                || VergeRelief.span(gap, (d, h) -> true, d -> false) != null)
            throw new AssertionError("roof supported on cross axis");
        int[] h = new int[121];
        for (int i = 0; i < h.length; i++) h[i] = i / 11 < 5 ? 83 : 71;
        int[] slope = VergeRelief.plan(h, 11, i -> true);
        if (slope[49] - slope[60] > 3) throw new AssertionError("12-block seam near 1692 -267");
        if (!java.util.Arrays.equals(h, VergeRelief.plan(h, 11, i -> false)))
            throw new AssertionError("untouched cliff");
        System.out.println("Dry slots, open valleys, narrow spires and unknown banks OK");
    }
    static void check(int[] row,int x,int expected){
        int got=VergeRelief.slot(d -> x+d<0 || x+d>=row.length ? Integer.MIN_VALUE : row[x+d]);
        if(got!=expected)throw new AssertionError(java.util.Arrays.toString(row)+" got "+got);
    }
}
