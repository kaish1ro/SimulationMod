package copperelder;
import java.util.concurrent.atomic.AtomicInteger;
import static copperelder.Quest.Stage.*;
import static copperelder.Quest.Action.*;
class QuestTest {
    public static void main(String[] args) {
        AtomicInteger stock=new AtomicInteger(2);
        for (var stage:Quest.Stage.values()) for(var action:Quest.Action.values()){
            for(boolean valid:new boolean[]{false,true}) for(boolean fang:new boolean[]{false,true}){
                stock.set(2);
                var result=Quest.apply(stage, action, valid, ()->{if(!fang)return false;stock.decrementAndGet();return true;});
                boolean take=valid && stage==HUNT && action==GIVE && fang;
                var expected=take?DONE:valid && stage==NEW && action==ACCEPT?HUNT:stage;
                if(result!=expected || stock.get()!=(take?1:2))throw new AssertionError(stage+" "+action);
            }
        }
        if(!Quest.allowed(16,true,true) || Quest.allowed(16.01,true,true) ||
                Quest.allowed(0,false,true) || Quest.allowed(1,true,false)) throw new AssertionError("range");
        System.out.println("Quest transitions and hand-in checks passed");
    }
}
