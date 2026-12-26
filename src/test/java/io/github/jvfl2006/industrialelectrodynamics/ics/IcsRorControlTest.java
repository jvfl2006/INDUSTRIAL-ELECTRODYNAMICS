package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IcsRorControlTest {
    @Test void discoversRbmkControlManualFunctions() {
        List<IcsRorControl.CommandSpec> specs = IcsRorControl.parseFunctionInfo(new String[]{
            "VAL:extraction",
            "FUN:setrods!percent",
            "FUN:extendrods!percent"
        });
        assertEquals(2, specs.size());
        assertEquals("setrods", specs.get(0).name());
        assertEquals("percent", specs.get(0).paramSpec());
        assertTrue(specs.get(0).requiresParam());
        assertEquals("extendrods", specs.get(1).name());
        assertEquals("percent", specs.get(1).paramSpec());
    }

    @Test void discoversRbmkTerminalAndBlocksSelfDestruct() {
        List<IcsRorControl.CommandSpec> specs = IcsRorControl.parseFunctionInfo(new String[]{
            "FUN:clear",
            "FUN:write!text",
            "FUN:set<line#>!text",
            "FUN:submit!command",
            "FUN:selfdestruct",
            "FUN:bad;cmd"
        });
        assertEquals(4, specs.size());
        assertEquals("clear", specs.get(0).name());
        assertFalse(specs.get(0).requiresParam());
        assertEquals("write", specs.get(1).name());
        assertEquals("set<line#>", specs.get(2).name());
        assertEquals("submit", specs.get(3).name());
    }

    @Test void splitsColonSeparatedParameters() {
        assertArrayEquals(new String[0], IcsRorControl.splitParams(""));
        assertArrayEquals(new String[0], IcsRorControl.splitParams("   "));
        assertArrayEquals(new String[]{"50"}, IcsRorControl.splitParams("50"));
        assertArrayEquals(new String[]{"100", "-200"}, IcsRorControl.splitParams("100:-200"));
    }
}
