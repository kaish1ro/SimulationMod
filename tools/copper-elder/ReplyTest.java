package copperelder;
class ReplyTest {
    public static void main(String[] args) {
        var l=Subtitles.layout(480,300,3,3,170);
        int[] widths={80,170,100};
        if(l.hit(l.x()+120,l.y()+6,widths)!=-1
            ||l.hit(l.x()+120,l.y()+22,widths)!=1
            ||l.hit(l.x()+40,l.y()+6,widths)!=0)throw new AssertionError("invisible click target");
        var keys=new Selection();
        keys.press(49,0);
        keys.cancel();
        if(keys.release(49)!=-1)throw new AssertionError("stale acceptance after mouse navigation");
    }
}
