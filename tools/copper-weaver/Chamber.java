package copperweaver;

final class Chamber {
    static final float HEIGHT=2.375f, WIDTH=2.85f;

    static boolean inside(double x,double y,double z) {
        return x>=-16.5 && x<=18.5 && y>=-8 && y<=0 && Math.abs(z)<=6.5;
    }

    static boolean trap(double dx,double dz,boolean air,boolean support){
        return air && support && inside(dx,-8,dz);
    }

    static boolean mayPlace(boolean ready,boolean clear,boolean visited,boolean occupied) {
        return ready && clear && !visited && !occupied;
    }

    interface Space {
        // The only accepted cells are clear air (0) and solid mine stone (1).
        int cell(int x,int y,int z);
    }

    static boolean fits(Space space) {
        for(int x=-5;x<=5;x++) for(int z=-3;z<=3;z++)
            for(int y=0;y>=-3;y--)
                if(space.cell(x,y,z)!=(y==0?1:0))return false;
        return true;
    }
}
