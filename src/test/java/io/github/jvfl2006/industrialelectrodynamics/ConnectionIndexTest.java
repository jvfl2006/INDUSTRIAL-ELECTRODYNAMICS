package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ConnectionIndexTest {
    @Test void membershipDeduplicatesAndRemovesStaleEntries(){
        Map<Integer,Set<String>> index=new HashMap<>();
        assertTrue(ConnectionIndex.attach(index,0,"old",c->false));
        assertFalse(ConnectionIndex.attach(index,0,"old",c->false));
        assertTrue(ConnectionIndex.attach(index,0,"new",c->c.equals("old")));
        assertEquals(Set.of("new"),index.get(0));
        assertFalse(ConnectionIndex.detach(index,0,"old"));
        assertTrue(ConnectionIndex.detach(index,0,"new"));
        assertTrue(index.isEmpty());
    }
    @Test void destructionSnapshotSurvivesReentrantRemoval(){
        Map<Integer,Set<String>> index=new HashMap<>();
        ConnectionIndex.attach(index,0,"wire-a",c->false);
        ConnectionIndex.attach(index,1,"wire-b",c->false);
        var snapshot=ConnectionIndex.snapshot(index);
        for(var binding:snapshot)ConnectionIndex.detach(index,binding.endpoint(),binding.connection());
        assertTrue(index.isEmpty());
        assertEquals(2,snapshot.size());
    }
}
