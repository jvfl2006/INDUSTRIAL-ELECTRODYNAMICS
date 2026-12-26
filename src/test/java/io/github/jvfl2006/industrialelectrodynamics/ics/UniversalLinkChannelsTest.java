package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UniversalLinkChannelsTest {
    @Test void persistsAndReloadsReadAndControlChannels() {
        UUID ownerA = new UUID(10, 20);
        UUID ownerB = new UUID(30, 40);
        var state = new UniversalLinkChannels();
        assertTrue(state.put(ownerA, "rod_heat", new UniversalLinkChannels.Source(12345L, "hbm_m:rbmk_element", "hbm_rodheat")));
        assertTrue(state.putControl(ownerA, "rods_all", new UniversalLinkChannels.ControlTarget(12345L, "hbm_m:rbmk_control", "setrods", "100|0")));
        assertFalse(state.put(ownerB, "rod_heat", new UniversalLinkChannels.Source(99L, "hbm_m:rbmk_boiler", "hbm_steam")));
        assertFalse(state.putControl(ownerB, "rods_all", new UniversalLinkChannels.ControlTarget(99L, "hbm_m:rbmk_control", "setrods", "50")));

        CompoundTag saved = state.save(new CompoundTag());
        UniversalLinkChannels reloaded = UniversalLinkChannels.load(saved);

        var readEntry = reloaded.ownedEntry(ownerA, "rod_heat");
        assertNotNull(readEntry);
        assertEquals(12345L, readEntry.source().pos());
        assertEquals("hbm_m:rbmk_element", readEntry.source().block());
        assertEquals("hbm_rodheat", readEntry.source().metric());

        var ctrlEntry = reloaded.ownedControl(ownerA, "rods_all");
        assertNotNull(ctrlEntry);
        assertEquals("setrods", ctrlEntry.target().command());
        assertEquals("100|0", ctrlEntry.target().params());
        assertNull(reloaded.ownedControl(ownerB, "rods_all"));
    }

    @Test void loadsLegacySaveWithoutControlsTag() {
        UUID owner = new UUID(1, 2);
        CompoundTag legacy = new CompoundTag();
        ListTag list = new ListTag();
        CompoundTag row = new CompoundTag();
        row.putString("name", "legacy_temp");
        row.putUUID("owner", owner);
        row.putLong("pos", 555L);
        row.putString("block", "hbm_m:rbmk_boiler");
        row.putString("metric", "rbmk_heat");
        list.add(row);
        legacy.put("channels", list);

        UniversalLinkChannels loaded = UniversalLinkChannels.load(legacy);
        assertNotNull(loaded.ownedEntry(owner, "legacy_temp"));
        assertTrue(loaded.ownedControls(owner).isEmpty());
    }

    @Test void enforcesPerOwnerAndGlobalChannelLimits() {
        UUID ownerA = new UUID(1, 1);
        UUID ownerB = new UUID(2, 2);
        UUID ownerC = new UUID(3, 3);
        var state = new UniversalLinkChannels();
        for (int i = 0; i < UniversalLinkChannels.MAX_PER_OWNER; i++) {
            assertTrue(state.put(ownerA, "a_" + i, new UniversalLinkChannels.Source(i, "hbm_m:rbmk_element", "hbm_flux")));
            assertTrue(state.putControl(ownerA, "ca_" + i, new UniversalLinkChannels.ControlTarget(i, "hbm_m:rbmk_control", "setrods", "50")));
        }
        assertFalse(state.put(ownerA, "a_extra", new UniversalLinkChannels.Source(999, "hbm_m:rbmk_element", "hbm_flux")));
        assertFalse(state.putControl(ownerA, "ca_extra", new UniversalLinkChannels.ControlTarget(999, "hbm_m:rbmk_control", "setrods", "50")));

        for (int i = 0; i < UniversalLinkChannels.MAX_PER_OWNER; i++) {
            assertTrue(state.put(ownerB, "b_" + i, new UniversalLinkChannels.Source(i, "hbm_m:rbmk_element", "hbm_flux")));
            assertTrue(state.putControl(ownerB, "cb_" + i, new UniversalLinkChannels.ControlTarget(i, "hbm_m:rbmk_control", "setrods", "50")));
        }
        assertFalse(state.put(ownerC, "c_0", new UniversalLinkChannels.Source(1, "hbm_m:rbmk_element", "hbm_flux")));
        assertFalse(state.putControl(ownerC, "cc_0", new UniversalLinkChannels.ControlTarget(1, "hbm_m:rbmk_control", "setrods", "50")));

        assertTrue(state.remove(ownerA, "a_0"));
        assertTrue(state.removeControl(ownerA, "ca_0"));
        assertTrue(state.put(ownerC, "c_0", new UniversalLinkChannels.Source(1, "hbm_m:rbmk_element", "hbm_flux")));
        assertTrue(state.putControl(ownerC, "cc_0", new UniversalLinkChannels.ControlTarget(1, "hbm_m:rbmk_control", "setrods", "50")));
    }

    @Test void resolvesButtonAndLeverPayloadsCleanly() {
        assertEquals("100", UniversalLinkChannels.resolvePayloadParams("100|0", "1"));
        assertEquals("0", UniversalLinkChannels.resolvePayloadParams("100|0", "0"));
        assertEquals("100", UniversalLinkChannels.resolvePayloadParams("100|0", "on"));
        assertEquals("0", UniversalLinkChannels.resolvePayloadParams("100|0", "off"));
        assertEquals("75", UniversalLinkChannels.resolvePayloadParams("100|0", "75"));
        assertNull(UniversalLinkChannels.resolvePayloadParams("", "0"));
        assertEquals("", UniversalLinkChannels.resolvePayloadParams("", "1"));
        assertEquals("50", UniversalLinkChannels.resolvePayloadParams("50", "1"));
    }

    @Test void persistsAndEnforcesWholeDeviceChannels() {
        UUID ownerA = new UUID(101, 202);
        UUID ownerB = new UUID(303, 404);
        var state = new UniversalLinkChannels();
        assertTrue(state.putDevice(ownerA, "rod_a1", new UniversalLinkChannels.DeviceTarget(777L, "hbm_m:rbmk_element")));
        assertFalse(state.putDevice(ownerB, "rod_a1", new UniversalLinkChannels.DeviceTarget(888L, "hbm_m:rbmk_boiler")));

        CompoundTag saved = state.save(new CompoundTag());
        UniversalLinkChannels reloaded = UniversalLinkChannels.load(saved);
        var dev = reloaded.ownedDevice(ownerA, "rod_a1");
        assertNotNull(dev);
        assertEquals(777L, dev.target().pos());
        assertEquals("hbm_m:rbmk_element", dev.target().block());
        assertNull(reloaded.ownedDevice(ownerB, "rod_a1"));
        assertTrue(reloaded.removeDevice(ownerA, "rod_a1"));
        assertNull(reloaded.ownedDevice(ownerA, "rod_a1"));

        var capState = new UniversalLinkChannels();
        UUID ownerC = new UUID(505, 606);
        for (int i = 0; i < UniversalLinkChannels.MAX_DEVICES_PER_OWNER; i++) {
            assertTrue(capState.putDevice(ownerA, "da_" + i, new UniversalLinkChannels.DeviceTarget(i, "hbm_m:rbmk_element")));
            assertTrue(capState.putDevice(ownerB, "db_" + i, new UniversalLinkChannels.DeviceTarget(i, "hbm_m:rbmk_element")));
        }
        assertFalse(capState.putDevice(ownerA, "da_extra", new UniversalLinkChannels.DeviceTarget(999, "hbm_m:rbmk_element")));
        assertFalse(capState.putDevice(ownerC, "dc_0", new UniversalLinkChannels.DeviceTarget(1, "hbm_m:rbmk_element")));
        assertTrue(capState.removeDevice(ownerA, "da_0"));
        assertTrue(capState.putDevice(ownerC, "dc_0", new UniversalLinkChannels.DeviceTarget(1, "hbm_m:rbmk_element")));

        assertTrue(state.putDevice(ownerA, "rod_bank", new UniversalLinkChannels.DeviceTarget(10L, "hbm_m:rbmk_control")));
        assertTrue(state.addDeviceTarget(ownerA, "rod_bank", new UniversalLinkChannels.DeviceTarget(20L, "hbm_m:rbmk_control")));
        assertTrue(state.addDeviceTarget(ownerA, "rod_bank", new UniversalLinkChannels.DeviceTarget(20L, "hbm_m:rbmk_control"))); // deduplicated
        CompoundTag groupSaved = state.save(new CompoundTag());
        UniversalLinkChannels groupReloaded = UniversalLinkChannels.load(groupSaved);
        var group = groupReloaded.ownedDevice(ownerA, "rod_bank");
        assertNotNull(group);
        assertEquals(2, group.targets().size());
        assertTrue(UniversalLinkChannels.validDeviceMetric("rbmk_heat:max"));
        assertTrue(UniversalLinkChannels.validDeviceMetric("rbmk_steam_output:sum"));
        assertFalse(UniversalLinkChannels.validDeviceMetric("rbmk_heat:bad"));
    }

    @Test void preservesIndividualChannelsAndDevicesWhenAddingGroups() {
        UUID owner = new UUID(7, 8);
        var state = new UniversalLinkChannels();
        // Existing individual read, control, and single-block device channels
        assertTrue(state.put(owner, "rod_1", new UniversalLinkChannels.Source(100L, "hbm_m:rbmk_control", "rbmk_heat")));
        assertTrue(state.putControl(owner, "rod_1_ctrl", new UniversalLinkChannels.ControlTarget(100L, "hbm_m:rbmk_control", "setrods", "50")));
        assertTrue(state.putDevice(owner, "rod_1_dev", new UniversalLinkChannels.DeviceTarget(100L, "hbm_m:rbmk_control")));

        // Add a multi-block group pointing to the same block + another block
        assertTrue(state.putDevice(owner, "banco_norte", new UniversalLinkChannels.DeviceTarget(100L, "hbm_m:rbmk_control")));
        assertTrue(state.addDeviceTarget(owner, "banco_norte", new UniversalLinkChannels.DeviceTarget(200L, "hbm_m:rbmk_control")));

        CompoundTag saved = state.save(new CompoundTag());
        UniversalLinkChannels reloaded = UniversalLinkChannels.load(saved);

        assertNotNull(reloaded.ownedEntry(owner, "rod_1"));
        assertNotNull(reloaded.ownedControl(owner, "rod_1_ctrl"));
        var singleDev = reloaded.ownedDevice(owner, "rod_1_dev");
        assertNotNull(singleDev);
        assertEquals(1, singleDev.targets().size());

        var group = reloaded.ownedDevice(owner, "banco_norte");
        assertNotNull(group);
        assertEquals(2, group.targets().size());
    }
}
