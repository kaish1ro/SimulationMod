package copperweaver;

import copperweaver.Anatomy.V;
import static copperweaver.Combat.Action.*;
import static java.lang.Math.*;

// One per visible animal. All clocks are in interpolated game ticks; never advance on a second draw.
final class Rig {
    interface Surface { V place(V origin,V target); }
    static final V ZERO=new V(0,0,0);
    final boolean small;
    final double scale,phase;
    final V[] feet=new V[8];
    private final V[] planted=new V[8],goal=new V[8],home=new V[8];
    private final double[] start=new double[8],duration=new double[8];
    private final V[] release=new V[8];
    private double lastTime,turn,energy,sway,contactTime;
    private boolean descending;
    private V last,velocity=ZERO;
    private Combat.Action previous=REST,recovery=REST;
    private int group;
    double heading,flip,time,pitch,roll,scan,snap,gape,charge,pulse,fold,brace,recoil,curl;
    V offset=ZERO,roof;
    double suspended,silk,travel;

    Rig(boolean small,int id){
        this.small=small;
        scale=small?.225:1;
        phase=(id&127)*2.39996;
        group=id&1;
        for(int j=0;j<8;j++)feet[j]=Anatomy.toe(j);
    }
    static double clamp(double a){return max(0,min(1,a));}
    static double ease(double a){
        a=clamp(a);return a*a*(3-2*a);
    }
    private static double wrap(double a){return atan2(sin(a),cos(a));}
    private V world(V p,double yaw){
        return new V(p.x()*sin(yaw)-p.z()*cos(yaw),-p.y(),-p.z()*sin(yaw)-p.x()*cos(yaw)).times(scale);
    }
    private V local(V d){
        return new V(d.x()*sin(heading)-d.z()*cos(heading),-d.y(),-d.z()*sin(heading)-d.x()*cos(heading)).times(1/scale);
    }
    private static int team(int j){return (j^(j>>2))&1;}

    // Trigger a new group by actual displacement, including travel due to turning in place.
    // Collision queries run only when choosing a foothold. Keep its world coordinates until release.
    private void walk(V pos,double now,double dt,boolean reset,Surface surface){
        double speed=min(1,velocity.length()/(small?.15:.235)+abs(turn)*10);
        energy+=(speed-energy)*(1-exp(-dt*.72));
        int swinging=0;
        double drift=0;
        for(int j=0;j<8;j++){
            V neutral=pos.plus(world(Anatomy.toe(j),heading));
            if(reset || planted[j]==null){
                planted[j]=surface.place(pos,neutral);
                home[j]=neutral;
                goal[j]=null;
            }
            if(goal[j]!=null && now>=start[j]+duration[j]){
                planted[j]=goal[j];goal[j]=null;
            }
            if(goal[j]!=null)swinging++;
            if(team(j)==group)drift=max(drift,neutral.minus(home[j]).length()/scale);
        }
        boolean stride=swinging==0 && drift>(small?.78:.54);
        int spare=stride?1:5-swinging;
        for(int j=0;j<8;j++){
            // At a change of direction a trailing foot can run out of reach
            // before its group. Allow that leg a short independent catch-up step.
            boolean urgent=goal[j]==null && (small || abs(turn)>.055) &&
                    planted[j].minus(pos).length()>4.52*scale && !reset && spare>0;
            if(urgent && !(stride && team(j)==group))spare--;
            if(urgent || (stride && team(j)==group)){
                double stagger=((j%4)*.14+(j<4?.08:0))/(1+abs(turn)*6);
                duration[j]=((small?1.13:2.98)+.16*cos(phase+j*2.1))/(1+abs(turn)*6);
                if(urgent)duration[j]=small?.65:1.25;
                start[j]=now+(urgent?0:stagger*(small?.45:1));
                double lead=duration[j]+(small?.65:1.45)/(1+abs(turn)*6);
                V ahead=velocity.times(lead);
                if(ahead.length()>1.18*scale)ahead=ahead.unit().times(1.18*scale);
                V target=ahead.plus(world(Anatomy.toe(j),heading+max(-.27,min(.27,turn*lead))));
                if(target.length()>4.6*scale)target=target.unit().times(4.6*scale);
                home[j]=pos.plus(target);
                goal[j]=surface.place(pos,home[j]);
            }
        }
        if(stride)group^=1;
        double balance=0;
        for(int j=0;j<8;j++){
            V p=planted[j];
            if(goal[j]!=null){
                double f=clamp((now-start[j])/duration[j]);
                double lift=sin(PI*f);
                double s=j<4?-1:1;
                p=p.toward(goal[j],ease(f)).plus(world(new V(-.09,-.39-.09*cos(phase+j),s*.13),heading).times(lift));
                balance+=(team(j)==0?1:-1)*lift*.25;
            }
            feet[j]=local(p.minus(pos));
        }
        sway+=(balance-sway)*(1-exp(-dt*.95));
    }

