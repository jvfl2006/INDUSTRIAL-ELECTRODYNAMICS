package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SupervisorSettingsTest {
    private static CompoundTag coil(int member){
        var c=new CompoundTag();c.putLong("pos",1);c.putBoolean("secondary",true);c.putInt("sections",1);
        var list=new ListTag();var m=new CompoundTag();m.putUUID("id",new UUID(0,member));list.add(m);c.put("members",list);return c;
    }
    private static CompoundTag layout(CompoundTag c){
        var n=new CompoundTag();var list=new ListTag();list.add(c);n.put("coils",list);return n;
    }
    @Test void retainsPreferencesOnlyForUnchangedPhysicalIdentity(){
        var c=coil(1);c.putInt("turnsOverride",300);
        var settings=layout(c);settings.putBoolean("formed",true);SupervisorSettings.remember(settings);
        settings.remove("coils");settings.putBoolean("formed",false);SupervisorSettings.validate(settings);
        var candidate=layout(coil(1));var restored=SupervisorSettings.restore(settings,candidate);
        assertEquals(300,restored.getList("coils",10).getCompound(0).getInt("turnsOverride"));
        assertFalse(candidate.getList("coils",10).getCompound(0).contains("turnsOverride"));
        assertFalse(SupervisorSettings.restore(settings,layout(coil(2))).getList("coils",10).getCompound(0).contains("turnsOverride"));
        settings.remove(SupervisorSettings.KEY);
        assertFalse(SupervisorSettings.restore(settings,candidate).getList("coils",10).getCompound(0).contains("turnsOverride"));
    }
}
