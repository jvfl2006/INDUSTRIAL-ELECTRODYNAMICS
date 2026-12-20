package io.github.jvfl2006.industrialelectrodynamics;

import java.nio.file.*;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityBaselineTest.*;

class Renewed5MixedRecoveryTest {
    @TempDir Path dir;
    @org.junit.jupiter.api.BeforeAll static void version(){net.minecraft.SharedConstants.tryDetectVersion();}
    private CompoundTag mixed(){
        try(var o=owner()){
            var tag=o.save(new CompoundTag());var graph=tag.getCompound("Grid");
            for(var e:graph.getList("Devices",10)){
                var d=(CompoundTag)e;
                if(d.getUUID("Id").equals(id(1)))d.putString("Type","dc_dc:INDUSTRIAL");
                if(d.getUUID("Id").equals(id(2)))d.remove("State");
            }
            return tag;
        }
    }
    @Test void composedRecoveryPreservesOriginalBackupAndIndependentEnergy()throws Exception{
        var dirty=mixed();var original=dirty.copy();var path=dir.resolve("ied_native_authority_v1.dat");
        var root=new CompoundTag();root.put("data",dirty);NbtIo.writeCompressed(root,path.toFile());
        byte[] raw=Files.readAllBytes(path);
        try(var recovered=DcDcSaveRescue.load(dirty,path)){
            assertTrue(recovered.healthy(),recovered.failure());assertTrue(recovered.recoveryBlocked(id(1)));assertTrue(recovered.recoveryBlocked(id(2)));
            assertTrue(recovered.retiredCable(id(11)));assertTrue(recovered.retiredCable(id(12)));
            assertEquals(2,recovered.grid().status().devices());assertEquals(2,recovered.grid().status().cables());
            double before=energy(recovered);assertTrue(advance(recovered,2));assertTrue(energy(recovered)>before);
        }
        assertEquals(original,dirty);
        try(var files=Files.list(dir)){var backups=files.filter(p->p.toString().endsWith(".bak")).toList();assertEquals(1,backups.size());assertArrayEquals(raw,Files.readAllBytes(backups.get(0)));}
        var persisted=NbtIo.readCompressed(path.toFile()).getCompound("data");
        assertFalse(persisted.getList("RecoveryEvidence",10).isEmpty());
        try(var recovered=NativeAuthoritySavedData.load(persisted)){
            assertTrue(recovered.healthy(),recovered.failure());assertTrue(recovered.recoveryBlocked(id(1)));assertTrue(recovered.recoveryBlocked(id(2)));
            double before=energy(recovered);assertTrue(advance(recovered,2));assertTrue(energy(recovered)>before);
        }
    }
    @Test void ambiguousDuplicateStillPreservesUnmodifiedFile()throws Exception{
        var dirty=mixed();var graph=dirty.getCompound("Grid");var list=graph.getList("Devices",10);var duplicate=list.getCompound(0).copy();duplicate.putLong("Pos",6543);list.add(duplicate);
        var path=dir.resolve("ied_native_authority_v1.dat");var root=new CompoundTag();root.put("data",dirty);NbtIo.writeCompressed(root,path.toFile());byte[] raw=Files.readAllBytes(path);
        try(var rejected=DcDcSaveRescue.load(dirty,path)){assertFalse(rejected.healthy());}
        assertArrayEquals(raw,Files.readAllBytes(path));
    }
}
