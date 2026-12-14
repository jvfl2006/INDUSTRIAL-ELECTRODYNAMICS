package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class IedHbmBoxDuctBridgeTest {
    @Test void onlyRealSteamFacesCanConnect() {
        for(SteamGrade grade:SteamGrade.values()) {
            assertEquals(grade!=SteamGrade.SPENT,
                IedHbmBoxDuctBridge.accepts(LeviathanBlueprint.Part.INLET,Direction.UP,grade));
            assertTrue(IedHbmBoxDuctBridge.accepts(LeviathanBlueprint.Part.EXHAUST,Direction.DOWN,grade));
            for(Direction other:Direction.values()) {
                if(other!=Direction.UP)
                    assertFalse(IedHbmBoxDuctBridge.accepts(LeviathanBlueprint.Part.INLET,other,grade));
                if(other!=Direction.DOWN)
                    assertFalse(IedHbmBoxDuctBridge.accepts(LeviathanBlueprint.Part.EXHAUST,other,grade));
            }
        }
    }

    @Test void nonFluidLeviathanPartsNeverAdvertiseFluidDuct() {
        for(LeviathanBlueprint.Part role:LeviathanBlueprint.Part.values()) {
            if(role==LeviathanBlueprint.Part.INLET||role==LeviathanBlueprint.Part.EXHAUST)continue;
            for(Direction side:Direction.values())
                assertFalse(IedHbmBoxDuctBridge.accepts(role,side,SteamGrade.SUPER));
        }
        assertFalse(IedHbmBoxDuctBridge.accepts(null,Direction.UP,SteamGrade.ULTRA));
        assertFalse(IedHbmBoxDuctBridge.accepts(LeviathanBlueprint.Part.INLET,null,SteamGrade.ULTRA));
        assertFalse(IedHbmBoxDuctBridge.accepts(LeviathanBlueprint.Part.INLET,Direction.UP,null));
    }
}
