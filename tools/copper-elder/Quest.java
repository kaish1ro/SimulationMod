package copperelder;
import java.util.function.BooleanSupplier;

final class Quest {
    enum Stage { NEW, HUNT, DONE }
    enum Action { ACCEPT, GIVE }
    static boolean allowed(double squared, boolean visible, boolean alive){
        return squared<=16 && visible && alive;
    }
    static Stage apply(Stage current, Action action, boolean valid, BooleanSupplier consume){
        if(!valid)return current;
        if(current==Stage.NEW && action==Action.ACCEPT)return Stage.HUNT;
        if(current==Stage.HUNT && action==Action.GIVE && consume.getAsBoolean())return Stage.DONE;
        return current;
    }
}
