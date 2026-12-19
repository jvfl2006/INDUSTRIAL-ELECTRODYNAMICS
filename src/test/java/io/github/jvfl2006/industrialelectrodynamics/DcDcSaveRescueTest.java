package io.github.jvfl2006.industrialelectrodynamics;

import java.nio.file.*;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityBaselineTest.*;

class DcDcSaveRescueTest {
    @TempDir Path dir;
    // Standalone JUnit does not initialize the game's data version as Forge does.
    @org.junit.jupiter.api.BeforeAll static void initializeGameVersion(){net.minecraft.SharedConstants.tryDetectVersion();}
    private CompoundTag dirty(String type){
        try(var o=owner()){
            var tag=o.save(new CompoundTag());
            for(String key:java.util.List.of("Grid","Initial")){
                var g=tag.getCompound(key);
                var d=new CompoundTag();d.putUUID("Id",id(90));d.putLong("Pos",new net.minecraft.core.BlockPos(0,64,90).asLong());
                d.putString("Type",type);d.put("State",new CompoundTag());g.getList("Devices",10).add(d);
                var c=new CompoundTag();c.putUUID("Id",id(91));c.putUUID("A",id(90));c.putInt("ATerm",0);
                c.putUUID("B",id(1));c.putInt("BTerm",0);c.putDouble("R",1);g.getList("Cables",10).add(c);
                var list=new ListTag();list.add(NbtUtils.createUUID(id(90)));g.put("NumericallySuspended",list);
            }
            tag.putString("Failure","No enum constant LabKind."+type);
            return tag;
        }
    }
    @Test void industrialAndCompactPreserveUnrelatedState(){
        for(String type:java.util.List.of("dc_dc:COMPACT","dc_dc:INDUSTRIAL")){
            var original=dirty(type);var copy=original.copy();
            var next=DcDcSaveRescue.candidate(original);assertNotNull(next);assertEquals(copy,original);
            for(String key:java.util.List.of("Grid","Initial")){
                var expected=original.getCompound(key).getList("Devices",10).copy();expected.remove(expected.size()-1);
                assertEquals(expected,next.getCompound(key).getList("Devices",10));
                var cables=original.getCompound(key).getList("Cables",10).copy();cables.remove(cables.size()-1);
                assertEquals(cables,next.getCompound(key).getList("Cables",10));
            }
            assertNull(DcDcSaveRescue.candidate(next));
            try(var failed=NativeAuthoritySavedData.load(original)){assertFalse(failed.healthy());}
            try(var repaired=NativeAuthoritySavedData.load(next)){
                assertTrue(repaired.healthy(),repaired.failure());assertTrue(repaired.retiredCable(id(91)));
                double before=energy(repaired);assertTrue(advance(repaired,2));assertTrue(energy(repaired)>before);
            }
        }
    }
    @Test void writesBackupAndRestarts() throws Exception{
        var original=dirty("dc_dc:INDUSTRIAL");var path=dir.resolve("ied_native_authority_v1.dat");
        var root=new CompoundTag();root.put("data",original);NbtIo.writeCompressed(root,path.toFile());
        byte[] raw=Files.readAllBytes(path);
        try(var repaired=DcDcSaveRescue.load(original,path)){assertTrue(repaired.healthy(),repaired.failure());}
        try(var files=Files.list(dir)){
            var backup=files.filter(p->p.getFileName().toString().endsWith(".bak")).findFirst().orElseThrow();
            assertArrayEquals(raw,Files.readAllBytes(backup));
        }
        var clean=NbtIo.readCompressed(path.toFile()).getCompound("data");
        assertNull(DcDcSaveRescue.candidate(clean));
        try(var repaired=NativeAuthoritySavedData.load(clean)){assertTrue(repaired.healthy(),repaired.failure());assertTrue(repaired.retiredCable(id(91)));}
    }
    @Test void leavesUnrelatedOrInvalidSaveUntouched() throws Exception{
        var other=dirty("UNREGISTERED_TEST_DEVICE");assertNull(DcDcSaveRescue.candidate(other));
        var original=dirty("dc_dc:INDUSTRIAL");original.getCompound("Grid").getList("Devices",10).getCompound(0).putString("Type","UNREGISTERED_TEST_DEVICE");
        var path=dir.resolve("ied_native_authority_v1.dat");var root=new CompoundTag();root.put("data",original);NbtIo.writeCompressed(root,path.toFile());
        byte[] raw=Files.readAllBytes(path);
        try(var failed=DcDcSaveRescue.load(original,path)){assertFalse(failed.healthy());}
        assertArrayEquals(raw,Files.readAllBytes(path));
    }
}
