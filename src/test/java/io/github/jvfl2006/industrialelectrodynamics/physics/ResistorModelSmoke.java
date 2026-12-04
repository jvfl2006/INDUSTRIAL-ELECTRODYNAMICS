package io.github.jvfl2006.industrialelectrodynamics.physics;

public final class ResistorModelSmoke {
    private static void check(boolean value) { if (!value) throw new AssertionError(); }
    private static void close(double a,double b) { if (Math.abs(a-b)>1e-9*Math.max(1,Math.abs(b))) throw new AssertionError(a+" != "+b); }
    public static void main(String[] args) {
        var p=new ResistorPhysics.Profile(1,100,10,100,100,10,50,50,200,.004,"test");
        var a=new PersistentResistorModel(p); var b=new PersistentResistorModel(p);
        var expected=ResistorPhysics.State.COLD; double dt=.005;
        for(int tick=0;tick<1000;tick++) {
            for(int sub=0;sub<10;sub++) {
                if(tick>=800) break;
                var x=a.begin();var y=b.begin(); close(x.resistance(),y.resistance());
                double v=20,i=v/x.resistance();
                expected=ResistorPhysics.advance(p,expected,v,i,dt);
                check(a.finish(x,true,v,i,dt));check(b.finish(y,true,v,i,dt));check(!a.finish(x,true,v,i,dt));
                if(tick%13==0 && sub==4){var next=new PersistentResistorModel(p);next.restore(b.snapshot());b=next;}
            }
            if(tick>=800)expected=ResistorPhysics.advance(p,expected,0,0,.05);
            a.endTick(tick); b.endTick(tick); a.endTick(tick);
            close(a.heat().celsius(),expected.celsius());close(a.heat().energy(),expected.energy());
            close(a.heat().celsius(),b.heat().celsius());close(a.heat().energy(),b.heat().energy());
        }
        check(a.heat().celsius()<35); check(a.heat().energy()>0);
        var s=a.begin();check(a.finish(s,true,10000,1000,.05));check(a.heat().failed());
        var restored=new PersistentResistorModel(p);restored.restore(a.snapshot());check(restored.heat().failed());close(restored.begin().resistance(),ResistorPhysics.OPEN_R);
        try{restored.configure(5);throw new AssertionError("failed resistor reconfigured");}catch(IllegalArgumentException expectedError){}
        System.out.println("PASS: 8000 powered substeps, 200 idle ticks, 62 partial-tick handoffs, duplicate callbacks, thermal trajectory and permanent failure");
    }
}
