package io.github.jvfl2006.industrialelectrodynamics.physics;

public final class SourceModelSmoke {
    private static void check(boolean value) { if (!value) throw new AssertionError(); }
    private static void close(double a, double b) { if (Math.abs(a-b)>1e-8*Math.max(1,Math.abs(b))) throw new AssertionError(a+" != "+b); }
    public static void main(String[] args) {
        var ac = new SourceSettings(true, 0, 240, 60, 35, .01, 100);
        var a = new PersistentSourceModel(); var b = new PersistentSourceModel();
        a.configure(ac); b.configure(ac);
        double dt = 1.0/2400;
        for (int k=0;k<24000;k++) {
            var x=a.begin(dt); var y=b.begin(dt); close(x.voltage(),y.voltage());
            double i=x.voltage()/((double)x.resistance()+10), v=i*10;
            check(a.finish(x,true,v,i)); check(b.finish(y,true,v,i));
            check(!a.finish(x,true,v,i));
            if (k%37==0) { var restored=new PersistentSourceModel(); restored.restore(b.snapshot()); b=restored; }
        }
        close(a.snapshot().deliveredJ(),b.snapshot().deliveredJ()); close(a.snapshot().internalLossJ(),b.snapshot().internalLossJ());
        close(a.snapshot().angle(),b.snapshot().angle()); close(a.reading().rmsVolts(),240*10/10.01);
        var dc = new SourceSettings(true,24,0,0,0,1,5);
        a.configure(dc); var step=a.begin(.01); check(a.finish(step,true,18,6)); check(a.tripped());
        var restored=new PersistentSourceModel(); restored.restore(a.snapshot()); check(restored.tripped()); check(!restored.begin(.01).energized());
        a.configure(ac); step=a.begin(.01); check(!step.energized()); check(!a.finish(step,true,240,1));
        a.configure(dc); step=a.begin(.01); a.configure(dc.withEnabled(false)); check(!a.finish(step,true,24,1));
        a.configure(dc); step=a.begin(.01); check(!a.finish(step,false,24,1)); check(!a.tripped());
        a.configure(dc); step=a.begin(.01); check(!a.finish(step,true,Double.NaN,1)); check(a.tripped());
        System.out.println("PASS: 24000 AC steps, 649 snapshot handoffs, no duplicate energy, RMS, DC trip, invalid and stale steps");
    }
}
