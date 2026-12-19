package copperweaver;

import static copperweaver.Combat.Action.*;

public final class TacticsTest {
    public static void main(String[] args){
        var tactics=new Combat();
        if(tactics.choose(35,3.92,0,true)!=WEB || tactics.choose(36,3.92,0,true)!=CHASE)
            throw new AssertionError("blocked by table");
        if(new Combat().choose(42,2,0,true)!=WEB)throw new AssertionError("elevated player");
        if(new Combat().choose(42,2,0,false)!=BITE)throw new AssertionError("ordinary reach");
        if(Combat.ending(1,false) || Combat.ending(29,false) || !Combat.ending(30,false)
                || !Combat.ending(0,true))throw new AssertionError("leash grace");
        if(!Combat.inMotion(AIR) || !Combat.inMotion(DROP) || Combat.inMotion(CHASE))
            throw new AssertionError("airborne movement");
        System.out.println("Tactics OK");
    }
}
