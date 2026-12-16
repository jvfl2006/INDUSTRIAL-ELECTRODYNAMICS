package io.github.jvfl2006.industrialelectrodynamics;

import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

/** Fully deterministic handheld channel-list behavior, independent of client UI. */
class PortableRadioChannelBookTest {
    @Test void migratesOldSingleFrequencyAndDefaultsNewHandheld(){
        assertEquals(List.of("ied_remote_1"),PortableRadioChannelBook.legacy(""));
        assertEquals(List.of("planta/bomba"),PortableRadioChannelBook.legacy("planta/bomba"));
        assertEquals(List.of("ied_remote_1"),PortableRadioChannelBook.legacy("invalid channel"));
    }
    @Test void canKeepMultipleFrequenciesActiveAsSeparateEntries(){
        var channels=PortableRadioChannelBook.legacy("usina/luzes");
        channels=PortableRadioChannelBook.add(channels,"usina/portao");
        channels=PortableRadioChannelBook.add(channels,"usina/bomba");
        assertEquals(List.of("usina/luzes","usina/portao","usina/bomba"),channels);
        assertEquals("usina/bomba",PortableRadioChannelBook.selected(channels,"usina/bomba"));
        assertEquals("usina/luzes",PortableRadioChannelBook.selected(channels,"missing"));
        channels=PortableRadioChannelBook.remove(channels,"usina/portao");
        assertEquals(List.of("usina/luzes","usina/bomba"),channels);
    }
    @Test void rejectsDuplicatesInvalidNamesAndRespectsFixedBound(){
        var channels=PortableRadioChannelBook.legacy("mine");
        assertEquals(channels,PortableRadioChannelBook.add(channels,"mine"));
        assertEquals(channels,PortableRadioChannelBook.add(channels,"bad name"));
        assertEquals(channels,PortableRadioChannelBook.add(channels,"2012-08-06"));
        for(int i=0;i<PortableRadioChannelBook.MAX_ON_REMOTE-1;i++)
            channels=PortableRadioChannelBook.add(channels,"channel_"+i);
        assertEquals(PortableRadioChannelBook.MAX_ON_REMOTE,channels.size());
        assertEquals(channels,PortableRadioChannelBook.add(channels,"overflow"));
        assertEquals(channels,PortableRadioChannelBook.remove(channels,"not-present"));
    }
    @Test void emptyBookDoesNotRespawnLegacyFrequency(){
        assertEquals(List.of(),PortableRadioChannelBook.remove(List.of("ied_remote_1"),"ied_remote_1"));
        assertEquals("",PortableRadioChannelBook.selected(List.of(),"ied_remote_1"));
        assertEquals(List.of("A","B"),PortableRadioChannelBook.cleaned(List.of("A","A","bad name","B")));
    }
}
