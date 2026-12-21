package com.eternity.simulation.village;

import java.util.Arrays;
import java.util.function.IntPredicate;

/** Surface reconstruction on the finished, immutable height survey. */
final class VergeBand {
    static final int INNER = 24, OUTER = 40, DEPTH = 8;
    private static final int VOID = Integer.MIN_VALUE;
    private static final int RADIUS = 10;

    static boolean enabled(boolean natural, boolean classic) {
        return natural && !classic;
    }

    static int fillStart(int y, int target) {
        return Math.min(y+1,target);
    }

    // Natural strata encountered below the old surface. Never extend this
    // to cut stone variants, building materials or arbitrary modded blocks.
    static boolean buriedNatural(String id) {
        return switch (id) {
            case "minecraft:dripstone_block", "minecraft:tuff", "minecraft:deepslate",
                    "minecraft:calcite", "minecraft:grass", "minecraft:tall_grass",
                    "minecraft:fern", "minecraft:large_fern", "minecraft:moss_block",
                    "create:ochrum", "create:asurine", "create:crimsite", "create:veridium",
                    "create:limestone", "create:scoria", "create:scorchia" -> true;
            default -> false;
        };
    }

    static double weight(double distance) {
        double t = Math.max(0, Math.min(1, (distance - INNER) / (OUTER - INNER)));
        return 1 - t*t*(3 - 2*t);
    }

    static int[] plan(int[] ground, int width, double[] distance, IntPredicate editable) {
        return plan(ground,width,distance,editable,null);
    }

    static int[] plan(int[] ground, int width, double[] distance, IntPredicate editable, int[] limits) {
        int n = ground.length, rows = n / width;
        int[] clean = ground.clone(), patch = new int[9];
        for (int i=0; i<n; i++) if (!editable.test(i)) clean[i]=VOID;
        // Do not extend thin spires into large mounds.
        for (int z=1; z<rows-1; z++) for (int x=1; x<width-1; x++) {
            int i=z*width+x;
            if (clean[i]==VOID) continue;
            int k=0;
            for (int dz=-1; dz<=1; dz++) for (int dx=-1; dx<=1; dx++)
                patch[k++]=editable.test(i+dx+dz*width) ? ground[i+dx+dz*width] : VOID;
            Arrays.sort(patch);
            // Only a freestanding point can be trimmed. A high neighbour
            // may be the rest of a ridge, even at a one-block-wide tip.
            if (patch[0]!=VOID && ground[i]-patch[7]>=4) clean[i]=patch[7];
        }
        // One-dimensional morphological closing in both directions. A bank
        // must continue on the other side. Monotone hills retain their grade.
        soften(clean,width,limits);
        int[] surface = clean.clone();
        close(clean, surface, width, rows, 1, width);
        close(clean, surface, rows, width, width, 1);
        // A gentle hollow between rolling hills is already walkable. Only close
        // depressions connected to a steep bank, not every local minimum.
        int[] queue=new int[n];
        boolean[] cut=new boolean[n];
        int count=0;
        int[] sides={-1,1,-width,width};
        for (int i=0;i<n;i++) {
            if (clean[i]==VOID || surface[i]<=clean[i]) continue;
            for (int side:sides) {
                int j=i+side;
                if (j<0 || j>=n || Math.abs(i%width-j%width)>1) continue;
                if (clean[j]>=clean[i]+3) {
                    cut[i]=true;
                    queue[count++]=i;
                    break;
                }
            }
        }
        for (int head=0;head<count;head++) {
            int i=queue[head];
            for (int side:sides) {
                int j=i+side;
                if (j<0 || j>=n || Math.abs(i%width-j%width)>1) continue;
                if (!cut[j] && surface[j]>clean[j]) {
                    cut[j]=true;
                    queue[count++]=j;
                }
            }
        }
        for (int i=0;i<n;i++) if (!cut[i]) surface[i]=clean[i];
        // Spread the base of a steep cut into the lower side. Never seed this
        // pass from a building, a tree or an unknown column.
        // Alternating scans converge to a one-block grade even around obstacles.
        // A cell only rises, and never above the highest sampled bank.
        boolean changed;
        do {
            changed=false;
            for (int dir=1; dir>=-1; dir-=2) {
                for (int i=dir>0?0:n-1; i>=0 && i<n; i+=dir) {
                    if (surface[i]==VOID) continue;
                    int high=surface[i], x=i%width;
                    if (x>0) high=Math.max(high,surface[i-1]);
                    if (x<width-1) high=Math.max(high,surface[i+1]);
                    if (i>=width) high=Math.max(high,surface[i-width]);
                    if (i+width<n) high=Math.max(high,surface[i+width]);
                    if (high>surface[i]+1) {
                        surface[i]=high-1;
                        changed=true;
                    }
                }
            }
        } while (changed);
        soften(surface,width,limits);
        // Approach low branches and immovable obstacles gradually. Never cut
        // through terrain just to make space beneath a canopy.
        if (limits!=null) {
            for (int i=0;i<n;i++) if (surface[i]!=VOID)
                surface[i]=Math.min(surface[i],Math.max(clean[i],limits[i]));
            do {
                changed=false;
                for (int dir=1;dir>=-1;dir-=2) for (int i=dir>0?0:n-1;i>=0 && i<n;i+=dir) {
                    if (surface[i]<=clean[i]) continue;
                    int low=surface[i];
                    for (int side:sides) {
                        int j=i+side;
                        if (j<0 || j>=n || Math.abs(i%width-j%width)>1) continue;
                        // Fixed roads and water can limit a rise, never create one.
                        int neighbor=surface[j]==VOID ? ground[j] : surface[j];
                        if (neighbor!=VOID) low=Math.min(low,neighbor+1);
                    }
                    low=Math.max(low,clean[i]);
                    if (low<surface[i]) {
                        surface[i]=low;
                        changed=true;
                    }
                }
            } while (changed);
        }

        int[] out=ground.clone();
        for (int i=0; i<n; i++) {
            if (ground[i]==VOID || !editable.test(i)) continue;
            out[i] += (int)Math.round(weight(distance[i])*(surface[i]-ground[i]));
        }
        // A single low cell can survive rounding between fixed banks. Only
        // lift to four matching neighbours, without exceeding headroom.
        for (int i=width; i<n-width; i++) {
            if (i%width==0 || i%width==width-1 || surface[i]==VOID
                    || distance[i]>INNER || limits!=null && limits[i]<=out[i]) continue;
            int bank=out[i]+1;
            if (out[i-1]==bank && out[i+1]==bank && out[i-width]==bank && out[i+width]==bank)
                out[i]=bank;
        }
        return out;
    }

