package copperelder;
class GroundSpeedTest {
    public static void main(String[] args) {
        double base=.7;
        double input=base*Pace.groundModifier(base);
        double speed=input*input*.98/(1-.6*.91);
        if(Math.abs(speed-base*Pace.NAV_SPEED)>.002 || 3/speed>45)
            throw new AssertionError("slow on dirt path "+speed);
    }
}
