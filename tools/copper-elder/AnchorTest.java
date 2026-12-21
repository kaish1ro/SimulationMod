package copperelder;
class AnchorTest {
    public static void main(String[] args) {
        for(int w:new int[]{320,360,480,640}) {
            int shortX=Subtitles.layout(w,300,3,2,112).x();
            int longX=Subtitles.layout(w,300,2,2,180).x();
            if(shortX!=longX)throw new AssertionError("reply column jumps at "+w);
            if(w>=480 && longX<=w/2+30)throw new AssertionError("overlaps actor");
        }
    }
}
