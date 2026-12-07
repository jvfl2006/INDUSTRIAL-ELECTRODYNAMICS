package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Torque-limited governor acting on the existing clutch. No ideal RPM source.
 * A fixed-speed prime mover must already supply the requested speed and power. */
public final class GovernorControl {
    private GovernorControl(){}
    public record Settings(double rpm,boolean droop,double droopFraction,double kp,double ki,double ramp){
        public Settings{if(!Double.isFinite(rpm)||rpm<10||rpm>7200||!Double.isFinite(droopFraction)||droopFraction<0||droopFraction>.15||!Double.isFinite(kp)||kp<0||kp>10||!Double.isFinite(ki)||ki<0||ki>10||!Double.isFinite(ramp)||ramp<.05||ramp>10)throw new IllegalArgumentException("Governor settings");}
    }
    public record State(double integral,double opening,boolean tripped){
        public State{if(!Double.isFinite(integral)||integral<0||integral>1||!Double.isFinite(opening)||opening<0||opening>1)throw new IllegalArgumentException("Governor state");}
        public static State fresh(){return new State(0,0,false);}
    }
    public record Command(State state,double targetRpm,double torqueLimit,boolean limited){}
    private static double clamp(double a){return Math.max(0,Math.min(1,a));}
    public static Command step(Settings s,State state,boolean enabled,double actual,double source,double available,double previousTorque,double dt){
        if(!Double.isFinite(actual)||!Double.isFinite(source)||!Double.isFinite(available)||available<0||!Double.isFinite(previousTorque)||!Double.isFinite(dt)||dt<=0)throw new IllegalArgumentException("Invalid governor sample");
        boolean trip=state.tripped||Math.abs(actual)>s.rpm*1.15;
        if(!enabled||trip||source==0||available==0)return new Command(new State(0,0,trip),0,0,true);
        double target=s.rpm*(1-(s.droop?s.droopFraction*clamp(Math.abs(previousTorque)/available):0));
        boolean limited=Math.abs(source)<target;target=Math.min(Math.abs(source),target);
        double error=(target-Math.copySign(1,source)*actual)/s.rpm;
        double raw=state.integral+s.kp*error;
        double integral=state.integral;
        if(raw<1&&raw>0||raw>=1&&error<0||raw<=0&&error>0)integral=clamp(integral+s.ki*error*dt);
        double opening=clamp(integral+s.kp*error);
        opening=Math.max(state.opening-s.ramp*dt,Math.min(state.opening+s.ramp*dt,opening));
        // A governor that throttles a clutch cannot actively brake an overspeed shaft.
        double torque=error<=0?0:available*opening;
        return new Command(new State(integral,opening,false),Math.copySign(target,source),torque,limited);
    }
}
