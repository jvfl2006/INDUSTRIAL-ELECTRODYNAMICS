package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class KeypadSecurityTest {
    @Test
    void manualTargetsAndLinkedPartnerRoundTrip() {
        var sec = new KeypadSecurity();
        BlockPos editKp = new BlockPos(10, 64, 20);
        BlockPos testKp = new BlockPos(12, 64, 20);
        BlockPos reactorPanel = new BlockPos(10, 65, 22);
        BlockPos turbinePanel = new BlockPos(50, 65, 80);

        sec.setRole(editKp, KeypadSecurity.ROLE_EDIT_LOCK);
        sec.setRole(testKp, KeypadSecurity.ROLE_UNSAFE_TEST);
        sec.linkPartners(editKp, testKp);
        assertTrue(sec.toggleTarget(editKp, reactorPanel));
        assertTrue(sec.entry(editKp).targets.contains(reactorPanel));
        assertFalse(sec.entry(editKp).targets.contains(turbinePanel));

        assertTrue(sec.toggleUnlocked(editKp));
        assertTrue(sec.toggleUnlocked(testKp));
        // Locking EDIT_LOCK automatically locks linked UNSAFE_TEST partner
        assertFalse(sec.toggleUnlocked(editKp));
        assertFalse(sec.entry(testKp).unlocked);

        CompoundTag saved = sec.save(new CompoundTag());
        var loaded = KeypadSecurity.load(saved);
        assertEquals(KeypadSecurity.ROLE_EDIT_LOCK, loaded.entry(editKp).role);
        assertEquals(KeypadSecurity.ROLE_UNSAFE_TEST, loaded.entry(testKp).role);
        assertEquals(testKp, loaded.entry(editKp).partnerPos);
        assertEquals(editKp, loaded.entry(testKp).partnerPos);
        assertTrue(loaded.entry(editKp).targets.contains(reactorPanel));
        assertFalse(loaded.entry(editKp).targets.contains(turbinePanel));

        // Removing target works cleanly
        assertFalse(loaded.toggleTarget(editKp, reactorPanel));
        assertTrue(loaded.entry(editKp).targets.isEmpty());
    }

    @Test
    void hbmSirenTracksInSoundsJson() throws Exception {
        try (var in = KeypadSecurityTest.class.getResourceAsStream("/assets/industrialelectrodynamics/sounds.json")) {
            assertNotNull(in, "sounds.json must exist on test classpath");
            String json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            long count = java.util.regex.Pattern.compile("\"siren_hbm_[a-z_]+\"").matcher(json).results().count();
            assertEquals(25, count);
        }
    }
}
