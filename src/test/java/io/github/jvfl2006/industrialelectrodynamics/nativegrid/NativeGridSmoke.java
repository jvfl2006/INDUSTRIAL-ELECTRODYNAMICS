package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import java.util.Arrays;
import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;

/** Runs on a stock Java 17 JDK without Minecraft, Forge, Create or Power Grid. */
public final class NativeGridSmoke {
    private static void check(boolean x,String message){if(!x)throw new AssertionError(message);}
    private static void near(double expected,double actual,double relative,String what){
        check(Double.isFinite(actual)&&Math.abs(actual-expected)<=Math.max(1e-7,Math.abs(expected)*relative),what+": "+expected+" != "+actual);
    }
    public static void main(String[] args){
        for(int length:new int[]{2000,10000,50000})for(boolean ac:new boolean[]{false,true}){
            var grid=new NativeGrid();var bench=NativeBench.install(grid,new CableGeometry.Point(-24,80,-10),length,ac);
            double resistance=bench.cables().stream().mapToDouble(grid::resistance).sum();
            double expected=240/(100+.1+resistance);
            grid.tick();
            var load=grid.reading(bench.load()).orElseThrow();
            near(expected,load.rmsCurrent(),.0001,"current");
            near(expected*100,load.rmsVoltage(),.0001,"voltage");
            near(expected*expected*100,load.watts(),.0002,"load power");
            double cableJ=grid.cables().stream().mapToDouble(NativeGrid.Cable::joules).sum();
            near(load.watts()*.05+cableJ,grid.sources().get(0).state().deliveredJ(),.0002,"energy balance");
            check(cableJ>0,"cable heating");
            var snapshot=NativeGridCodec.write(grid);
            var restored=NativeGridCodec.read(snapshot);
            check(Arrays.equals(snapshot,NativeGridCodec.write(restored)),"deterministic restart");
            check(restored.cables().size()==2*((length+79)/80),"actual segments");
            check(restored.inChunk(-2,-1).contains(bench.cables().get(0)),"negative chunk index");
            check(restored.inChunks(CableGeometry.chunk(bench.end().x()),CableGeometry.chunk(bench.end().z()),2).contains(bench.cables().get(bench.cables().size()-1)),"remote chunk index");
            grid.tick();restored.tick();
            near(grid.reading(bench.load()).orElseThrow().watts(),restored.reading(bench.load()).orElseThrow().watts(),1e-8,"restart power");
            check(restored.removeCable(bench.cables().get(0)),"break cable");
            restored.tick();near(0,restored.reading(bench.load()).orElseThrow().rmsCurrent(),1e-6,"open circuit");
            try{NativeGridCodec.read(Arrays.copyOf(snapshot,snapshot.length-1));throw new AssertionError("truncated snapshot accepted");}
            catch(IllegalArgumentException expectedFailure){}
            System.out.printf("%d km %s: %d spans, %.4f V, %.4f A, %.4f W; restart/open/energy PASS%n",length/1000,ac?"AC":"DC",bench.cables().size(),load.rmsVoltage(),load.rmsCurrent(),load.watts());
        }
        var g=new NativeGrid();var a=java.util.UUID.randomUUID();var b=java.util.UUID.randomUUID();var cable=java.util.UUID.randomUUID();
        g.addTerminal(new NativeGrid.Terminal(a,new CableGeometry.Point(0,80,0)));
        g.addTerminal(new NativeGrid.Terminal(b,new CableGeometry.Point(3,80,0)));
        g.addCable(new NativeGrid.Cable(cable,a,b,CableProfile.IED_COPPER_16_INSULATED,100,false,false,0));
        g.tick();check(g.cable(cable).orElseThrow().insulationFailed(),"insulation failure");
        check(g.removeTerminal(a)&&g.cables().isEmpty()&&g.inChunk(0,0).isEmpty(),"terminal removal cleans spatial index");
        System.out.println("NATIVE GRID SMOKE PASS");
    }
}