    void update(Combat.Action state,double now,double age,V pos,double yaw,boolean floor,
                double hurt,double death,Surface surface){
        time=now+phase;
        double dt=now-lastTime,initialHeading=heading;
        boolean reset=last==null || dt<0 || dt>4 || pos.minus(last).length()>3;
        if(state==RECOVER && previous!=RECOVER)recovery=previous;
        boolean walking=state!=AIR && (floor || (state!=REST && state!=DROP && state!=RETURN));
        double releaseTurn=1;
        if(!floor && roof!=null && state==DROP){
            releaseTurn=ease((roof.y()-Chamber.HEIGHT-pos.y())/.69);
            if(releaseTurn==0)yaw=PI/2;
        }
        if(!floor && state==REST)yaw=PI/2;
        if(!floor && state==RETURN)yaw+=wrap(PI/2-yaw)*ease(age/14);
        if(reset || state==REST){heading=yaw;velocity=ZERO;turn=sway=energy=0;}
        else if(dt>0){
            double step=copySign(min(abs(wrap(yaw-heading)),dt*(small?.42:state==DROP?.28*releaseTurn:.23)),wrap(yaw-heading));
            heading+=step;
            double alpha=1-exp(-dt*.95);
            velocity=velocity.toward(pos.minus(last).times(1/dt),alpha);
            turn+=(step/dt-turn)*alpha;
        }
        if((state==AIR || state==RETURN) && state!=previous){
            for(int j=0;j<8;j++)release[j]=reset?Anatomy.toe(j):feet[j];
        }
        if(state==RECOVER && previous!=RECOVER){
            contactTime=now-age;
            descending=(previous==AIR || previous==DROP) && !reset && pos.y()<last.y()-.001;
        }
        if(state!=RECOVER)descending=false;
        if(descending && dt>0){
            descending=pos.y()<last.y()-.001 && age<4;
            contactTime=now;
            reset=true;
        }
        if(walking && !descending){
            if(previous==AIR || (!floor && (previous==DROP || previous==RETURN))){
                reset=true;velocity=ZERO;turn=0;
            }
            // Catch up the stance clock in small increments even at very low render FPS.
            int steps=reset?1:max(1,(int)ceil(dt*5));
            double finalHeading=heading;
            for(int i=1;i<=steps;i++){
                double f=(double)i/steps;
                heading=i==steps?finalHeading:initialHeading+(finalHeading-initialHeading)*f;
                walk(i==steps?pos:last.toward(pos,f),now-dt*(1-f),max(0,dt)/steps,reset,surface);
            }
        }else{
            sway=energy=0;
            for(int j=0;j<8;j++){feet[j]=Anatomy.toe(j);planted[j]=null;}
        }
        last=pos;lastTime=now;previous=state;
        flip=floor?1:switch(state){
            case REST -> 0;
            case DROP -> ease((age-5)/13);
            case RETURN -> 1-ease((age-1)/12);
            default -> 1;
        };
        suspended=silk=travel=0;
        boolean climbing=state==RETURN;
        if(!floor && roof!=null && (state==DROP || climbing)){
            double gap=roof.y()-Chamber.HEIGHT-pos.y();
            travel=clamp(gap/(8-Chamber.HEIGHT));
            flip=ease((travel-.20)/.60);
            suspended=sin(PI*flip);
            silk=climbing?ease(age/4)*ease(travel/.12):1-ease((travel-.80)/.20);
        }
        double load=0,drive=0,wind=0,land=0,hang=0;
        snap=gape=charge=pulse=fold=brace=recoil=0;
        switch(state){
            case LEAP -> {
                load=ease(age/12)*(1-ease((age-15)/3));
                drive=ease((age-15)/3);
                brace=load;
            }
            case AIR -> {
                drive=1-ease(age/6);
                fold=ease(age/5)*(1-ease((age-10)/6));
                brace=-ease((age-10)/5);
            }
            case BITE -> {
                wind=ease(age/6);
                snap=ease((age-6)/3);
                wind*=1-snap;gape=wind;
            }
            case WEB -> {
                charge=ease(age/12);
                gape=charge;
                wind=charge*(1-ease((age-11)/3));
                snap=.52*ease((age-11)/3);
            }
            case BROOD -> pulse=ease(age/4)*(.72-.28*cos(age*.91))*(1-ease((age-19)/3));
            case DROP,RETURN -> {
                fold=sin(PI*flip);
                if(!floor && roof!=null){
                    fold=ease(travel/.35)*ease((1-travel)/.35);
                    hang=sin(PI*clamp(travel*2));
                    load=climbing?.5*sin(PI*clamp(age/5)):0;
                }
            }
            case RECOVER -> {
                switch(recovery){
                    case AIR,DROP -> {
                        age=now-contactTime;
                        land=ease(age/1.45)*(1-ease((age-2)/5))-.22*sin(PI*clamp((age-6)/3));
                        brace=recovery==AIR?-(1-ease(age/4)):0;
                    }
                    case BITE -> snap=1-ease(age/7);
                    case WEB -> {
                        snap=.52*(1-ease(age/2));
                        recoil=sin(PI*clamp(age/8));
                        gape=1-ease(age/3);
                        charge=1-ease(age/2.7);
                    }
                    default -> {}
                }
            }
            default -> {}
        }
        curl=ease(death/14);
        double flinch=sin(PI*clamp(hurt/10))*(1-curl);
        double breath=.04*sin(time*.094)+.012*sin(time*.211);
        pitch=.025*sin(time*.08)+.12*drive+.1*wind-.125*snap-.11*pulse-.085*load+.06*land+.09*recoil;
        roll=.025*sin(time*.127)+.06*sway+.13*flinch+.22*curl+max(-.10,min(.10,turn*.7));
        scan=.065*sin(time*.069)*pow(cos(time*.022),4)*(1-energy)+.035*sway;
        offset=new V(.24*wind-.54*snap+.22*load-.19*drive+.23*recoil+.11*flinch,
            breath+.39*load-.24*drive+.37*land+.12*charge+.06*abs(sway)-.15*pulse+.39*curl-.16*hang,
            .09*sway+.048*sin(time*.083));
        for(int j=0;j<8;j++){
            int i=j%4,side=j<4?-1:1;
            V p=feet[j];
            double reach=i==0?1:i==1?.33:0;
            double tuck=fold*(1+.09*sin(time*.44+j));
            if(suspended>0){
                // Wave of flexion runs down each side. Rear legs tend the line.
                double stroke=sin(age*(climbing?.68:.38)+i*1.15+side*1.45);
                tuck*=1+.15*stroke;
                p=p.plus(new V(.19*stroke,-.13*stroke,-side*(i==3?.68:.23)).times(suspended));
            }
            double sweep=reach*(.78*gape+.45*snap);
            double kick=state==AIR?drive*(i-1.5)*.32:0;
            double reachBack=state==AIR?sin(PI*clamp((age-i*.31)/10)):0;
            feet[j]=new V(p.x()*(1-.32*tuck-.57*curl)-.46*reach*snap+kick+.24*(i-1.5)*reachBack,
                p.y()-.97*tuck-sweep-.12*reachBack-.57*curl-.13*pulse*(i==3?1:0),
                p.z()*(1-.32*tuck-.6*curl)+side*(.2*gape*reach-.13*min(0,brace)));
            if(!floor && roof!=null && (state==DROP || climbing)){
                double stagger=.042*(3-i)+.017*(side+1);
                double grip=ease((travel-stagger)/.18)*ease((.98-travel)/.21);
                feet[j]=feet[j].plus(new V(0,-.17*grip,-side*.12*grip));
            }
            if((state==AIR || (state==RETURN && !floor)) && release[j]!=null){
                double delay=.24*i;
                feet[j]=release[j].toward(feet[j],ease((age-delay)/2.8));
            }
        }
    }
}
