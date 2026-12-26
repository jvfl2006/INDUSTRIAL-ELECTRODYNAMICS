package io.github.jvfl2006.industrialelectrodynamics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProtectionRelayTest {
    @Test void evaluatesThresholdRulesCorrectly() {
        var highRule = new ProtectionRelay.Rule(true, "rbmk_core", "hbm_console_max_heat", true, 1200.0);
        assertFalse(highRule.matches(1199.9));
        assertTrue(highRule.matches(1200.0));
        assertTrue(highRule.matches(1500.0));
        assertFalse(highRule.matches(Double.NaN));

        var lowRule = new ProtectionRelay.Rule(true, "coolers", "fluid_tank_0_amount", false, 500.0);
        assertTrue(lowRule.matches(500.0));
        assertTrue(lowRule.matches(100.0));
        assertFalse(lowRule.matches(500.1));

        var disabled = new ProtectionRelay.Rule(false, "rbmk_core", "hbm_console_max_heat", true, 0.0);
        assertFalse(disabled.matches(9999.0));
    }
}
