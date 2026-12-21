package copperelder;

class MotionTest {
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    public static void main(String[] args){
        for(int i=0;i<120;i++){
            float phase=(float)(i*Math.PI/60);
            var left=Motion.step(phase,1,-1);
            var right=Motion.step(phase,1,1);
            check(left.lift()*right.lift()==0,"no airborne stride");
            check(Math.abs(left.swing()+right.swing())<.001,"opposite legs");
            check(left.knee()>=0 && left.knee()<45,"knee limits");
            check(Math.abs(left.hip()+left.knee()+left.ankle())<.001,"level sole");
            check(Math.abs(left.offset()+15-6*Math.cos(Math.toRadians(left.hip()))
                -9*Math.cos(Math.toRadians(left.hip()+left.knee()))-left.lift())<.001,"floor contact");
            check(Motion.step(phase,0,1).equals(Motion.step(0,0,1)),"no walking at rest");
        }
        check(Motion.step(0,1,1).lift()>1,"foot must clear ground");
        check(Motion.step(1.57f,1,1).swing()>12,"visible stride");
        for(var page:Story.values()){
            Motion actor=new Motion();
            var idle=actor.sample(null,0);
            check(actor.sample(page,1).equals(idle),"smooth entry");
            var pose=actor.sample(page,18);
            check(!pose.equals(idle),page.name());
            if(page==Story.MEET)check(pose.book()>40,"show ledger");
            if(page==Story.ROUTE)check(pose.out()>25,"directions");
            if(page==Story.THANKS)check(pose.bow()>5,"thankful bow");
            check(actor.sample(null,18).equals(pose),"no snap on exit");
            check(actor.sample(null,30).equals(idle),"release pose");
            check(actor.sample(page,31).equals(idle),"reopen");
            var first=actor.sample(page,47);
            check(actor.sample(page==Story.MEET?Story.OFFER:Story.MEET,47).equals(first),"smooth page change");
        }
        check(!Pace.within(3,1) && Pace.within(3,0) && Pace.within(-2,-2),"walk radius");
        check(!Pace.mayWalk(4) && !Pace.mayWalk(0) && Pace.mayWalk(6),"stop near player");
        System.out.println("Gait, gestures, dialogue transitions and pacing bounds checked");
    }
}
