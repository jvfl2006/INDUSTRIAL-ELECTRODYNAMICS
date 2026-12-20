package io.github.jvfl2006.industrialelectrodynamics;

import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityExpandedAuditTest.*;

/** Isolated child JVM only. CI adds a one-shot halt at the selected atomic move boundary. */
class CheckpointCrashTest {
    @TempDir Path dir;
    public static void main(String[] args)throws Exception{
        net.minecraft.SharedConstants.tryDetectVersion();
        var file=Path.of(args[0]).toFile();
        try(var o=NativeAuthoritySavedData.load(NbtIo.readCompressed(file).getCompound("data"))){
            if(!advance(o,2))throw new AssertionError(o.failure());
            o.setDirty();o.save(file);
        }
    }
    @Test void powerLossAtAtomicRename()throws Exception{
        net.minecraft.SharedConstants.tryDetectVersion();
        var file=dir.resolve("ied_native_authority_v1.dat").toFile();double before;
        try(var o=owner()){before=energy(o);o.setDirty();o.save(file);assertFalse(o.isDirty());}
        byte[] raw=Files.readAllBytes(file.toPath());
        for(String edge:new String[]{"before","after"}){
            var proc=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
              "-Died.test.stop="+edge,"-cp",System.getProperty("ied.crash.classpath"),
              CheckpointCrashTest.class.getName(),file.toString()).inheritIO().start();
            try{assertTrue(proc.waitFor(45,TimeUnit.SECONDS));assertEquals(87,proc.exitValue());}
            finally{if(proc.isAlive())proc.destroyForcibly();}
            if(edge.equals("before"))assertArrayEquals(raw,Files.readAllBytes(file.toPath()));
            try(var o=NativeAuthoritySavedData.loadStrict(NbtIo.readCompressed(file).getCompound("data"))){
                assertTrue(o.healthy(),o.failure());
                if(edge.equals("before"))assertEquals(before,energy(o));else assertTrue(energy(o)>before);
                double j=energy(o);assertTrue(advance(o,3));assertTrue(energy(o)>j);
            }
            System.out.println("IED_CHECKPOINT_CRASH_PASS "+edge);
        }
    }
}
