package copperelder;

import java.util.ArrayList;
import java.util.List;

/** Rest pose facing +Z. Y starts at the sole, X and Z at each cuboid's centre. */
final class Costume {
    // The hat reaches adult villager height. Keep the existing shoulder width and depth.
    static final float HEIGHT=1.95f, SCALE=HEIGHT/36, HORIZONTAL_SCALE=1f/20;
    static final double SHOULDER=7.06, GRIP=-SHOULDER;
    enum Part { COAT, LEFT, RIGHT, BOOK, HEAD, EYES, LIDS, BEARD }
    enum Bone { TORSO, CLOAK, HEAD, LEFT_THIGH, LEFT_SHIN, LEFT_BOOT,
        RIGHT_THIGH, RIGHT_SHIN, RIGHT_BOOT, LEFT_ARM, LEFT_FOREARM, RIGHT_ARM, RIGHT_FOREARM, BOOK }
    record Box(Part part,int rgb,double x,double y,double z,double w,double h,double d){}
    static final List<Box> boxes=new ArrayList<>();
    static final java.util.EnumMap<Bone,List<Box>> rig=new java.util.EnumMap<>(Bone.class);
    private static Part part;
    private static Bone bone;
    private static void cuboid(int color,double x,double y,double z,double w,double h,double d){
        var b=new Box(part,color,x,y,z,w,h,d);
        boxes.add(b);
        rig.computeIfAbsent(bone,k->new ArrayList<>()).add(b);
    }
    // Keep the seams, face and hat aligned with their underlying shapes.
    // Limbs and the ledger are already measured in final model units.
    private static void box(int color,double x,double y,double z,double w,double h,double d){
        double across=part==Part.COAT ? 1.27 : 1.17;
        double deep=part==Part.COAT ? 1.16 : 1.12;
        cuboid(color,x*across,y,z*deep,w*across,h,d*deep);
    }
    private static final int BOOT=0x513529, LEATHER=0x794731, HIDE=0x9a603b,
        WOOL=0x26504c, DARK=0x193b3c, LIGHT=0x35615a, HEM=0x97805a,
        LINEN=0xdec49d, FOLD=0xbe9c76, GOLD=0xf2bc68, BRASS=0xb87837,
        SKIN=0xdb9367, SHADE=0xb76c4c, HAIR=0xaba091, SILVER=0xd2c6b7, GREY=0x786f67;

    static {
        part=Part.COAT;
        boots(-1,.52);
        boots(1,-.38);
        bone=Bone.TORSO;
        shirt();
        mantle();
        arm(-1);
        arm(1);
        ledger();
        bone=Bone.HEAD;
        face();
        hat();
    }

    private static void boots(int s,double z){
        double x=s*2.47;
        bone=s<0?Bone.LEFT_BOOT:Bone.RIGHT_BOOT;
        cuboid(0x302423,x,0,z+.31,4.82,.62,5.55);
        cuboid(BOOT,x,.62,z+.29,4.69,1.43,5.37);
        cuboid(0x684330,x,.64,z+2.32,4.72,1.04,1.57);
        bone=s<0?Bone.LEFT_SHIN:Bone.RIGHT_SHIN;
        cuboid(BOOT,x,1.48,z,4.52,4.6,4.48);
        cuboid(0x744932,x,2.1,z,4.65,.64,4.63);
        cuboid(0x694430,x,5.03,z,4.81,1.55,4.86);
        cuboid(0x8c5a39,x,6.34,z,4.86,.34,4.95);
        cuboid(0x49312b,x,6.58,z,4.45,3.56,4.39);
        bone=s<0?Bone.LEFT_THIGH:Bone.RIGHT_THIGH;
        cuboid(0x563b30,x,9.43,z+.12,4.57,1.14,4.46);
        cuboid(0x49332d,s*2.37,10.36,z*.6,4.69,6,4.61);
        cuboid(0x5b3e31,s*4.29,10.61,z*.6+2.31,.53,3.6,.12);
    }

