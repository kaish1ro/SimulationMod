package copperelder;

/** Sampled once per render. Angles in degrees, lengths in model units, time in game ticks. */
final class Motion {
    // At full stride the supporting foot travels 2 * 15 * .42 model units.
    static final float PHASE_PER_UNIT=(float)(Math.PI/(4*30*.42*Costume.HORIZONTAL_SCALE));
    record Step(float swing,float lift,float hip,float knee,float ankle,float offset){}
    private static final Step STILL=new Step(0,0,0,0,0,0);

    static Step step(float phase,float strength,int side){
        if(strength<.001f)return STILL;
        double sine=side*Math.sin(phase);
        // Triangle wave in distance, not angle, keeps the supporting boot planted.
        double stride=Math.asin(sine)*2/Math.PI;
        float swing=(float)Math.toDegrees(Math.asin(.42*strength*stride));
        float forward=Math.max(0,side*(float)Math.cos(phase));
        float bend=forward*forward*strength;
        float knee=30*bend, hip=-swing-knee*.56f;
        float lift=1.65f*bend;
        // Solve for vertical displacement so the supporting sole stays flat on the floor.
        float offset=lift-15+(float)(6*Math.cos(Math.toRadians(hip))+9*Math.cos(Math.toRadians(hip+knee)));
        return new Step(swing,lift,hip,knee,-hip-knee,offset);
    }

    record Pose(float book,float reach,float elbow,float out,float turn,float bow,float nod,float glance,float tilt){
        Pose mix(Pose b,float t){
            if(t<=0)return this;
            if(t>=1)return b;
            return new Pose(book+(b.book-book)*t,reach+(b.reach-reach)*t,elbow+(b.elbow-elbow)*t,
                out+(b.out-out)*t,turn+(b.turn-turn)*t,bow+(b.bow-bow)*t,
                nod+(b.nod-nod)*t,glance+(b.glance-glance)*t,tilt+(b.tilt-tilt)*t);
        }
    }
    private static final Pose REST=new Pose(0,0,0,0,0,0,0,0,0);
    private Story page;
    private float since;
    private Pose from=REST;

    private static float smooth(float u){
        float t=Math.max(0,Math.min(1,u));
        return t*t*(3-2*t);
    }

    Pose sample(Story next,float age){
        if(next!=page){
            from=current(age-since);
            since=age;
            page=next;
        }
        return current(age-since);
    }
    private Pose current(float t){
        if(page==null)return from.mix(REST,smooth(t/7));
        // One deliberate gesture followed by a smaller accent and a quiet listening pose.
        float emphasis=smooth((t-11)/6)*(1-smooth((t-18)/9));
        float second=smooth((t-24)/8)*(1-smooth((t-34)/10));
        float hold=1-.90f*smooth((t-37)/18);
        Pose cue=switch(page){
            case MEET -> new Pose(88+17*emphasis,9,24+26*second,4,-21,3,12*emphasis,-15*emphasis,4);
            case HISTORY -> new Pose(22,16,52,10,-32,4,8,-14+20*second,-6);
            case OFFER -> new Pose(8,24+14*emphasis,45,19+8*second,5,4,-9*emphasis+7*second,6,-3);
            case ROUTE,DIRECTIONS -> new Pose(4,54+9*emphasis,21+22*second,38,32,1,-17*second,22,4);
            case TAKEN -> new Pose(27,20,62,3,-47,5,10*emphasis,0,-3);
            case HUNT -> new Pose(11,11,45,12,-16,3,4,15-28*second,-6);
            case RETURN -> new Pose(2,31+10*emphasis,33,3,-15,9,8,-7,4);
            case MISSING -> new Pose(6,23,71,21,0,0,0,12-25*emphasis+14*second,6);
            case THANKS -> new Pose(8+38*second,20,67,2,-50,3+9*emphasis,9*emphasis,0,-2);
            case PEACE -> new Pose(12,21,73,28,12,0,4,4,7+9*second-10*emphasis);
        };
        return from.mix(REST.mix(cue,hold),smooth(t/11));
    }
}
