package copperelder;
class InputTest {
    public static void main(String[] args){
        var input=new Selection();
        for(int i=0;i<80;i++)input.press(49,0);
        if(input.release(49)!=0 || input.release(49)!=-1)throw new AssertionError("repeat");
        input.press(50,1);
        if(input.release(49)!=-1 || input.release(50)!=1)throw new AssertionError("wrong release");
        if(new Selection().release(50)!=-1)throw new AssertionError("stale key");
        if(Story.afterReply(Quest.Action.GIVE,Quest.Stage.HUNT,false)!=Story.MISSING)
            throw new AssertionError("missing fang");
    }
}