    private static void shirt(){
        box(FOLD,0,15.2,0,7.37,9.34,4.41);
        box(LINEN,0,18.3,.04,7.55,6.81,4.64);
        for(int i=0;i<5;i++){
            double x=-2.8+1.4*i;
            box(i%2==0?0xd4b68c:LINEN,x,14.95+.32*(i%3),2.21,1.39,2.24,.32);
            box(i%2==0?FOLD:0xe9cea4,x,18.44,2.37,.46,3.11,.16);
        }
        box(LEATHER,0,16.9,0,7.96,1.61,4.94);
        box(BOOT,0,16.91,2.51,7.94,.26,.13);
        buckle(1.16,17.65,2.7);
        box(LEATHER,2.79,14.14,2.74,.81,4.17,.47);
        for(int i=0;i<13;i++){
            double x=-2.57+i*.455, y=18.26+i*.46;
            box(i%3==0?0x844a30:LEATHER,x,y,2.77,1.43,.67,.53);
            box(HIDE,x-.63,y,3.05,.25,.52,.1);
        }
        box(BRASS,.24,20.78,3.11,1.5,.4,.21);
        box(BOOT,-2.82,14.74,2.97,2.91,3.72,1.56);
        box(LEATHER,-2.82,14.99,3.68,2.73,3.34,.52);
        box(0x905637,-2.82,16.73,4,2.93,1.71,.32);
        box(BRASS,-2.82,16.41,4.21,.56,.64,.24);
    }

    private static void buckle(double x,double y,double z){
        box(BRASS,x,y-.8,z,1.73,1.6,.46);
        box(GOLD,x,y-.39,z+.21,1.78,1.17,.16);
        box(0x674331,x,y-.48,z+.33,1.06,.96,.16);
        box(0xf6c776,x-.46,y-.06,z+.45,.62,.22,.15);
    }

    private static void mantle(){
        bone=Bone.CLOAK;
        // Stagger the back folds and the hem along the shoulder carrying the ledger.
        for(int i=0;i<8;i++){
            double base=9+(i*3%5)*.51+i*.41;
            double x=-5.32+i*1.51, z=-3.12-(i%3)*.31;
            box(i%2==0?DARK:WOOL,x,base,z,1.58,24.72-base,1.28);
            box(HEM,x,base+.5,z-.66,1.47,.28,.16);
        }
        bone=Bone.TORSO;
        box(WOOL,0,23.91,-.41,11.39,1.97,5.66);
        box(DARK,-.44,24.88,-.75,10.12,1.48,5.17);
        for(int i=0;i<10;i++){
            double x=-5.9+i*.95,y=20.29+Math.max(0,i-3)*.54;
            double z=3.12+.05*i;
            box(i%3==0?0x264946:WOOL,x,y,z,.99,25.14-y,.86);
            box(DARK,x,y-.48,z,.54,.56,.58);
            box(HEM,x,y+.51+(i%2)*.28,z+.46,.83,.33,.16);
            box(i%2==0?LIGHT:0x315852,x,24.4-.17*Math.min(i,8-i),z+.34,1.03,1.01,.71);
        }
        box(WOOL,4.58,22.58,2.36,2.78,2.35,1.15);
        box(DARK,4.92,22.21,2.51,2.12,.51,1.15);
        buckle(3.21,23.91,4.18);
    }

    private static void arm(int s){
        part=s<0?Part.LEFT:Part.RIGHT;
        bone=s<0?Bone.LEFT_ARM:Bone.RIGHT_ARM;
        double x=s*SHOULDER;
        cuboid(WOOL,x,22.67,0,4.95,2.23,5.85);
        cuboid(DARK,x,21.98,0,5.03,1.3,5.74);
        cuboid(FOLD,x,18.52,.11,4.57,3.54,4.71);
        cuboid(0xf0d4ae,x,17.83,.18,4.82,1.45,4.93);
        bone=s<0?Bone.LEFT_FOREARM:Bone.RIGHT_FOREARM;
        cuboid(SKIN,x,14,.32,4.23,3.86,4.19);
        cuboid(0xcd845c,x,12.3,.57,4.29,2.24,4.14);
        cuboid(SKIN,x-s*1.52,12.91,2.68,1.13,1.41,.84);
        for(int i=0;i<3;i++)
            cuboid(i==1?0xd28a5d:SKIN,x+s*1.48,11.98+(i==2?.29:0),-.63+i*1.26,1.42,1.51,1.22);
    }

    private static void ledger(){
        part=Part.BOOK;
        bone=Bone.BOOK;
        cuboid(0xe3bd83,GRIP,8.48,1.44,3.26,4.08,.88);
        for(int s:new int[]{-1,1})
            cuboid(0x7d2f29,GRIP,8.31,1.44+s*.58,3.58,4.42,.34);
        cuboid(0x602725,GRIP-1.66,8.32,1.44,.44,4.4,1.61);
        for(double y:new double[]{8.77,11.85})cuboid(HIDE,GRIP-1.67,y,1.44,.49,.28,1.69);
        cuboid(LEATHER,GRIP+1.34,10.14,1.44,1.07,.62,1.64);
        cuboid(GOLD,GRIP+1.05,10.23,2.29,.43,.43,.22);
    }

