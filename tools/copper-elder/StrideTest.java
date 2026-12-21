package copperelder;

class StrideTest {
    public static void main(String[] args) throws Exception {
        float frequency=Motion.class.getDeclaredField("PHASE_PER_UNIT").getFloat(null);
        // Vanilla walk position advances four units per horizontal block.
        for(int i=0;i<=40;i++){
            double theta=Math.PI*(.5+i/40.);
            var s=Motion.step((float)theta,1,1);
            double forward=-6*Math.sin(Math.toRadians(s.hip()))-9*Math.sin(Math.toRadians(s.hip()+s.knee()));
            double drift=forward*Costume.HORIZONTAL_SCALE+(theta-Math.PI)/(4*frequency);
            if(Math.abs(drift)>.01)throw new AssertionError("support drift "+drift);
        }
        double speed=Pace.class.getDeclaredField("NAV_SPEED").getDouble(null)*.7;
        if(speed<.08 || speed>.11)throw new AssertionError("legacy saved pace "+speed);
        if(!java.util.Arrays.stream(Elder.class.getDeclaredMethods()).anyMatch(m->m.getName().equals("m_6037_")))
            throw new AssertionError("uncontrolled navigation recalculation");
        System.out.println("Support foot, legacy speed and navigation override checked");
    }
}
