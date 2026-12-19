package copperweaver;

import static copperweaver.Combat.Action.*;
public final class CombatTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        var c=new Combat();
        check(c.choose(0,2,0)==BITE,"close opening");
        check(c.choose(10,2,0)==CHASE,"no double bite");
        check(c.choose(32,2,0)==BITE,"second bite");
        check(c.choose(60,10,0)==WEB,"silk at range");
        check(c.choose(100,8,0)==LEAP,"close gap");
        check(c.choose(101,8,0)==CHASE,"cooldowns");
        check(c.choose(150,2,0)==BROOD,"nest wave");
        check(c.choose(200,2,0)==BITE,"resume melee");
        check(c.choose(600,2,Combat.LIMIT)==BITE,"respect cap");
        check(c.choose(650,2,1)==BROOD,"replace losses");
        check(c.choose(695,2,1)==BITE,"wave cooldown");
        var sequence=new Combat();
        int bites=0,waves=0;
        for(int i=0;i<1200;i+=35){
            var act=sequence.choose(i,2.25,0);
            if(act==BITE)bites++;
            if(act==BROOD)waves++;
            check(act!=WEB,"no point blank web");
        }
        check(bites>25 && waves>=2 && waves<6,"melee focus");
        for(int i=0;i<=Combat.FLIGHT;i++){
            double h=Combat.arc(i);
            check(h>=0 && h<=2.51,"ceiling");
            check(Math.abs(h-Combat.arc(Combat.FLIGHT-i))<1e-6,"symmetric");
        }
        check(Combat.arc(0)==0 && Combat.arc(Combat.FLIGHT)==0 && Combat.arc(Combat.FLIGHT/2)>2,"jump");
        check(Combat.clampX(-30)==-14 && Combat.clampX(40)==16 && Combat.clampZ(20)==4.5,"arena");
        check(!Combat.canFight(false,true,false,false) && !Combat.canFight(true,false,false,false)
             && !Combat.canFight(true,true,true,false) && !Combat.canFight(true,true,false,true)
             && Combat.canFight(true,true,false,false),"eligibility");
        System.out.printf("Combat OK, %d bites, %d waves%n",bites,waves);
    }
}
