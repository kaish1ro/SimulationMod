package com.eternity.simulation.village;
import java.util.Arrays;
public class VergeContourTest {
 public static void main(String[] args) {
    int w=33,p=16*w+16;
    int[] h=new int[w*w];
    double[] d=new double[h.length];
    Arrays.fill(d,15);
    for(int delta:new int[]{-1,1}){
        Arrays.fill(h,72);
        h[p]=h[p+1]=72+delta;
        int[] plan=VergeBand.plan(h,w,d,i->true);
        if(plan[p]!=72 || plan[p+1]!=72)throw new AssertionError("small uneven patch "+delta);
        if(VergeBand.plan(h,w,d,i->i!=p)[p]!=h[p])throw new AssertionError("protected");
    }
    for(int i=0;i<h.length;i++)h[i]=60+i%w/3;
    h[p]--;h[p+w]++;
    int[] a=VergeBand.plan(h,w,d,i->true);
    if(a[p]!=65 || a[p+w]!=65)throw new AssertionError("ragged terrace");
    Arrays.fill(h,71);
    for(int j:new int[]{p+1,p-1,p+w,p-w})h[j]=72;
    int[] isolated=VergeBand.plan(h,w,d,i->i==p);
    if(isolated[p]!=72)throw new AssertionError("depression between four fixed banks");
    if(VergeBand.DEPTH<5 || VergeBand.DEPTH>12)throw new AssertionError("cover depth");
 }
}