    private static void face(){
        part=Part.HEAD;
        box(SHADE,0,24.51,0,4.96,2.14,4.41);
        box(SKIN,0,25.79,.21,7.53,6.99,6.97);
        box(GREY,0,25.86,-3.04,8.35,6.83,1.96);
        for(int i=-3;i<=3;i++)
            box(i%2==0?HAIR:0x91857c,i*1.14,25.51+Math.abs(i)*.26,-3.93,1.16,6.54,.87);
        for(int s:new int[]{-1,1}){
            part=Part.HEAD;
            box(HAIR,s*3.94,26.64,-.52,1.13,5.46,5.73);
            box(SKIN,s*4.08,28.19,1.23,.99,1.61,1.55);
            box(0x958880,s*3.83,27.78,2.93,.77,4.34,1.42);
            for(int i=0;i<3;i++)
                box(i==1?SILVER:HAIR,s*(3.46+.47*i),30.85-i*.46,3.37-i*.55,.84,1.62,.73);
            box(0xd0845b,s*2.85,28.31,3.69,1.24,.61,.18);
            box(0xe19a70,s*1.96,28.86,3.7,2.11,.36,.25);
            box(0x9d5a40,s*1.68,29.24,3.7,1.97,.91,.16);
            box(0x623b29,s*1.7,30.11,3.82,2.02,.23,.27);
            for(int i=0;i<3;i++){
                double y=30.91-i*.155+(s<0?.08:0);
                box(GREY,s*(.96+i*.65),y-.13,3.96,.71,.46,.54);
                box(SILVER,s*(.96+i*.65),y,4.06,.7,.39,.51);
            }
            part=Part.EYES;
            box(0xffebce,s*1.69,29.34,3.84,1.77,.76,.19);
            box(0x536538,s*1.59,29.28,3.98,.86,.89,.16);
            box(0x25231b,s*1.56,29.47,4.08,.46,.66,.11);
            box(0xfff3d9,s*1.56-.12,29.89,4.15,.22,.21,.08);
            part=Part.LIDS;
            box(SKIN,s*1.67,29.17,3.89,2.03,1,.36);
            box(0x95513b,s*1.67,29.33,4.11,1.73,.17,.15);
        }
        part=Part.HEAD;
        box(0xec9e6d,0,28.48,3.94,1.09,1.98,.98);
        box(0xf3a175,0,28.13,4.36,1.35,.85,1.05);
        box(0xa6513b,0,27.98,4.47,1.30,.24,.89);
        // Cheek whiskers run into a short pointed chin. No open mouth or teeth.
        part=Part.BEARD;
        box(GREY,0,25.71,3.39,7.28,2.23,1.24);
        for(int i=-4;i<=4;i++){
            int n=Math.abs(i);
            double y=24.04+n*.52,z=4.34-n*.19;
            box((n%2==0)?0x897d74:HAIR,i*.85,y,z,.91,27.58-y,.97);
            box((n%3==0)?HAIR:0xbdb1a4,i*.85,y-.33,z+.3,.56,1.42,.51);
        }
        for(int s:new int[]{-1,1}){
            box(HAIR,s*3.71,26.72,2.85,.94,1.8,1.71);
            for(int i=0;i<4;i++)
                box(i%2==0?SILVER:0xc2b5a8,s*(.33+i*.55),27.42-.26*i,4.61-.08*i,.62,.72+.09*i,.79);
        }
    }

    private static void hat(){
        part=Part.HEAD;
        box(0x553729,0,31.98,0,12.58,.48,10.03);
        box(0x5c3b2b,0,32.02,0,10.58,.53,11.44);
        box(0x694331,0,32.06,5.82,8.73,.46,.61);
        box(0x52362a,0,32.39,0,8.82,2.55,8.38);
        box(0x604031,-.23,34.87,-.08,7.63,.88,7.46);
        box(0x503428,-.38,35.67,-.17,6.46,.33,6.21);
        box(0x8c4c30,0,32.83,0,9.21,1.11,8.68);
        buckle(1.69,33.43,4.46);
        for(int i=0;i<6;i++){
            double x=4.51+i*.52,y=33.24+i*.37;
            box(i%2==0?0xc56635:0xaf4824,x,y,1.78,.65,i<4?1.31:.87,1.02);
            box(0x763e24,x,y+.31,2.31,.61,.24,.14);
        }
    }
}
