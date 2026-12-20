package io.github.jvfl2006.industrialelectrodynamics;

import java.nio.file.*;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityBaselineTest.*;

class NativeSaveRecordRecoveryTest {
    @TempDir Path dir;
    @org.junit.jupiter.api.BeforeAll static void init(){net.minecraft.SharedConstants.tryDetectVersion();}
    @Test void archiveAndFenceBadDeviceAcrossDiskRoundTrip() throws Exception {
        CompoundTag original;double before;
        try(var o=owner()){before=energy(o);original=o.save(new CompoundTag());}
        var bad=original.getCompound("Grid").getList("Devices",10).stream().map(e->(CompoundTag)e)
            .filter(e->e.getUUID("Id").equals(id(2))).findFirst().orElseThrow();
        bad.remove("State");
        var path=dir.resolve("ied_native_authority_v1.dat");var root=new CompoundTag();root.put("data",original);
        NbtIo.writeCompressed(root,path.toFile());byte[] raw=Files.readAllBytes(path);
        try(var recovered=NativeAuthoritySavedData.loadFromWorld(original,path)){
            assertTrue(recovered.healthy(),recovered.failure());assertTrue(recovered.recoveryBlocked(id(2)));
            assertTrue(recovered.retiredCable(id(11)));assertTrue(recovered.retiredCable(id(12)));
            assertTrue(recovered.grid().deviceSpec(id(2)).isEmpty());
            assertTrue(advance(recovered,2));assertTrue(energy(recovered)>before);
        }
        try(var files=Files.list(dir)){
            var backup=files.filter(p->p.getFileName().toString().endsWith(".bak")).findFirst().orElseThrow();
            assertArrayEquals(raw,Files.readAllBytes(backup));
        }
        var clean=NbtIo.readCompressed(path.toFile()).getCompound("data");
        assertFalse(clean.getList("RecoveryEvidence",10).isEmpty());
        try(var restored=NativeAuthoritySavedData.load(clean)){
            assertTrue(restored.healthy(),restored.failure());assertTrue(restored.recoveryBlocked(id(2)));
        }
    }
    @Test void conflictingDuplicateDoesNotChooseArbitrarily(){
        CompoundTag original;try(var o=owner()){original=o.save(new CompoundTag());}
        var list=original.getCompound("Grid").getList("Devices",10);var copy=list.getCompound(0).copy();copy.putLong("Pos",42);list.add(copy);
        try(var rejected=NativeAuthoritySavedData.load(original)){assertFalse(rejected.healthy());assertEquals(original,rejected.save(new CompoundTag()));}
    }
}
