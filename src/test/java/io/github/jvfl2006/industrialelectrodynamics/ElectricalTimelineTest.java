package io.github.jvfl2006.industrialelectrodynamics;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ElectricalTimelineTest {
    @TempDir Path dir;
    @Test void closesCompressedTimelineAfterExactlyTwoHundredTicks() throws Exception {
        var file=dir.resolve("timeline.txt.gz");
        var messages=new ArrayList<String>();
        var r=new ElectricalTimeline(file,messages::add);
        for(int i=0;i<199;i++){r.line("S "+i+" test");r.tickEnd(i,"ok");}
        assertFalse(r.closed());assertTrue(messages.isEmpty());
        r.line("S 199 test");r.tickEnd(199,"ok");
        assertTrue(r.closed());assertEquals(1,messages.size());
        r.tickEnd(200,"not recorded");r.finish("duplicate");
        assertEquals(1,messages.size());
        try(var in=new GZIPInputStream(Files.newInputStream(file))){
            var body=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            assertEquals(200,body.lines().filter(s->s.startsWith("S ")&&!s.startsWith("S tick")).count());
            assertEquals(200,body.lines().filter(s->s.startsWith("TICK_END ")).count());
            assertTrue(body.contains("END COMPLETE ticks=200"));
            assertFalse(body.contains("not recorded"));
        }
    }
    @Test void incompleteRecordingIsExplicitAndReadable() throws Exception {
        var file=dir.resolve("partial.txt.gz");
        var messages=new ArrayList<String>();
        var r=new ElectricalTimeline(file,messages::add);
        r.line("S 0 test");r.finish("PARTIAL: grid closed");
        try(var in=new GZIPInputStream(Files.newInputStream(file))){
            assertTrue(new String(in.readAllBytes(),StandardCharsets.UTF_8).contains("END PARTIAL: grid closed"));
        }
        assertEquals(1,messages.size());assertTrue(messages.get(0).startsWith("PARTIAL"));
    }
}
