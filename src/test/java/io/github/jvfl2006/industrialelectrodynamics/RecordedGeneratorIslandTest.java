package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.TagParser;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

/** Replay the full electrical island rather than a synthetic transformer cascade.
 * Source: recorded timeline 433533, entire initial graph (182 devices, 18 cables).
 * Original physical cable resistances and persisted device states; world-level
 * shaft sampling is reproduced explicitly, not claimed as a graphical game test.
 */
class RecordedGeneratorIslandTest {
    private static final UUID GEN=UUID.fromString("d1437cf3-7502-481c-b356-48abcbf5db44");
    private static final Pattern DEVICE=Pattern.compile("DEVICE (\\S+) @ (-?\\d+), (-?\\d+), (-?\\d+) id=([0-9a-f-]+) resident=.*");
    private static final Pattern CABLE=Pattern.compile("CABLE ([0-9a-f-]+) Terminal\\[device=([0-9a-f-]+), index=(\\d+)\\] -> Terminal\\[device=([0-9a-f-]+), index=(\\d+)\\] R_ohm=([^ ]+).*");
    private record Fixture(List<EmbeddedPermanentGrid.Device> devices,List<EmbeddedPermanentGrid.Cable> cables,List<UUID> windings){}
    private static Fixture fixture() throws Exception {
        var devices=new ArrayList<EmbeddedPermanentGrid.Device>();
        var cables=new ArrayList<EmbeddedPermanentGrid.Cable>();var windings=new ArrayList<UUID>();
        var resource=Objects.requireNonNull(RecordedGeneratorIslandTest.class.getResourceAsStream("/regression/recorded-grounded-generator-island.txt"));
        try(var in=new BufferedReader(new InputStreamReader(resource,StandardCharsets.UTF_8))){
            for(String line;(line=in.readLine())!=null;){
                if(line.startsWith("DEVICE ")){
                    var m=DEVICE.matcher(line);assertTrue(m.matches(),line);
                    var type=m.group(1);var pos=new BlockPos(Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3)),Integer.parseInt(m.group(4)));
                    var id=UUID.fromString(m.group(5));String next=in.readLine();assertNotNull(next);assertTrue(next.startsWith("CHECKPOINT "));
                    var state=TagParser.parseTag(next.substring("CHECKPOINT ".length()));
                    devices.add(new EmbeddedPermanentGrid.Device(id,pos.asLong(),type,state));
                    if(type.equals(EmbeddedGeneratorDevices.WINDING))windings.add(id);
                }else if(line.startsWith("CABLE ")){
                    var m=CABLE.matcher(line);assertTrue(m.matches(),line);
                    cables.add(new EmbeddedPermanentGrid.Cable(UUID.fromString(m.group(1)),
                        new EmbeddedPermanentGrid.Terminal(UUID.fromString(m.group(2)),Integer.parseInt(m.group(3))),
                        new EmbeddedPermanentGrid.Terminal(UUID.fromString(m.group(4)),Integer.parseInt(m.group(5))),Double.parseDouble(m.group(6))));
                }
            }
        }
        assertEquals(182,devices.size());assertEquals(18,cables.size());assertEquals(96,windings.size());
        return new Fixture(devices,cables,windings);
    }
    /** Independently exercise the original high-voltage transformer parameters
     * and measured drive/excitation settings, with T2/T3 disconnected as in Test 1.
     * World arcs are deliberately not synthesized: this is an electrical-model regression. */
    @org.junit.jupiter.api.Test void testOneIsolatedTransformerWithResolvedExcitation() throws Exception {
        var f=fixture();var transformer=UUID.fromString("a7790af5-90ef-4bcc-adba-f7b06017f914");
        var t2=Set.of(UUID.fromString("f686f92f-6472-4485-ab32-841dea2b344e"),UUID.fromString("e452e882-b2a0-4438-96ca-737ce097bf62"));
        var returnCable=UUID.fromString("59fdb94b-4920-4290-afe2-d0a49f4d36c9");
        var devices=new ArrayList<EmbeddedPermanentGrid.Device>();
        for(var d:f.devices()){
            var state=d.state().copy();
            if(d.id().equals(GEN)){
                var settings=new net.minecraft.nbt.CompoundTag();settings.putInt("poles",4);settings.putBoolean("enabled",true);
                settings.putDouble("voltageLimit",1e7);settings.putDouble("currentLimit",8000);settings.putDouble("temperatureLimit",1600);
                state.put("IEDGenerator",settings);
            }
            if(d.id().equals(transformer)){
                var tx=state.getCompound("IEDSupervisor");tx.remove("history");tx.remove("thermalLedger");
                tx.remove("copperLossJ");tx.remove("magnetizingLossJ");tx.remove("laminationLossJ");
                tx.remove("structureLossJ");tx.remove("insulationPeak");tx.remove("insulationTripped");tx.remove("insulationTripWinding");
            }
            if(d.type().equals("MULTIMETER"))state.putBoolean("IEDMeterHighVoltage",true);
            devices.add(new EmbeddedPermanentGrid.Device(d.id(),d.position(),d.type(),state));
        }
        var edges=f.cables().stream().filter(c->!t2.contains(c.id())).toList();
        var attach=edges.stream().filter(c->c.id().equals(returnCable)).toList();
        assertEquals(1,attach.size());
        var initial=edges.stream().filter(c->!c.id().equals(returnCable)).toList();
        var weights=new LinkedHashMap<UUID,Double>();for(var w:f.windings())weights.put(w,1.0/3);
        try(var grid=new EmbeddedPermanentGrid()){
            grid.importAll(devices,initial);
            double rpm=-1680,inertia=311639.8125,fieldMin=Double.POSITIVE_INFINITY,fieldMax=Double.NEGATIVE_INFINITY;
            double peak=0;
            for(int tick=0;tick<200;tick++){
                if(tick==18)grid.editTopology(List.of(),List.of(),List.of(),attach);
                double field=f.windings().stream().mapToDouble(grid::generatorField).sum()/3;
                grid.generatorDriveExcited(GEN,rpm,inertia,field,8,weights);
                grid.generatorThermal(GEN,io.github.jvfl2006.industrialelectrodynamics.physics.IndustrialCollectorThermal.forAssembly(0,8));
                grid.tick(tick,128);
                assertFalse(grid.suspended(GEN),"Test 1 collector tick "+tick+" "+grid.numericalDiagnostic(GEN));
                assertFalse(grid.suspended(transformer),"Test 1 transformer tick "+tick);
                var p=grid.livePanel(GEN);assertEquals("",p.getString("fault"),"Test 1 tick "+tick+" "+p);
                assertTrue(Double.isFinite(p.getDouble("reactionTorque")));
                peak=Math.max(peak,p.getDouble("peakCurrent"));
                var tx=grid.livePanel(transformer);
                assertFalse(tx.getBoolean("insulationTripped"),"Test 1 transformer insulation tick "+tick);
                assertTrue(Double.isFinite(tx.getDouble("copperLossJ")));
                fieldMin=Math.min(fieldMin,p.getDouble("field"));fieldMax=Math.max(fieldMax,p.getDouble("field"));
                double omega=rpm*Math.PI/30;
                omega+=grid.generatorReaction(GEN)*.05/inertia;
                omega+=io.github.jvfl2006.industrialelectrodynamics.solverlab.RotationalDynamics.driveTorque(-1680*Math.PI/30,omega,inertia,500000,.05)*.05/inertia;
                rpm=omega*30/Math.PI;
            }
            var p=grid.livePanel(GEN);var tx=grid.livePanel(transformer);
            double shaft=p.getDouble("mechanicalJ");
            assertEquals(shaft,p.getDouble("electricalJ")+p.getDouble("lossJ")+p.getDouble("armatureStoredJ")+p.getDouble("armatureDampingJ")-p.getDouble("armatureStructureJ")+p.getDouble("unresolvedJ"),Math.max(.01,Math.abs(shaft)*1e-6));
            assertTrue(p.getDouble("electricalJ")>0);
            assertTrue(tx.getDouble("laminationLossJ")>0);
            assertTrue(p.contains("meanReactionTorque"),p.toString());
            assertTrue(rpm < -1500 && rpm>=-1680.1,"actual metric rotor remains stable: "+rpm);
            System.out.printf(Locale.ROOT,"IED TEST1 MODEL REPLAY: rpm=%f peak=%f A endFieldRange=%f..%f collector=%s transformer=%s%n",rpm,peak,fieldMin,fieldMax,p,tx);
        }
    }
    @ParameterizedTest @ValueSource(booleans={false,true})
    void historicalCollectorReconnectsWithRecordedCircuit(boolean metricInertia) throws Exception {
        final double inertia=metricInertia?8*io.github.jvfl2006.industrialelectrodynamics.physics.IndustrialRotorGeometry.inertiaKgM2(3)+.2:16.2;
        var f=fixture();var attached=f.cables().stream().filter(c->c.a().device().equals(GEN)||c.b().device().equals(GEN)).toList();
        assertEquals(2,attached.size());var rest=f.cables().stream().filter(c->!attached.contains(c)).toList();
        var devices=new ArrayList<EmbeddedPermanentGrid.Device>();
        for(var d:f.devices()){
            if(!d.id().equals(GEN)){devices.add(d);continue;}
            var state=d.state().copy();var settings=state.getCompound("IEDGenerator");settings.putDouble("voltageLimit",1e6);settings.putDouble("currentLimit",800);settings.putDouble("temperatureLimit",1e6);
            devices.add(new EmbeddedPermanentGrid.Device(d.id(),d.position(),d.type(),state));
        }
        try(var grid=new EmbeddedPermanentGrid()){
            grid.importAll(devices,rest);double rpm=-1680,sum=0,min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;int count=0;double initialEnergy=0;
            for(int tick=0;tick<240;tick++){
                if(tick==20){grid.editTopology(List.of(),List.of(),List.of(),attached);initialEnergy=grid.livePanel(GEN).getDouble("electricalJ");}
                double field=f.windings().stream().mapToDouble(grid::generatorField).sum()/3;
                grid.generatorDrive(GEN,rpm,inertia,field,8);grid.tick(tick,128);
                assertFalse(grid.suspended(GEN),"historical collector "+tick+" "+grid.numericalDiagnostic(GEN));
                double omega=rpm*Math.PI/30,reaction=grid.generatorReaction(GEN);
                if(omega!=0&&omega*reaction<0)reaction=Math.copySign(Math.min(Math.abs(reaction),Math.abs(omega)*inertia/.05),reaction);
                omega+=reaction*.05/inertia;omega+=io.github.jvfl2006.industrialelectrodynamics.solverlab.RotationalDynamics.brakeTorque(omega,inertia,2,.05)*.05/inertia;
                omega+=io.github.jvfl2006.industrialelectrodynamics.solverlab.RotationalDynamics.driveTorque(-1680*Math.PI/30,omega,inertia,1671.33,.05)*.05/inertia;
                rpm=omega*30/Math.PI;assertTrue(Double.isFinite(rpm));if(tick>=140){sum+=rpm;count++;min=Math.min(min,rpm);max=Math.max(max,rpm);}
            }
            var panel=grid.livePanel(GEN);System.out.printf(Locale.ROOT,"RESTORED 161 REPLAY inertia=%f mean=%f range=%f..%f outputDelta=%f panel=%s%n",inertia,sum/count,min,max,panel.getDouble("electricalJ")-initialEnergy,panel);
            assertEquals("",panel.getString("fault"));assertTrue(panel.getDouble("electricalJ")>initialEnergy,"collector must actually generate power");
            assertTrue(max<0,"no reversed tick-boundary rotation");// The legacy 16.2 kg m² and 1671 Nm profile is a deliberately undersized drive.
            // Physical iron loss and armature reactance change its equilibrium; do not require the old lossless speed.
            if(metricInertia)assertTrue(sum/count< -1500,"metric rotor loaded speed "+sum/count);
            else assertTrue(sum/count< -1&&min>=-1680.1,"undersized drive must remain bounded and retain direction "+sum/count);
            assertTrue(panel.getDouble("armatureAuditJ")<Math.max(.01,Math.abs(panel.getDouble("mechanicalJ"))*1e-6));
        }
    }
}
