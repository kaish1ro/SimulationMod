package copperelder;
class StoryTest {
    public static void main(String[] args){
        for(var p:Story.values()){
            if(p.lines().length<1 || p.lines().length>3)throw new AssertionError(p);
            for(String option:p.lines())if(option.length()>31)throw new AssertionError(option);
            if(p.text.length()>165)throw new AssertionError(p);
        }
        if(Story.start(Quest.Stage.NEW,true,false)!=Story.MEET ||
           Story.start(Quest.Stage.HUNT,false,false)!=Story.HUNT ||
           Story.start(Quest.Stage.HUNT,true,false)!=Story.RETURN ||
           Story.start(Quest.Stage.DONE,true,false)!=Story.PEACE ||
           Story.start(Quest.Stage.DONE,false,true)!=Story.THANKS)
            throw new AssertionError("entry");
        if(Story.MEET.next(0)!=Story.HISTORY || Story.HISTORY.next(0)!=Story.OFFER ||
           Story.MEET.next(1)!=Story.OFFER || Story.OFFER.next(1)!=Story.ROUTE)
            throw new AssertionError("story branch");
    }
}
