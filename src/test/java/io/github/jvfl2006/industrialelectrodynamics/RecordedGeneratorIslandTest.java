package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.AcShaftDrive;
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
    @org.junit.jupiter.api.Test
    void recordedCascadeWithControlledDcExcitationRecoversToSynchronousSpeed() throws Exception {
        var f=fixture();
        var source=UUID.fromString("ecaa1f56-9e30-45f0-a7dd-1f74ffe02b2e");
        var drive=new AcShaftDrive.Input(-1680,-1680,1671.33);
        var excitation=new LinkedHashMap<UUID,Double>();for(var id:f.windings())excitation.put(id,1.0/3);
        try(var grid=new EmbeddedPermanentGrid()){
            grid.importAll(f.devices(),f.cables());
            double rpm=-5.2108564376831055, sum=0;int count=0;
            // A real source command, not an artificial change to electromagnetic torque.
            grid.configureSource(source,new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(true,120,0,0,0,.01,100));
            boolean ramp=false;
            for(int tick=0;tick<240;tick++){
                if(rpm< -1600&&!ramp){
                    grid.configureSource(source,new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(true,600,0,0,0,.01,100));
                    ramp=true;
                }
                double field=f.windings().stream().mapToDouble(grid::generatorField).sum()/3;
                grid.generatorDriveExcited(GEN,rpm,16.2,field,8,List.of(drive),2,excitation);
                grid.tick(tick,128);
                assertFalse(grid.suspended(GEN),"DC excitation tick "+tick+" "+grid.numericalDiagnostic(GEN));
                var result=grid.committedAcDrive(GEN);assertNotNull(result);
                rpm=result.endRpm();
                if(tick>=140){sum+=rpm;count++;assertTrue(rpm< -1500,"DC recovery lost speed: "+rpm);}
            }
            assertTrue(ramp,"DC starter did not reach synchronous speed");
            System.out.printf(Locale.ROOT,"RECORDED DC START mean=%f panel=%s%n",sum/count,grid.livePanel(GEN));
            assertTrue(sum/count< -1600&&sum/count> -1720,"DC loaded speed "+sum/count);
            var panel=grid.livePanel(GEN);
            assertTrue(Math.abs(panel.getDouble("fieldMean"))>100,"DC excitation must remain present after acceleration");
            assertTrue(panel.getDouble("fieldMax")-panel.getDouble("fieldMin")<1,"DC field must remain steady");
            assertTrue(panel.getDouble("energyResidualJ")<.1);
        }
    }
    @ParameterizedTest @ValueSource(booleans={false,true})
    void recordedGroundedCascadeReconnect(boolean stalledStart) throws Exception {
        var f=fixture();var attached=f.cables().stream().filter(c->c.a().device().equals(GEN)||c.b().device().equals(GEN)).toList();
        assertEquals(2,attached.size());
        var rest=f.cables().stream().filter(c->!attached.contains(c)).toList();
        var drive=new AcShaftDrive.Input(-1680,-1680,1671.33);
        var excitation=new LinkedHashMap<UUID,Double>();for(var id:f.windings())excitation.put(id,1.0/3);
        try(var grid=new EmbeddedPermanentGrid()){
            grid.importAll(f.devices(),stalledStart?f.cables():rest);double rpm=stalledStart?-5.2108564376831055:-1680;
            double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY,sum=0,minField=Double.POSITIVE_INFINITY,maxField=Double.NEGATIVE_INFINITY;
            int count=0,reversed=0;double initialField=f.windings().stream().mapToDouble(grid::generatorField).sum()/3;
            for(int tick=0;tick<240;tick++){
                if(tick==20&&!stalledStart)grid.editTopology(List.of(),List.of(),List.of(),attached);
                double field=f.windings().stream().mapToDouble(grid::generatorField).sum()/3;
                minField=Math.min(minField,field);maxField=Math.max(maxField,field);
                grid.generatorDriveExcited(GEN,rpm,16.2,field,8,List.of(drive),2,excitation);
                grid.tick(tick,128);
                assertFalse(grid.suspended(GEN),"recorded island tick "+tick+" "+grid.numericalDiagnostic(GEN));
                var result=grid.committedAcDrive(GEN);assertNotNull(result,"tick "+tick);
                rpm=result.endRpm();
                if(tick==20)assertEquals(54,grid.status().islands(),"the complete recorded graph must be restored");
                if(tick>=20){var panel=grid.livePanel(GEN);assertTrue(panel.getBoolean("resolvedExcitation"));assertTrue(panel.getDouble("fieldMin")< -100&&panel.getDouble("fieldMax")>100,"60 Hz excitation must retain both polarities: "+panel);}
                if(tick%20==0)System.out.printf(Locale.ROOT,"REPLAY dynamic=%s tick=%d rpm=%f field=%f torque=%f panel=%s%n",stalledStart,tick,rpm,field,result.reactionTorque(),grid.livePanel(GEN));
                if(tick>=140){min=Math.min(min,rpm);max=Math.max(max,rpm);sum+=rpm;count++;if(rpm>0)reversed++;}
            }
            System.out.printf(Locale.ROOT,"RECORDED REPLAY dynamic=%s initialField=%f fieldRange=%f..%f rpmRange=%f..%f mean=%f reversed=%d%n",stalledStart,initialField,minField,maxField,min,max,sum/count,reversed);
            assertEquals(0,reversed,"recorded cascade sustained reverse rotation");
            // This is deliberately AC excitation, not a DC synchronous field.
            // Require recovery from the recorded stalled state and a stable
            // loaded equilibrium, not an arbitrary near-synchronous speed.
            assertTrue(sum/count < -1000 && sum/count >= -1685,"recorded AC field speed collapse: mean "+sum/count);
            assertTrue(max-min<60,"recorded AC field unstable speed range "+min+".."+max);
            var panel=grid.livePanel(GEN);
            assertTrue(Math.abs(panel.getDouble("fieldMean"))<1,"AC excitation must not acquire a DC offset");
            assertTrue(panel.getDouble("fieldRms")>140&&panel.getDouble("fieldRms")<170,"recorded AC field RMS");
            assertTrue(panel.getDouble("energyResidualJ")<.1);
        }
    }
}
