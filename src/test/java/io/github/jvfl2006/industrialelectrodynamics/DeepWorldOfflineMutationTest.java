package io.github.jvfl2006.industrialelectrodynamics;
import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="IED_DEEP_SAVE_MUTATION",matches="unknown|dcdc|mixed")
class DeepWorldOfflineMutationTest {
    @Test void corruptOnlyDisposableWorldAfterCleanShutdown()throws Exception{
        Path world=Path.of("run","ied_deep_recovery_world").toAbsolutePath();
        var manifestPath=world.resolve("deep-manifest.nbt");
        var path=world.resolve("data/ied_native_authority_v1.dat");
        assertTrue(Files.isRegularFile(manifestPath));assertTrue(Files.isRegularFile(path));
        var manifest=NbtIo.readCompressed(manifestPath.toFile());var root=NbtIo.readCompressed(path.toFile());
        var nativeData=root.getCompound("data");assertEquals("NATIVE",nativeData.getString("Owner"));
        var cp=nativeData.getCompound("Grid");var records=manifest.getList("Circuits",10);assertEquals(5,records.size());
        String kind=System.getenv("IED_DEEP_SAVE_MUTATION");
        var damaged=new HashSet<UUID>();var retire=new ListTag();int changed=0;
        for(int j=0;j<5;j++){
            var e=records.getCompound(j);var a=e.getUUID("Source");var b=e.getUUID("Load");
            boolean bad=j==2||("mixed".equals(kind)&&j==3);
            e.putBoolean("Damaged",bad);
            for(var entry:cp.getList("Devices",10)){
                var d=(CompoundTag)entry;var id=d.getUUID("Id");
                if(id.equals(a))e.putDouble("J",d.getCompound("State").getCompound("IEDSource").getDouble("DeliveredJ"));
                if(bad&&id.equals(b)){
                    d.putString("Type",("dcdc".equals(kind)||("mixed".equals(kind)&&j==2))?"dc_dc:INDUSTRIAL":"DEEP_UNKNOWN_DEVICE");
                    damaged.add(b);changed++;
                }
            }
        }
        assertEquals("mixed".equals(kind)?2:1,changed);
        for(var entry:cp.getList("Cables",10)){
            var c=(CompoundTag)entry;
            if(damaged.contains(c.getUUID("A"))||damaged.contains(c.getUUID("B")))retire.add(NbtUtils.createUUID(c.getUUID("Id")));
        }
        assertEquals(2*changed,retire.size());
        manifest.put("Retire",retire);NbtIo.writeCompressed(manifest,manifestPath.toFile());
        Files.copy(path,world.resolve("deep-clean-original.bin"));
        NbtIo.writeCompressed(root,path.toFile());
        Files.copy(path,world.resolve("deep-corrupt-original.bin"));
        System.out.println("IED_DEEP_WORLD_MUTATION: "+kind+" damaged="+changed+" incidentCables="+retire.size());
    }
}
