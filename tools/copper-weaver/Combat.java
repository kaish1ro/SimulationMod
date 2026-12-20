package copperweaver;

final class Combat {
    enum Action { REST, DROP, CHASE, BITE, WEB, LEAP, AIR, BROOD, RECOVER, RETURN }
    static final int LIMIT=4, FLIGHT=16;
    static final double REACH=3.15, RADIUS=2.95;
    private int bite,web,leap,brood=140;

    Action choose(int tick,double distance,int hatchlings){
        return choose(tick,distance,hatchlings,false);
    }
    Action choose(int tick,double distance,int hatchlings,boolean blocked){
        if(tick>=brood && hatchlings<LIMIT){
            brood=tick+360;
            return Action.BROOD;
        }
        if(!blocked && distance<=REACH){
            if(tick<bite)return Action.CHASE;
            bite=tick+32;
            return Action.BITE;
        }
        if((blocked || distance>=6) && tick>=web){
            web=tick+170;
            return Action.WEB;
        }
        if(distance>=4 && distance<=12 && tick>=leap){
            leap=tick+135;
            return Action.LEAP;
        }
        return Action.CHASE;
    }
    static boolean ending(int absent,boolean peaceful){return absent>=30 || peaceful;}
    static boolean inMotion(Action state){return state==Action.AIR || state==Action.DROP;}
    static boolean canFight(boolean alive,boolean inside,boolean invulnerable,boolean peaceful){
        return alive && inside && !invulnerable && !peaceful;
    }
    // A trapped player can remain exactly at the centre of the landing hitbox.
    static float aimYaw(float current,double x,double z){
        return x*x+z*z<.0225?current:(float)Math.toDegrees(Math.atan2(-x,z));
    }
    static double settle(double aboveFloor){return -Math.min(.65,Math.max(0,aboveFloor));}
    static double arc(int step){
        double t=(double)step/FLIGHT;
        return 10*t*(1-t);
    }
    static double clampX(double x){return Math.max(-14, Math.min(16,x));}
    static double clampZ(double z){return Math.max(-4.5,Math.min(4.5,z));}
}
