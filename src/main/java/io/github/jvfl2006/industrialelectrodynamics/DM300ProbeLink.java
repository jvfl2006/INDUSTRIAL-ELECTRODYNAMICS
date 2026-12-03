package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.DM300ProbeMath;
import net.minecraft.server.level.ServerLevel;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;
import org.patryk3211.powergrid.electricity.sim.solver.IResidualAdder;
import org.patryk3211.powergrid.electricity.sim.solver.IStaticResidual;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

/** Nonserialized physical measurement branch. The session owns its entire lifetime. */
final class DM300ProbeLink implements AutoCloseable {
    private final ServerLevel level;final Branch branch;private boolean closed;
    private DM300ProbeLink(ServerLevel l,Branch branch){level=l;this.branch=branch;}
    static DM300ProbeLink create(ServerLevel l,BlockWireEndpoint a,BlockWireEndpoint b,DM300Mode mode){
        if(a==null||b==null||!l.hasChunkAt(a.getPos())||!l.hasChunkAt(b.getPos()))return null;
        var ba=a.getElectricBehaviour(l);var bb=b.getElectricBehaviour(l);
        if(ba==null||bb==null||ba.isPaused()||bb.isPaused())return null;
        var x=a.getNode(l);var y=b.getNode(l);
        if(x==null||y==null||x==y)return null;
        var world=GlobalElectricNetworks.getWorldNetworks(l);var network=world.prepareForConnection(a,b);
        if(network==null)return null;var branch=new Branch(x,y,mode);network.addWire(branch);world.setDirty();
        return new DM300ProbeLink(l,branch);
    }
    boolean valid(ServerLevel l,BlockWireEndpoint a,BlockWireEndpoint b){
        if(closed||l!=level||a==null||b==null||!l.hasChunkAt(a.getPos())||!l.hasChunkAt(b.getPos()))return false;
        var ba=a.getElectricBehaviour(l);var bb=b.getElectricBehaviour(l);
        var n=branch.getNetwork();return ba!=null&&bb!=null&&!ba.isPaused()&&!bb.isPaused()&&n!=null
            &&a.getNode(l)==branch.red&&b.getNode(l)==branch.black&&branch.red.getNetwork()==n&&branch.black.getNetwork()==n;
    }
    @Override public void close(){
        if(closed)return;closed=true;var network=branch.getNetwork();
        if(network!=null){branch.remove();var world=GlobalElectricNetworks.getWorldNetworks(level);world.scheduleIslandDiscovery(network);world.setDirty();}
    }
    record Result(String status,double value,double volts,double amps,double hz,long timestamp){
        static Result state(String s){return new Result(s,Double.NaN,0,0,0,System.nanoTime());}
    }
    static final class Branch extends MonitoredResistance implements IOuterHook,IStaticResidual {
        private static final double INPUT_R=10_000_000, SHUNT_R=.005;
        private final IElectricNode red,black;private final DM300Mode mode;
        private int stage;private volatile String fault="";private volatile boolean ready;
        private volatile Result result=Result.state("SAMPLING");
        private double elapsed,peak,emf,historyCurrent,testR=3000,testHz,angle,settle,measure,shuntSquare;
        private double vSum,iSum,vMin=Double.POSITIVE_INFINITY,vMax=Double.NEGATIVE_INFINITY,vr,vi,ir,ii;
        Branch(IElectricNode red,IElectricNode black,DM300Mode mode){super(INPUT_R,red,black);this.red=red;this.black=black;this.mode=mode;}
        @Override public boolean isSource(){return mode.activeTest();}
        private int sign(){return getNode1()==red?1:-1;}
        private double voltage(){return red.getVoltage()-black.getVoltage();}
        double amps(){return sign()*current();}
        boolean ready(){return ready&&!failed();}
        boolean failed(){return !fault.isEmpty();}
        String fault(){return fault;}
        Result result(){
            var r=result;
            return failed()||System.nanoTime()-r.timestamp()<1_500_000_000L?r:Result.state("SAMPLING");
        }
        private void fail(String s){fault=s;ready=false;result=Result.state(s);}
        @Override public void preSolve(){
            double r=failed()?1e12:INPUT_R;emf=0;
            if(!failed()&&stage==1){
                if(mode.shunt())r=SHUNT_R;
                else if(mode.activeTest()){
                    if(mode==DM300Mode.CAP||mode==DM300Mode.IND){
                        r=10;double dt=getNetwork().getDeltaTime();
                        if(testHz==0&&dt>0)testHz=Math.min(10,1/(32*dt));
                        if(testHz>0&&testHz*dt>1d/24){fail("BANDWIDTH");r=1e12;}else emf=Math.sin(angle);
                    }else{r=testR;emf=3;}
                }
            }
            if(getResistance()!=r)setResistance(r);
            historyCurrent=-sign()*emf/r;
        }
        @Override public void addStaticResidual(IResidualAdder rhs){
            if(historyCurrent==0)return;
            if(node1!=null&&node1.getIndex()>=0)rhs.add(node1.getIndex(),-historyCurrent);
            if(node2!=null&&node2.getIndex()>=0)rhs.add(node2.getIndex(),historyCurrent);
        }
        @Override public double current(){return super.current()+historyCurrent;}
        @Override public void flipNodes(){super.flipNodes();historyCurrent=-historyCurrent;}
        @Override public void postUpperSolve(){
            if(failed())return;
            if(getNetwork()==null||!isConverged()){
                if(mode.activeTest()||mode.shunt()){stage=0;ready=false;elapsed=peak=settle=shuntSquare=0;angle=testHz=0;testR=3000;resetWindow();result=Result.state("SAMPLING");}
                return;
            }
            double dt=getNetwork().getDeltaTime(),v=voltage(),i=amps();
            if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0){fail("UNSTABLE");return;}
            if(!mode.activeTest()&&!mode.shunt()){
                if(Math.abs(v)>Math.sqrt(2)*1500){fail("OL");return;}
                return;
            }
            if(stage==0){
                elapsed+=dt;peak=Math.max(peak,Math.abs(v));
                if(mode.activeTest()&&peak>.1){fail("LIVE");return;}
                if(mode.shunt()&&peak>50){fail("OL");return;}
                if(elapsed>=.25){stage=1;elapsed=0;ready=mode.shunt();}
                return;
            }
            if(mode.shunt()){
                double max=mode==DM300Mode.SHUNT_DC?20:20*Math.sqrt(2);
                if(Math.abs(i)>max){fail("FUSE");return;}
                elapsed+=dt;shuntSquare+=i*i*dt;if(elapsed>=.1){if(Math.sqrt(shuntSquare/elapsed)>20){fail("FUSE");return;}elapsed=shuntSquare=0;}
                return;
            }
            // Reject voltage inconsistent with the limited internal excitation.
            if(Math.abs(v)>3.3||(mode!=DM300Mode.CAP&&mode!=DM300Mode.IND&&v<-.3)){fail("LIVE");return;}
            if(mode==DM300Mode.CAP||mode==DM300Mode.IND){reactive(v,-i,dt);return;}
            settle+=dt;if(settle<.15)return;
            measure+=dt;vSum+=v*dt;iSum-=i*dt;vMin=Math.min(vMin,v);vMax=Math.max(vMax,v);
            if(measure<.25)return;
            double av=vSum/measure,ai=iSum/measure;
            if(mode==DM300Mode.OHMS&&av>2.7&&testR<30e6){
                testR*=100;settle=0;resetWindow();return;
            }
            if(vMax-vMin>Math.max(.005,Math.abs(av)*.025)){
                result=Result.state("UNSTABLE");resetWindow();return;
            }
            double value=mode==DM300Mode.DIODE?(av<=2.7&&ai>=1e-5?Math.max(0,av):Double.NaN):DM300ProbeMath.resistance(av,ai);
            String status=Double.isFinite(value)&&value<=mode.limit?"TEST OK":"OL";
            result=new Result(status,value,av,ai,0,System.nanoTime());resetWindow();
        }
        private void resetWindow(){measure=vSum=iSum=vr=vi=ir=ii=0;vMin=Double.POSITIVE_INFINITY;vMax=Double.NEGATIVE_INFINITY;}
        private void reactive(double v,double i,double dt){
            if(testHz<=0){fail("BANDWIDTH");return;}
            double phase=angle;angle=Math.IEEEremainder(angle+2*Math.PI*testHz*dt,2*Math.PI);
            settle+=dt;if(settle<2/testHz)return;
            // Lock-in measurement over a fixed number of excitation cycles.
            double weight=Math.min(dt,Math.max(0,3/testHz-measure));
            vr+=v*Math.cos(phase)*weight;vi-=v*Math.sin(phase)*weight;
            ir+=i*Math.cos(phase)*weight;ii-=i*Math.sin(phase)*weight;measure+=weight;
            if(measure<3/testHz-1e-10)return;
            var z=DM300ProbeMath.impedance(vr,vi,ir,ii);
            double value=mode==DM300Mode.CAP?DM300ProbeMath.capacitance(z.reactance(),testHz):DM300ProbeMath.inductance(z.reactance(),testHz);
            String status=!Double.isFinite(value)?"NO REACTANCE":value>mode.limit?"OL":"TEST OK";
            result=new Result(status,value,Math.hypot(vr,vi)*2/measure,Math.hypot(ir,ii)*2/measure,testHz,System.nanoTime());resetWindow();
        }
    }
}
