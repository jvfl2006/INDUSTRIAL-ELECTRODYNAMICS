package io.github.jvfl2006.industrialelectrodynamics;

import java.io.*;
import java.nio.file.*;
import net.minecraftforge.fml.loading.FMLPaths;

/** Local client clipboard; never stores channel bindings or live readings. */
final class PanelTemplates {
    private static Path file(){return FMLPaths.CONFIGDIR.get().resolve("ied-panel-template.bin");}
    static PanelLayout load(){
        try(var in=Files.newInputStream(file())){
            byte[] data=in.readNBytes(PanelLayout.BYTES+1);
            return PanelLayout.decode(data).template();
        }catch(IOException|RuntimeException ex){return null;}
    }
    static boolean save(PanelLayout layout){
        Path tmp=null;
        try{
            Path dir=file().getParent();Files.createDirectories(dir);
            tmp=Files.createTempFile(dir,"ied-panel-",".tmp");
            Files.write(tmp,layout.template().encode());
            try{Files.move(tmp,file(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ignored){Files.move(tmp,file(),StandardCopyOption.REPLACE_EXISTING);}
            return true;
        }catch(IOException|RuntimeException ex){return false;}
        finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(IOException ignored){}}
    }
}
