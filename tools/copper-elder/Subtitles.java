package copperelder;

/** Coordinates in scaled GUI pixels. Keep the centre clear of replies on wide screens. */
record Subtitles(int nameY,int x,int y,int width,int count) {
    static final int STEP=16;

    static Subtitles layout(int w,int h,int rows,int count,int width){
        int last=h-Math.max(12,h/12);
        int height=14+12*rows;
        // Reserve the same column for the entire exchange, including the long hand-in line.
        width=Math.max(width,184);
        if(w/2>=width+54){
            int name=last-height;
            return new Subtitles(name,w-width-18,name-count*STEP-5,width,count);
        }
        int y=last-count*STEP;
        return new Subtitles(y-height-6,(w-width)/2,y,width,count);
    }

    int hit(double mx,double my){
        if(mx<x || mx>=x+width || my<y || my>=y+count*STEP)return -1;
        return (int)((my-y)/STEP);
    }

    int hit(double mx,double my,int[] widths){
        int i=hit(mx,my);
        return i>=0 && mx<x+widths[i]?i:-1;
    }
}