    // Blur in fractional heights, rounding only once. Skip cliffs and holes
    // in the survey so a building or a ravine cannot drag a contour across it.
    private static void soften(int[] h, int w, int[] limits) {
        double[] a=Arrays.stream(h).asDoubleStream().toArray(), b=a.clone();
        for (int pass=0; pass<4; pass++) {
            for (int i=w; i<h.length-w; i++) {
                if (i%w==0 || i%w==w-1 || h[i]==VOID) continue;
                double sum=0;
                int count=0;
                boolean steep=false;
                for(int dz=-1; dz<=1; dz++) for(int dx=-1; dx<=1; dx++) {
                    int j=i+dz*w+dx;
                    if(h[j]==VOID) continue;
                    if(Math.abs(h[j]-h[i])>2) steep=true;
                    int weight=(dx==0?2:1)*(dz==0?2:1);
                    sum+=weight*a[j];
                    count+=weight;
                }
                if(steep || count<12) continue;
                double v=Math.max(h[i]-1,Math.min(h[i]+1,sum/count));
                b[i]=limits==null?v:Math.min(v,Math.max(h[i],limits[i]));
            }
            double[] swap=a; a=b; b=swap;
        }
        for(int i=0;i<h.length;i++) h[i]=(int)Math.round(a[i]);
    }

    private static void close(int[] h, int[] result, int length, int lines, int step, int stride) {
        int[] max = new int[length];
        for (int line=0; line<lines; line++) {
            int start=line*stride;
            for (int x=0; x<length; x++) {
                int peak=VOID;
                for (int k=Math.max(0,x-RADIUS); k<=Math.min(length-1,x+RADIUS); k++) {
                    int value=h[start+k*step];
                    if (value==VOID) {
                        if (k>=x) break;
                        peak=VOID;
                    } else peak=Math.max(peak,value);
                }
                max[x]=peak;
            }
            for (int x=RADIUS; x<length-RADIUS; x++) {
                int i=start+x*step;
                if (h[i]==VOID) continue;
                int y=max[x];
                for (int k=x-RADIUS; k<=x+RADIUS; k++) {
                    if (max[k]==VOID) {
                        if (k>x) {
                            y=Math.min(y,h[start+(k-1)*step]);
                            break;
                        }
                        y=Math.min(max[x],h[start+(k+1)*step]);
                    } else y=Math.min(y,max[k]);
                }
                if (y>h[i]+1) result[i]=Math.max(result[i],y);
            }
        }
    }
}
