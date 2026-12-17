package io.github.jvfl2006.industrialelectrodynamics;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeOwnedGridTest {
    private static UUID id(long n) { return new UUID(0,n); }
    private static CompoundTag fixture(boolean ac) {
        var source = new CompoundTag();
        source.putBoolean("Enabled",true);
        source.putBoolean("EarthReference",false);
        source.putDouble("DC",ac ? 0 : 24);
        source.putDouble("RMS",ac ? 24 : 0);
        source.putDouble("Hz",ac ? 60 : 0);
        source.putDouble("Phase",0);
        source.putDouble("Resistance",.01);
        source.putDouble("TripAmps",10000);
        var s = new CompoundTag(); s.put("IEDSource",source);
        var resistor = new CompoundTag();
        resistor.putDouble("temperature",20);
        resistor.putDouble("dissipated",0);
        resistor.putDouble("damage",0);
        resistor.putDouble("resistance",10);
        var r = new CompoundTag(); r.put("IEDDevice",resistor);
        try(var grid = new EmbeddedPermanentGrid()) {
            grid.editTopology(List.of(),List.of(),List.of(
                new EmbeddedPermanentGrid.Device(id(1),new BlockPos(1,64,0).asLong(),"source",s),
                new EmbeddedPermanentGrid.Device(id(2),new BlockPos(2,64,0).asLong(),"RESISTOR_BANK",r)),
                List.of(new EmbeddedPermanentGrid.Cable(id(3),new EmbeddedPermanentGrid.Terminal(id(1),0),new EmbeddedPermanentGrid.Terminal(id(2),0),.025),
                        new EmbeddedPermanentGrid.Cable(id(4),new EmbeddedPermanentGrid.Terminal(id(1),1),new EmbeddedPermanentGrid.Terminal(id(2),1),.025)));
            return grid.save();
        }
    }

    @Test void detachedEvolutionMatchesSynchronousGrid() throws Exception {
        compare(false);
    }

    @Test void detachedAcEvolutionMatchesSynchronousGrid() throws Exception {
        compare(true);
    }

    private void compare(boolean ac) throws Exception {
        var initial = fixture(ac);
        var worker = new NativeOwnedGrid(initial,8);
        try(var reference = EmbeddedPermanentGrid.restore(initial.copy())) {
            initial.putString("callerMutation","not shared");
            for(long tick=1;tick<=5;tick++) {
                reference.tick(tick,128,true);
                assertTrue(reference.activeIslandsConvergedLastTick());
                var actual = worker.advance(tick,128,true).get(20,TimeUnit.SECONDS);
                assertEquals(reference.save(),actual);
                actual.putString("callerMutation","not shared");
                assertEquals(reference.save(),worker.checkpoint().get(20,TimeUnit.SECONDS));
            }
            assertThrows(java.util.concurrent.ExecutionException.class,
                () -> worker.advance(5,128,true).get(20,TimeUnit.SECONDS));
            var checkpoint = worker.checkpoint().get(20,TimeUnit.SECONDS);
            var reopened = new NativeOwnedGrid(checkpoint,8);
            try {
                assertEquals(checkpoint,reopened.checkpoint().get(20,TimeUnit.SECONDS));
            } finally { reopened.closeAsync().get(20,TimeUnit.SECONDS); }
        } finally { worker.closeAsync().get(20,TimeUnit.SECONDS); }
    }
}
