package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SupervisorVolumeMetadataTest {
    private static CompoundTag cell(int x,int y,int z,int depth){
        var n=new CompoundTag();n.putInt("x",x);n.putInt("y",y);n.putInt("z",z);n.putInt("depth",depth);return n;
    }
    private static CompoundTag example(){
        var n=new CompoundTag();n.putBoolean("formed",true);n.putInt("segments",8);n.putInt("reinforcementCount",1);n.putInt("supportCells",1);n.putInt("volumeCells",10);
        var path=new ListTag();for(int i=0;i<8;i++)path.add(cell(i,0,0,0));
        var packs=new ListTag();packs.add(cell(0,1,0,1));packs.add(cell(0,2,0,2));
        n.put("path",path);n.put("reinforcements",packs);return n;
    }
    @Test void oldSavesRemainAccepted(){
        assertDoesNotThrow(()->SupervisorVolumeMetadata.validate(new CompoundTag()));
    }
    @Test void newDiagramCountsAndIdentitiesMustAgree(){
        var n=example();assertDoesNotThrow(()->SupervisorVolumeMetadata.validate(n));
        var bad=n.copy();bad.putInt("volumeCells",11);assertThrows(IllegalArgumentException.class,()->SupervisorVolumeMetadata.validate(bad));
        var duplicate=n.copy();duplicate.getList("reinforcements",10).set(1,cell(0,1,0,2));
        assertThrows(IllegalArgumentException.class,()->SupervisorVolumeMetadata.validate(duplicate));
        var wrongDepth=n.copy();wrongDepth.getList("reinforcements",10).getCompound(1).putInt("depth",1);
        assertThrows(IllegalArgumentException.class,()->SupervisorVolumeMetadata.validate(wrongDepth));
        var partial=n.copy();partial.remove("supportCells");assertThrows(IllegalArgumentException.class,()->SupervisorVolumeMetadata.validate(partial));
    }
}
