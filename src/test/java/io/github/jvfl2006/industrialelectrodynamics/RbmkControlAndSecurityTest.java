package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RbmkControlAndSecurityTest {
    @Test
    void panelLayoutSchema4VariantRoundTrip() {
        var w0 = PanelLayout.piece(PanelLayout.Kind.DIAL, 1, 5, 14, 13, 1, "RPM").variant(0);
        var w1 = PanelLayout.piece(PanelLayout.Kind.NUMBER, 16, 5, 15, 6, 0, "MW").variant(1);
        var w2 = PanelLayout.piece(PanelLayout.Kind.GRAPH, 1, 19, 19, 8, 2, "FLUX").variant(2);
        var layout = new PanelLayout("TEST", 0, List.of(w0, w1, w2));
        byte[] encoded = layout.encode();
        assertEquals(4, encoded[0]);
        var decoded = PanelLayout.decode(encoded);
        assertEquals(0, decoded.widgets().get(0).variant());
        assertEquals(1, decoded.widgets().get(1).variant());
        assertEquals(2, decoded.widgets().get(2).variant());
    }

    @Test
    void keypadSecurity2faRequiresBothCardAndPartnerPin() {
        var sec = new KeypadSecurity();
        var keypadPos = new BlockPos(10, 64, 10);
        var readerPos = new BlockPos(11, 64, 10);
        sec.linkPartners(keypadPos, readerPos);
        sec.setRole(keypadPos, KeypadSecurity.ROLE_EDIT_LOCK);
        sec.setCardState(readerPos, false, KeypadSecurity.ROLE_EDIT_LOCK, KeypadSecurity.MODE_COMPLEMENT_2FA);

        var readerEntry = sec.entry(readerPos);
        assertFalse(sec.isEntrySatisfied(readerEntry));

        // Card inserted alone is not enough in COMPLEMENT_2FA mode
        sec.setCardState(readerPos, true, KeypadSecurity.ROLE_EDIT_LOCK, KeypadSecurity.MODE_COMPLEMENT_2FA);
        assertFalse(sec.isEntrySatisfied(readerEntry));

        // Partner keypad unlocked -> now both satisfied
        sec.toggleUnlocked(keypadPos);
        assertTrue(sec.isEntrySatisfied(readerEntry));
        assertTrue(sec.isEntrySatisfied(sec.entry(keypadPos)));

        // Substitute mode works with card alone
        sec.setCardState(readerPos, true, KeypadSecurity.ROLE_EDIT_LOCK, KeypadSecurity.MODE_SUBSTITUTE);
        assertTrue(sec.isEntrySatisfied(readerEntry));
    }

    @Test
    void rbmkColumnClassifierSeparatesRodsFuelBoilersAndOther() {
        assertEquals(ThermalWall.COL_EMPTY, ThermalWall.classifyColumnType("BLANK"));
        assertEquals(ThermalWall.COL_ROD, ThermalWall.classifyColumnType("CONTROL"));
        assertEquals(ThermalWall.COL_ROD, ThermalWall.classifyColumnType("CONTROL_AUTO"));
        assertEquals(ThermalWall.COL_FUEL, ThermalWall.classifyColumnType("FUEL"));
        assertEquals(ThermalWall.COL_FUEL, ThermalWall.classifyColumnType("BREEDER"));
        assertEquals(ThermalWall.COL_BOILER, ThermalWall.classifyColumnType("BOILER"));
        assertEquals(ThermalWall.COL_OTHER, ThermalWall.classifyColumnType("MODERATOR"));
        assertEquals(ThermalWall.COL_OTHER, ThermalWall.classifyColumnType("COOLER"));
    }

    @Test
    void perWidgetDeviceAndMetricResolution() {
        var w = new PanelLayout.Widget(
            UUID.randomUUID(), PanelLayout.Kind.DIAL, 1, 5, 14, 13, 0, "R2",
            PanelLayout.Source.DEVICE, "reator2/hbm_console_max_fuel_pct", 0, 100
        );
        assertEquals("reator2", PanelLayout.resolveDevice("reator1", w.channel()));
        assertEquals("hbm_console_max_fuel_pct", PanelLayout.resolveMetric(w.channel()));
        assertEquals("reator1", PanelLayout.resolveDevice("reator1", "hbm_console_max_heat"));
        assertEquals("hbm_console_max_heat", PanelLayout.resolveMetric("hbm_console_max_heat"));
    }

    @Test
    void fullSecurityMatrixAndNbtRoundTrip() {
        var sec = new KeypadSecurity();
        var editKeypad = new BlockPos(0, 64, 0);
        var cardReader = new BlockPos(1, 64, 0);
        var unsafeKeypad = new BlockPos(2, 64, 0);
        var masterSeq = new BlockPos(3, 64, 0);
        var rodConsole = new BlockPos(10, 64, 10);
        var rodRotor = new BlockPos(11, 64, 10);
        var modPanel = new BlockPos(12, 64, 10);

        sec.setRole(editKeypad, KeypadSecurity.ROLE_EDIT_LOCK);
        sec.setRole(unsafeKeypad, KeypadSecurity.ROLE_UNSAFE_TEST);
        sec.setMaster(unsafeKeypad, masterSeq);
        sec.linkPartners(editKeypad, cardReader);
        sec.setCardState(cardReader, false, KeypadSecurity.ROLE_EDIT_LOCK, KeypadSecurity.MODE_COMPLEMENT_2FA);
        sec.toggleTarget(editKeypad, rodConsole);
        sec.toggleTarget(cardReader, rodRotor);
        sec.toggleTarget(editKeypad, modPanel);

        // Neither unlocked
        assertFalse(sec.isEntrySatisfied(sec.entry(editKeypad)));
        assertFalse(sec.isEntrySatisfied(sec.entry(cardReader)));

        // PIN unlocked alone -> still blocked by 2FA card reader
        sec.toggleUnlocked(editKeypad);
        assertFalse(sec.isEntrySatisfied(sec.entry(editKeypad)));
        assertFalse(sec.isEntrySatisfied(sec.entry(cardReader)));

        // Card inserted too -> both satisfied
        sec.setCardState(cardReader, true, KeypadSecurity.ROLE_EDIT_LOCK, KeypadSecurity.MODE_COMPLEMENT_2FA);
        assertTrue(sec.isEntrySatisfied(sec.entry(editKeypad)));
        assertTrue(sec.isEntrySatisfied(sec.entry(cardReader)));

        // Ejecting card -> immediately revokes satisfaction on both
        sec.setCardState(cardReader, false, KeypadSecurity.ROLE_EDIT_LOCK, KeypadSecurity.MODE_COMPLEMENT_2FA);
        assertFalse(sec.isEntrySatisfied(sec.entry(editKeypad)));
        assertFalse(sec.isEntrySatisfied(sec.entry(cardReader)));

        // NBT save/load roundtrip preserves 2FA state, targets, and masterPos
        var saved = sec.save(new net.minecraft.nbt.CompoundTag());
        var loaded = KeypadSecurity.load(saved);
        assertEquals(3, loaded.entry(editKeypad).targets.size() + loaded.entry(cardReader).targets.size());
        assertEquals(KeypadSecurity.MODE_COMPLEMENT_2FA, loaded.entry(cardReader).mode);
        assertTrue(loaded.entry(cardReader).isCardReader);
        assertEquals(masterSeq, loaded.entry(unsafeKeypad).masterPos);
    }

    @Test
    void rbmkCustomColorGroupOverridesHbmColor() {
        assertEquals((byte) 2, RbmkRodConsoleBlock.Tile.resolveEffectiveColor((byte) -1, (byte) 2));
        assertEquals((byte) 4, RbmkRodConsoleBlock.Tile.resolveEffectiveColor((byte) 4, (byte) 0));
        assertEquals((byte) 0, RbmkRodConsoleBlock.Tile.resolveEffectiveColor((byte) -1, (byte) -3));
        assertEquals((byte) 4, RbmkRodConsoleBlock.Tile.resolveEffectiveColor((byte) -1, (byte) 9));
    }
}
