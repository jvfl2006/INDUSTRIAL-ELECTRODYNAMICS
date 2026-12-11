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
