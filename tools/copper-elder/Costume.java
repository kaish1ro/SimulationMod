package copperelder;

import java.util.ArrayList;
import java.util.List;

/** Model units are eighteenths of a block. Boxes start at sole height, facing +Z. */
final class Costume {
    enum Part { COAT, BOOK, HEAD, EYES, LIDS, BEARD }
    record Box(Part part,int rgb,double x,double y,double z,double w,double h,double d){}
    static final List<Box> boxes=new ArrayList<>();
    private static Part part;
    private static void box(int color,double x,double y,double z,double w,double h,double d){
        boxes.add(new Box(part,color,x,y,z,w,h,d));
    }
    private static final int BOOT=0x392528,LEATHER=0x814031,HIDE=0xa96036,
        WOOL=0x225453,DARK=0x163537,LIGHT=0x36726b,TRIM=0xe6bf83,
        COPPER=0xcd713e,GOLD=0xf5b95e,BRASS=0x914223,INK=0x281e20,
        SKIN=0xc2825d,NOSE=0xa76149,HAIR=0xaba091,WHITE=0xe9dcc1,GREY=0x746862;

    static {
        part=Part.COAT;
        for(int s:new int[]{-1,1}){
            box(BOOT,s*2.15,0,.4,4,5,5.6);
            box(INK,s*2.15,0,.4,4.2,.7,5.8);
            box(LEATHER,s*2.15,1.9,.2,4.25,1,5.5);
            box(COPPER,s*2.6,2,3,.9,.8,.25);
        }
        // Split travelling coat, back mantle and stitched hem.
        box(DARK,0,3,-.25,10.6,9,6.6);
        box(WOOL,0,4,.1,10.8,15.7,6.5);
        box(LEATHER,0,3.8,3.38,2.4,14,.35);
        for(int s:new int[]{-1,1}){
            box(LIGHT,2.97*s,3.6,3.45,4.7,7,.4);
            box(TRIM,s*.88,3.6,3.75,.48,7,.28);
            box(COPPER,s*3,4,3.76,4.6,.6,.28);
            for(int j=0;j<3;j++)box(TRIM,s*(1.9+1.23*j),4.6,3.79,.58,.6,.22);
        }
        box(BOOT,0,10,0,11.4,2.45,7.3);
        box(LEATHER,0,10.3,0,11.6,1.85,7.45);
        box(GOLD,0,10.15,3.92,2.65,2.1,.47);
        box(BOOT,0,10.58,4.15,1.65,1.23,.3);
        box(HIDE,5.6,7.5,1.4,2.9,4.4,4.7);
        box(LEATHER,5.7,9.3,1.5,3.2,2.7,4.9);
        box(GOLD,5.9,9,4,.8,1,.4);
        box(DARK,0,6,-3.65,11.5,14,1.3);
        box(COPPER,0,6.7,-4.33,11.5,.65,.25);
        for(int s:new int[]{-1,1}){
            box(WOOL,6.45*s,13,.4,3.6,6.6,5.5);
            box(DARK,6.4*s,17.1,0,4.3,2.8,7.1);
            box(LIGHT,6.4*s,18,0,4.5,2.1,7.3);
            box(COPPER,6.4*s,17.15,0,4.5,.68,7.4);
            box(TRIM,6.4*s,19.65,0,4.05,.8,6.4);
        }
        box(LEATHER,0,19.3,0,12.4,1.4,8);
        box(TRIM,0,20.1,0,11.7,1.3,7.75);
        // Patinated copper clasp on a broad leather baldric.
        for(int i=0;i<5;i++)box(HIDE,-5.7+i*.65,19-i*.75,3.95,1.95,1.3,.52);
        box(BRASS,-5.35,17.85,4.4,2.6,2.6,.65);
        box(GOLD,-5.35,18.25,4.8,1.85,1.85,.35);
        box(0x49b8a0,-5.35,18.65,5.04,1,1,.3);
        part=Part.BOOK;
        for(int s:new int[]{-1,1}){
            box(WOOL,s*6.4,12.3,3.85,3.7,4,4.7);
            box(DARK,s*5.2,12.2,5.1,2.15,4.1,3.1);
            box(COPPER,s*4.85,12.2,5.1,.6,4.2,3.22);
            box(SKIN,s*3.65,12.7,5.35,1.95,3,2.6);
        }
        box(BOOT,0,11.55,5.9,7.3,5.35,1.9);
        box(TRIM,.15,11.8,6.1,6.6,4.98,1.4);
        box(0x80362c,0,11.55,7,7.3,5.38,.46);
        box(0x51272a,-3.18,11.53,7.12,1.1,5.42,.5);
        for(int s:new int[]{-1,1}){
            box(GOLD,3.09,13.87+2.06*s,7.28,1,.78,.22);
            box(NOSE,3.7*s,12.6,7.09,1.25,2.5,1);
            box(SKIN,s*3.55,13.7,7.39,1.45,1.55,1);
        }
        box(GOLD,.3,13.1,7.32,1.36,2.2,.23);
        box(COPPER,.3,13.6,7.34,2.48,1.1,.25);
        box(0x41b196,.3,13.8,7.54,.8,.8,.18);
        box(0xc04230,1.65,10.65,6.2,.7,1.2,.25);

        part=Part.HEAD;
        box(SKIN,0,21,0,10.2,10.8,9.6);
        box(GREY,0,21,-4.2,10.6,10,2.5);
        box(HAIR,0,22,-4.7,10.8,8.5,2);
        for(int s:new int[]{-1,1}){
            box(HAIR,5.05*s,22.4,-1,1.32,8.7,7);
            box(WHITE,5.15*s,24.3,2.4,1.2,5.4,1.9);
            box(HAIR,5*s,22.5,3.92,1.4,5,1.6);
            box(NOSE,5.53*s,23.5,.7,1.6,2.4,2.2);
            box(SKIN,5.59*s,24.6,.7,1.62,1.5,2.33);
            box(0xb36a51,3.35*s,24.4,4.87,2.7,.76,.32);
            box(GREY,2.35*s,27.15,5,4.75,1.35,.8);
            box(WHITE,2.99*s,27.85,5.23,3.56,1.04,.98);
            box(HAIR,1.11*s,27.35,5.39,1.77,1.02,.92);
        }
        box(0x9d573f,0,22.9,5.8,2.7,4.4,2.7);
        box(0xe09b6a,0,23.65,6.05,2.53,3.67,2.64);
        box(0xbb6a4e,0,23,6.9,2.8,1.3,1.25);
        // Broad felt brim with clipped corners, stepped crown and a copper badge.
        box(DARK,0,29.45,0,14.4,1.05,11.6);
        box(DARK,0,29.45,0,12,1.05,13.45);
        box(LIGHT,0,30,0,14.6,.65,11.75);
        box(LIGHT,0,30,0,12.2,.65,13.6);
        box(WOOL,0,30.5,0,11.75,3.5,10.9);
        box(LEATHER,0,30.55,0,12.18,1.53,11.28);
        box(COPPER,0,31.8,0,12.25,.44,11.39);
        box(LIGHT,-.3,33.78,0,10.6,1.3,9.93);
        box(WOOL,-.64,34.9,0,8.46,.83,8.5);
        box(GOLD,0,30.42,5.87,2.26,2.63,.65);
        box(BRASS,0,31,6.13,3.3,1.46,.42);
        box(0x53c6ac,0,31.03,6.43,1.18,1.37,.32);
        for(int i=0;i<5;i++){
            box(i==4?GOLD:i%2==0?0xc85530:0xea843c,4.7+i*.57,31.05+i*1.1,3.45,i==4?1.05:1.75,1.46,1.2);
        }
        part=Part.EYES;
        for(int s:new int[]{-1,1}){
            box(0xffeccd,s*2.92,25.25,4.94,2.85,1.83,.5);
            box(0x226349,s*2.56,25.22,5.21,1.38,1.87,.35);
            box(INK,s*2.37,25.54,5.41,.84,1.56,.23);
            box(0xfff5da,s*2.37-.23,26.45,5.56,.52,.52,.2);
        }
        part=Part.LIDS;
        for(int s:new int[]{-1,1})box(NOSE,s*2.91,25.66,4.98,2.72,.45,.48);
        part=Part.BEARD;
        box(GREY,0,20.04,4.8,8.8,3.3,2.4);
        box(INK,0,21.38,6.25,2.45,.78,.65);
        box(HAIR,0,20.56,6.37,2.6,.89,.76);
        for(int s:new int[]{-1,1}){
            box(HAIR,s*4.35,20,4.27,1.85,4.75,2.1);
            box(WHITE,s*3.5,19.12,5.41,1.26,4.8,1.92);
            box(HAIR,s*2.68,18.4,5.56,1.6,3.4,1.72);
            box(WHITE,s*1.26,17.55,5.84,1.89,3.4,2.18);
            box(WHITE,s*1.84,22.05,6.43,2.75,1.5,1.6);
            box(0xd0bea8,s*2.96,21.26,6.5,1.55,1.61,1.48);
        }
        box(HAIR,0,17.2,6.5,1.05,3.5,1.2);
    }
}
